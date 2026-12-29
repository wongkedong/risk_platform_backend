package com.jxrisk.app.platform.cache;

import com.jxdatamid.spi.infra.DistributedLockSpi;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Local in-process implementation of {@link DistributedLockSpi} for light infrastructure mode.
 */
@Component
public class LocalDistributedLock implements DistributedLockSpi {

    private static final Duration DEFAULT_LEASE = Duration.ofSeconds(60);

    private final ConcurrentMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    @Override
    public Optional<LockHandle> tryAcquire(String lockKey, Duration leaseTime) {
        if (lockKey == null || lockKey.isBlank()) {
            throw new IllegalArgumentException("lockKey must not be blank");
        }
        ReentrantLock lock = locks.computeIfAbsent(lockKey, key -> new ReentrantLock(true));
        if (lock.isHeldByCurrentThread()) {
            return Optional.empty();
        }
        if (lock.tryLock()) {
            return Optional.of(new LocalLockHandle(lockKey, lock, effectiveLease(leaseTime)));
        }
        return Optional.empty();
    }

    @Override
    public LockHandle acquire(String lockKey, Duration waitTime, Duration leaseTime) {
        if (lockKey == null || lockKey.isBlank()) {
            throw new IllegalArgumentException("lockKey must not be blank");
        }
        ReentrantLock lock = locks.computeIfAbsent(lockKey, key -> new ReentrantLock(true));
        if (lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("Local lock already held by current thread: " + lockKey);
        }
        Duration wait = waitTime == null || waitTime.isNegative() ? Duration.ZERO : waitTime;
        try {
            boolean acquired = lock.tryLock(wait.toNanos(), TimeUnit.NANOSECONDS);
            if (!acquired) {
                throw new IllegalStateException("Failed to acquire local lock within " + wait + ": " + lockKey);
            }
            return new LocalLockHandle(lockKey, lock, effectiveLease(leaseTime));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while acquiring local lock: " + lockKey, ex);
        }
    }

    private static Duration effectiveLease(Duration leaseTime) {
        if (leaseTime == null || leaseTime.isZero() || leaseTime.isNegative()) {
            return DEFAULT_LEASE;
        }
        return leaseTime;
    }

    public boolean isLocked(String lockKey) {
        ReentrantLock lock = locks.get(lockKey);
        return lock != null && lock.isLocked();
    }

    private static final class LocalLockHandle implements LockHandle {

        private final String lockKey;
        private final ReentrantLock lock;
        private final long expireAtNanos;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private LocalLockHandle(String lockKey, ReentrantLock lock, Duration leaseTime) {
            this.lockKey = lockKey;
            this.lock = lock;
            this.expireAtNanos = System.nanoTime() + leaseTime.toNanos();
        }

        @Override
        public String lockKey() {
            return lockKey;
        }

        @Override
        public boolean isHeld() {
            return !closed.get() && System.nanoTime() < expireAtNanos && lock.isHeldByCurrentThread();
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true) && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
