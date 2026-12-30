package com.jxrisk.app.platform.resilience;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration properties for the workload bulkheads under {@code platform.resilience.*}.
 *
 * <p>Interactive queries ({@code query-fast}) are isolated from heavy recomputation
 * ({@code compute-heavy}) and streaming exports ({@code export-stream}) using independent
 * bounded thread pools plus concurrency semaphores.</p>
 */
@ConfigurationProperties(prefix = "platform.resilience")
public class WorkloadBulkheadProperties {

    private Lane queryFast = Lane.queryFastDefaults();
    private Lane computeHeavy = Lane.computeHeavyDefaults();
    private Lane exportStream = Lane.exportStreamDefaults();

    public Lane getQueryFast() {
        return queryFast;
    }

    public void setQueryFast(Lane queryFast) {
        this.queryFast = queryFast == null ? Lane.queryFastDefaults() : queryFast;
    }

    public Lane getComputeHeavy() {
        return computeHeavy;
    }

    public void setComputeHeavy(Lane computeHeavy) {
        this.computeHeavy = computeHeavy == null ? Lane.computeHeavyDefaults() : computeHeavy;
    }

    public Lane getExportStream() {
        return exportStream;
    }

    public void setExportStream(Lane exportStream) {
        this.exportStream = exportStream == null ? Lane.exportStreamDefaults() : exportStream;
    }

    public static class Lane {

        private int maxConcurrency = 8;
        private int queueCapacity = 64;
        private Duration timeout = Duration.ofSeconds(10);
        private String threadNamePrefix = "bulkhead-";

        public static Lane queryFastDefaults() {
            Lane lane = new Lane();
            lane.setMaxConcurrency(32);
            lane.setQueueCapacity(256);
            lane.setTimeout(Duration.ofSeconds(10));
            lane.setThreadNamePrefix("query-fast-");
            return lane;
        }

        public static Lane computeHeavyDefaults() {
            Lane lane = new Lane();
            lane.setMaxConcurrency(2);
            lane.setQueueCapacity(8);
            lane.setTimeout(Duration.ofMinutes(30));
            lane.setThreadNamePrefix("compute-heavy-");
            return lane;
        }

        public static Lane exportStreamDefaults() {
            Lane lane = new Lane();
            lane.setMaxConcurrency(4);
            lane.setQueueCapacity(16);
            lane.setTimeout(Duration.ofMinutes(10));
            lane.setThreadNamePrefix("export-stream-");
            return lane;
        }

        public int getMaxConcurrency() {
            return maxConcurrency;
        }

        public void setMaxConcurrency(int maxConcurrency) {
            this.maxConcurrency = maxConcurrency;
        }

        public int getQueueCapacity() {
            return queueCapacity;
        }

        public void setQueueCapacity(int queueCapacity) {
            this.queueCapacity = queueCapacity;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public String getThreadNamePrefix() {
            return threadNamePrefix;
        }

        public void setThreadNamePrefix(String threadNamePrefix) {
            this.threadNamePrefix = threadNamePrefix;
        }
    }
}
