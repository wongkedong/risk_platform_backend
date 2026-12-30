package com.jxrisk.app.platform.resilience;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.annotation.PreDestroy;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Resource bulkhead separating interactive queries from heavy recomputation and exports.
 *
 * <p>Each workload lane owns an independent bounded thread pool and its own concurrency
 * semaphore. When a heavy lane is saturated, callers fail fast with error code
 * {@code 50301} instead of blocking or starving {@code query-fast} traffic.</p>
 */
public class BulkheadExecutor {

    public static final String ERROR_CODE_SATURATED = "50301";

    public enum Workload {
        QUERY_FAST("query-fast"),
        COMPUTE_HEAVY("compute-heavy"),
        EXPORT_STREAM("export-stream");

        private final String laneName;

        Workload(String laneName) {
            this.laneName = laneName;
        }

        public String laneName() {
            return laneName;
        }
    }

    private final Map<Workload, Lane> lanes = new EnumMap<>(Workload.class);

    public BulkheadExecutor(WorkloadBulkheadProperties properties) {
        WorkloadBulkheadProperties safe = properties == null ? new WorkloadBulkheadProperties() : properties;
        lanes.put(Workload.QUERY_FAST, new Lane(Workload.QUERY_FAST, safe.getQueryFast()));
        lanes.put(Workload.COMPUTE_HEAVY, new Lane(Workload.COMPUTE_HEAVY, safe.getComputeHeavy()));
        lanes.put(Workload.EXPORT_STREAM, new Lane(Workload.EXPORT_STREAM, safe.getExportStream()));
    }

    public <T> T execute(Workload workload, Callable<T> task) {
        Lane lane = lane(workload);
        if (task == null) {
            throw new IllegalArgumentException("task must not be null");
        }
        Future<T> future = submitInternal(lane, task);
        return await(lane, future);
    }

    public <T> T execute(String laneName, Callable<T> task) {
        return execute(workloadOf(laneName), task);
    }

    public void run(Workload workload, Runnable task) {
        if (task == null) {
            throw new IllegalArgumentException("task must not be null");
        }
        execute(workload, () -> {
            task.run();
            return null;
        });
    }

    public void run(String laneName, Runnable task) {
        run(workloadOf(laneName), task);
    }

    public <T> CompletableFuture<T> submit(Workload workload, Callable<T> task) {
        Lane lane = lane(workload);
        if (task == null) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("task must not be null"));
        }
        if (!tryAcquire(lane)) {
            return CompletableFuture.failedFuture(rejected(lane));
        }
        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return callChecked(task);
                } finally {
                    lane.semaphore.release();
                }
            }, lane.pool);
        } catch (RejectedExecutionException ex) {
            lane.semaphore.release();
            return CompletableFuture.failedFuture(rejected(lane));
        }
    }

    public <T> CompletableFuture<T> submit(String laneName, Callable<T> task) {
        return submit(workloadOf(laneName), task);
    }

    public boolean tryAcquire(Workload workload) {
        return lanes.get(workload).semaphore.tryAcquire();
    }

    public void release(Workload workload) {
        lanes.get(workload).semaphore.release();
    }

    public int availablePermits(Workload workload) {
        return lanes.get(workload).semaphore.availablePermits();
    }

    public int maxConcurrency(Workload workload) {
        return lanes.get(workload).maxConcurrency;
    }

    private boolean tryAcquire(Lane lane) {
        return lane.semaphore.tryAcquire();
    }

    private <T> Future<T> submitInternal(Lane lane, Callable<T> task) {
        if (!tryAcquire(lane)) {
            throw rejected(lane);
        }
        try {
            return lane.pool.submit(() -> {
                try {
                    return task.call();
                } finally {
                    lane.semaphore.release();
                }
            });
        } catch (RejectedExecutionException ex) {
            lane.semaphore.release();
            throw rejected(lane);
        }
    }

    private <T> T await(Lane lane, Future<T> future) {
        try {
            return future.get(lane.timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new PlatformException(ErrorCode.BULKHEAD_REJECTED,
                    "任务在 " + lane.workload.laneName() + " 舱壁执行超时(" + lane.timeoutMillis + "ms)", ex);
        } catch (InterruptedException ex) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new PlatformException(ErrorCode.BULKHEAD_REJECTED,
                    "任务在 " + lane.workload.laneName() + " 舱壁被中断", ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new PlatformException(ErrorCode.BULKHEAD_REJECTED,
                    "任务在 " + lane.workload.laneName() + " 舱壁执行失败: " + cause.getMessage(), cause);
        }
    }

    private static <T> T callChecked(Callable<T> task) {
        try {
            return task.call();
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.BULKHEAD_REJECTED, "任务执行失败: " + ex.getMessage(), ex);
        }
    }

    private Lane lane(Workload workload) {
        if (workload == null) {
            throw new IllegalArgumentException("workload must not be null");
        }
        return lanes.get(workload);
    }

    public static Workload workloadOf(String laneName) {
        if (laneName == null) {
            throw new IllegalArgumentException("laneName must not be null");
        }
        String normalized = laneName.trim().toLowerCase(java.util.Locale.ROOT);
        for (Workload workload : Workload.values()) {
            if (workload.laneName.equals(normalized)
                    || workload.name().equalsIgnoreCase(normalized.replace('-', '_'))) {
                return workload;
            }
        }
        throw new IllegalArgumentException("Unknown workload lane: " + laneName);
    }

    private static PlatformException rejected(Lane lane) {
        return new PlatformException(ErrorCode.BULKHEAD_REJECTED,
                "计算资源舱壁繁忙(" + lane.workload.laneName() + ")，请稍后重试");
    }

    @PreDestroy
    public void close() {
        for (Lane lane : lanes.values()) {
            lane.pool.shutdownNow();
        }
    }

    private static final class Lane {
        private final Workload workload;
        private final Semaphore semaphore;
        private final ThreadPoolExecutor pool;
        private final long timeoutMillis;
        private final int maxConcurrency;

        private Lane(Workload workload, WorkloadBulkheadProperties.Lane settings) {
            WorkloadBulkheadProperties.Lane safe = settings == null
                    ? new WorkloadBulkheadProperties.Lane() : settings;
            this.workload = workload;
            this.maxConcurrency = Math.max(1, safe.getMaxConcurrency());
            int queueCapacity = Math.max(0, safe.getQueueCapacity());
            long timeout = safe.getTimeout() == null || safe.getTimeout().isNegative()
                    ? TimeUnit.SECONDS.toMillis(10) : safe.getTimeout().toMillis();
            this.timeoutMillis = Math.max(1L, timeout);
            this.semaphore = new Semaphore(maxConcurrency, true);
            String prefix = safe.getThreadNamePrefix() == null || safe.getThreadNamePrefix().isBlank()
                    ? workload.laneName() + "-" : safe.getThreadNamePrefix();
            this.pool = new ThreadPoolExecutor(
                    maxConcurrency,
                    maxConcurrency,
                    60L,
                    TimeUnit.SECONDS,
                    queueCapacity == 0
                            ? new java.util.concurrent.SynchronousQueue<>()
                            : new ArrayBlockingQueue<>(queueCapacity),
                    new NamedThreadFactory(prefix),
                    new ThreadPoolExecutor.AbortPolicy());
            this.pool.allowCoreThreadTimeOut(true);
        }
    }

    private static final class NamedThreadFactory implements ThreadFactory {
        private final String prefix;
        private final AtomicInteger counter = new AtomicInteger(1);

        private NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, prefix + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        }
    }
}
