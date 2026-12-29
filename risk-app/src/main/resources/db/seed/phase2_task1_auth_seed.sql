-- Phase 2 Task 1 optional seed script (test / initialization environments).
-- Initializes the built-in super administrator padmin with a BCrypt password hash.
-- Plain-text password: Admin@12345  (BCrypt strength 10, 60-char hash for sys_users.PASSWORD varchar(64)).
-- Execute manually against the target database; this script is NOT part of automatic Flyway migrations.

INSERT INTO sys_users (USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG)
VALUES ('padmin', 'ROOT', '超级管理员',
        '$2a$10$2oqclenJHBtptA/mcEgaruP0wvGOwiwVq6d/O5nnmafehPrj6cYLK',
        1, 'S', 0, 'E')
ON DUPLICATE KEY UPDATE
    PASSWORD = VALUES(PASSWORD),
    STATUS = 1,
    ADMINFLAG = 'S',
    ERRORTIMES = 0,
    EFFECTFLAG = 'E';
