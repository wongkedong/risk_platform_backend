package com.jxrisk.app.datamid.queue;

import jakarta.annotation.PreDestroy;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Isolated bounded thread pools per queue name. Every pool uses a bounded queue and an abort
 * rejection policy; unbounded queues and CallerRunsPolicy are forbidden so web threads are
 * never used as back-pressure victims.
 */
@Configuration
public class IsolatedExecutorConfig implements AutoCloseable {

    public static final String QUEUE_ETL_STREAMING = "etl-streaming";
    public static final String QUEUE_ETL_WHOLE_TASK = "etl-whole-task";
    public static final String QUEUE_FIN_HEAVY = "fin-heavy";
    public static final String QUEUE_EXPORT_ASYNC = "export-async";

    private final Map<String, PoolSpec> specs = defaultSpecs();
    private final ConcurrentMap<String, ThreadPoolExecutor> executors = new ConcurrentHashMap<>();
    private final RejectedExecutionHandler rejectionHandler = new ThreadPoolExecutor.AbortPolicy();

    public IsolatedExecutorConfig() {
    }

    public IsolatedExecutorConfig(Map<String, PoolSpec> customSpecs) {
        if (customSpecs != null) {
            for (Map.Entry<String, PoolSpec> entry : customSpecs.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    specs.put(entry.getKey(), entry.getValue());
                }
            }
        }
    }

    private static Map<String, PoolSpec> defaultSpecs() {
        Map<String, PoolSpec> map = new LinkedHashMap<>();
        map.put(QUEUE_ETL_STREAMING, new PoolSpec(2, 4, 100));
        map.put(QUEUE_ETL_WHOLE_TASK, new PoolSpec(1, 1, 20));
        map.put(QUEUE_FIN_HEAVY, new PoolSpec(2, 4, 64));
        map.put(QUEUE_EXPORT_ASYNC, new PoolSpec(1, 2, 32));
        return map;
    }

    public ExecutorService executorFor(String queueName) {
        return pool(queueName);
    }

    public ExecutorService getExecutor(String queueName) {
        return pool(queueName);
    }

    public ExecutorService executor(String queueName) {
        return pool(queueName);
    }

    public ThreadPoolExecutor pool(String queueName) {
        if (queueName == null || queueName.isBlank()) {
            throw new IllegalArgumentException("queueName must not be blank");
        }
        String key = queueName.trim();
        PoolSpec spec = specs.get(key);
        if (spec == null) {
            throw new IllegalArgumentException("Unknown queue name: " + queueName + ", allowed: " + specs.keySet());
        }
        return executors.computeIfAbsent(key, k -> createPool(k, spec));
    }

    private ThreadPoolExecutor createPool(String queueName, PoolSpec spec) {
        int core = Math.max(1, spec.corePoolSize());
        int max = Math.max(core, spec.maxPoolSize());
        int capacity = Math.max(1, spec.queueCapacity());
        ThreadFactory factory = new NamedThreadFactory("jx-" + queueName + "-");
        return new ThreadPoolExecutor(
                core,
                max,
                60L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(capacity),
                factory,
                rejectionHandler) {
            @Override
            protected void beforeExecute(Thread thread, Runnable task) {
                super.beforeExecute(thread, task);
            }
        };
    }

    public List<String> queueNames() {
        return List.copyOf(specs.keySet());
    }

    public PoolSpec spec(String queueName) {
        PoolSpec spec = specs.get(queueName);
        if (spec == null) {
            throw new IllegalArgumentException("Unknown queue name: " + queueName);
        }
        return spec;
    }

    public RejectedExecutionHandler rejectionHandler() {
        return rejectionHandler;
    }

    @PreDestroy
    @Override
    public void close() {
        executors.values().forEach(ThreadPoolExecutor::shutdownNow);
        executors.clear();
    }

    public record PoolSpec(int corePoolSize, int maxPoolSize, int queueCapacity) {
        public PoolSpec {
            if (corePoolSize <= 0) {
                corePoolSize = 1;
            }
            if (maxPoolSize < corePoolSize) {
                maxPoolSize = corePoolSize;
            }
            if (queueCapacity <= 0) {
                queueCapacity = 1;
            }
        }
    }

    private static final class NamedThreadFactory implements ThreadFactory {

        private final String prefix;
        private final AtomicInteger sequence = new AtomicInteger(1);

        private NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, prefix + sequence.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        }
    }
}
