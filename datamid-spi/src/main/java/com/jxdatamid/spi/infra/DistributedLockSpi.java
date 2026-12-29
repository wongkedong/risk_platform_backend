package com.jxdatamid.spi.infra;

import java.time.Duration;
import java.util.Optional;

/**
 * Dual-mode distributed lock SPI (local in-process lock or heavy distributed lock).
 */
public interface DistributedLockSpi {

    Optional<LockHandle> tryAcquire(String lockKey, Duration leaseTime);

    LockHandle acquire(String lockKey, Duration waitTime, Duration leaseTime);

    interface LockHandle extends AutoCloseable {

        String lockKey();

        boolean isHeld();

        @Override
        void close();
    }
}
