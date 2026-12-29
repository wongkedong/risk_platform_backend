package com.jxrisk.app.platform.auth;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Brute-force protection: consecutive login failures are tracked in {@code sys_users.ERRORTIMES}
 * and, once the threshold is reached, a lock row is written to {@code tm_user_lock}.
 */
@Service
public class AccountLockService {

    private static final String LOCK_TYPE_LOGIN_FAILURE = "LOGIN_FAILURE";

    private final AuthRepository repository;
    private final PlatformSecurityProperties properties;

    public AccountLockService(AuthRepository repository, PlatformSecurityProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    public void assertNotLocked(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        Optional<AuthRepository.LockRow> lock = repository.findActiveLock(userId);
        if (lock.isEmpty()) {
            return;
        }
        AuthRepository.LockRow row = lock.get();
        Instant now = Instant.now();
        if (row.lockEndTime() != null && !row.lockEndTime().isAfter(now)) {
            repository.unlockUser(userId, "LOCK_EXPIRED");
            repository.resetLoginErrors(userId, now);
            return;
        }
        throw new PlatformException(ErrorCode.ACCOUNT_LOCKED, "账号已锁定，请稍后再试");
    }

    /**
     * Records a failed authentication attempt.
     *
     * @return {@code true} when the account has reached the failure threshold and is now locked
     */
    public boolean recordFailure(String userId, String ipAddress) {
        if (userId == null || userId.isBlank()) {
            return false;
        }
        Instant now = Instant.now();
        int maxFailures = Math.max(1, properties.getLock().getMaxFailures());
        int errors = repository.incrementErrorTimes(userId, now);
        if (errors < 0) {
            // Unknown user: still track consecutive failures by lock rows.
            errors = repository.findLatestLock(userId)
                    .map(row -> (row.errorCount() == null ? 0 : row.errorCount()) + 1)
                    .orElse(1);
        }
        if (errors < maxFailures) {
            return false;
        }
        long lockMinutes = Math.max(1L, properties.getLock().getLockDuration().toMinutes());
        Instant lockEnd = now.plus(properties.getLock().getLockDuration());
        Optional<AuthRepository.LockRow> active = repository.findActiveLock(userId);
        if (active.isPresent()) {
            repository.updateLockActive(active.get().id(), errors, now, (int) lockMinutes, lockEnd, ipAddress);
        } else {
            repository.insertLock(UUID.randomUUID().toString().replace("-", ""), userId, errors,
                    LOCK_TYPE_LOGIN_FAILURE, "连续登录失败达到阈值", now, (int) lockMinutes, lockEnd, ipAddress);
        }
        return true;
    }

    public void recordSuccess(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        Instant now = Instant.now();
        repository.unlockUser(userId, "LOGIN_SUCCESS");
        repository.resetLoginErrors(userId, now);
    }
}
