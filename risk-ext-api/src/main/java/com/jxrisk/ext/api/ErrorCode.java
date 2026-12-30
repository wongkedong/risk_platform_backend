package com.jxrisk.ext.api;

/**
 * Five-digit segmented error codes.
 * Segments: 10xxx common, 20xxx model/dialect, 30xxx ETL, 40xxx fin ACL,
 * 50xxx batch ACL, 60xxx business, 70xxx auth, 80xxx cache/infra, 90xxx system.
 */
public enum ErrorCode {

    INVALID_PARAMETER("10001", "参数非法"),
    IDEMPOTENCY_CONFLICT("10409", "幂等冲突"),
    MODEL_NOT_FOUND("20001", "模型不存在"),
    SQL_SAFETY_REJECTED("20002", "SQL 安全校验拒绝"),
    UNSUPPORTED_DIALECT("20003", "不支持的数据库方言"),
    MODEL_CYCLE_DETECTED("20004", "模型循环引用"),
    ETL_READ_FAILED("30001", "ETL 读取失败"),
    ETL_ROW_COUNT_MISMATCH("30002", "ETL 行数校验不一致"),
    ETL_PROCESS_FAILED("30003", "ETL 处理校验失败"),
    ETL_WRITE_FAILED("30004", "ETL 写入合并失败"),
    FIN_UNREACHABLE("40001", "算法服务不可达"),
    FIN_EXECUTION_FAILED("40002", "算法服务返回失败"),
    FIN_DB_PROCEDURE_FAILED("40003", "算法数据库过程执行失败"),
    FIN_TIMEOUT("40004", "算法服务超时"),
    FIN_RESULT_CONTRACT_MISMATCH("40005", "算法结果结构不符契约"),
    BATCH_SUBMIT_FAILED("50001", "批处理任务受理失败"),
    BATCH_POLL_TIMEOUT("50002", "批处理状态轮询超时"),
    BATCH_CANCEL_FAILED("50003", "批处理取消失败"),
    BULKHEAD_REJECTED("50301", "计算资源舱壁繁忙，请稍后重试"),
    ENTITY_DELETE_BLOCKED("61001", "实体被下游引用，禁止删除"),
    UNAUTHENTICATED("70001", "未登录或登录已过期"),
    TOKEN_INVALID("70002", "访问令牌无效或已过期"),
    FORBIDDEN("70003", "无权限访问该资源"),
    ACCOUNT_LOCKED("70004", "账号已锁定，请稍后再试"),
    PASSWORD_REUSE("70005", "新密码不能与最近使用过的密码相同"),
    CACHE_DEGRADED("80001", "缓存降级"),
    SYSTEM_ERROR("90000", "系统异常");

    private final String code;
    private final String defaultMessage;

    ErrorCode(String code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public String code() {
        return code;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
