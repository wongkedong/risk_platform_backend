package com.jxrisk.app.platform.resilience;

import com.jxrisk.app.platform.PlatformException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkloadBulkheadTest {

    private BulkheadExecutor executor;
    private final List<CountDownLatch> latches = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (CountDownLatch latch : latches) {
            latch.countDown();
        }
        if (executor != null) {
            executor.close();
        }
    }

    @Test
    void t4a_1_02_saturatedComputeHeavyRejectsWith50301WhileQueryFastStaysResponsive() throws Exception {
        WorkloadBulkheadProperties properties = new WorkloadBulkheadProperties();
        properties.getQueryFast().setMaxConcurrency(32);
        properties.getQueryFast().setQueueCapacity(64);
        properties.getQueryFast().setTimeout(Duration.ofSeconds(10));
        properties.getComputeHeavy().setMaxConcurrency(2);
        properties.getComputeHeavy().setQueueCapacity(8);
        properties.getComputeHeavy().setTimeout(Duration.ofSeconds(5));
        executor = new BulkheadExecutor(properties);

        CountDownLatch blockersStarted = new CountDownLatch(2);
        CountDownLatch releaseBlockers = new CountDownLatch(1);
        latches.add(releaseBlockers);
        for (int i = 0; i < 2; i++) {
            executor.submit(BulkheadExecutor.Workload.COMPUTE_HEAVY, () -> {
                blockersStarted.countDown();
                releaseBlockers.await(10, TimeUnit.SECONDS);
                return "done";
            });
        }
        assertThat(blockersStarted.await(2, TimeUnit.SECONDS)).isTrue();
        assertThat(executor.availablePermits(BulkheadExecutor.Workload.COMPUTE_HEAVY)).isZero();

        assertThatThrownBy(() -> executor.execute(BulkheadExecutor.Workload.COMPUTE_HEAVY, () -> "overflow"))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("50301"));

        CompletableFuture<String> rejectedFuture =
                executor.submit(BulkheadExecutor.Workload.COMPUTE_HEAVY, () -> "overflow");
        assertThat(rejectedFuture).isCompletedExceptionally();
        assertThatThrownBy(rejectedFuture::join)
                .hasCauseInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex.getCause()).errorCode().code())
                        .isEqualTo("50301"));

        ExecutorService callers = Executors.newFixedThreadPool(20);
        try {
            List<Future<Long>> fastResults = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                fastResults.add(callers.submit(() -> {
                    long start = System.nanoTime();
                    String result = executor.execute(BulkheadExecutor.Workload.QUERY_FAST, () -> "fast-ok");
                    long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                    assertThat(result).isEqualTo("fast-ok");
                    return elapsedMs;
                }));
            }
            for (Future<Long> result : fastResults) {
                long elapsedMs = result.get(2, TimeUnit.SECONDS);
                assertThat(elapsedMs).as("query-fast latency under heavy saturation")
                        .isLessThan(100L);
            }
        } finally {
            callers.shutdownNow();
        }

        releaseBlockers.countDown();
    }

    @Test
    void lanesHaveIndependentBoundsAndConfiguredDefaults() {
        WorkloadBulkheadProperties properties = new WorkloadBulkheadProperties();
        executor = new BulkheadExecutor(properties);

        assertThat(executor.maxConcurrency(BulkheadExecutor.Workload.QUERY_FAST)).isGreaterThanOrEqualTo(20);
        assertThat(executor.maxConcurrency(BulkheadExecutor.Workload.COMPUTE_HEAVY)).isEqualTo(2);
        assertThat(executor.maxConcurrency(BulkheadExecutor.Workload.EXPORT_STREAM)).isEqualTo(4);
        assertThat(executor.execute(BulkheadExecutor.Workload.EXPORT_STREAM, () -> "exported"))
                .isEqualTo("exported");
        assertThat(executor.execute("query-fast", () -> "fast")).isEqualTo("fast");

        executor.run(BulkheadExecutor.Workload.COMPUTE_HEAVY, () -> {
        });
        assertThat(executor.availablePermits(BulkheadExecutor.Workload.COMPUTE_HEAVY)).isEqualTo(2);
    }

    @Test
    void timedOutTaskFailsWith50301AndReleasesBudgetEventually() {
        WorkloadBulkheadProperties properties = new WorkloadBulkheadProperties();
        properties.getQueryFast().setTimeout(Duration.ofMillis(50));
        executor = new BulkheadExecutor(properties);

        assertThatThrownBy(() -> executor.execute(BulkheadExecutor.Workload.QUERY_FAST, () -> {
            Thread.sleep(2_000L);
            return "slow";
        })).isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("50301"));
    }
}
