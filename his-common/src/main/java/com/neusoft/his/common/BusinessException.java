package com.neusoft.his.common;

/**
 * 统一业务异常。messageKey 对应服务端中英文提示词条；args 用于占位符 {0}、{1}。
 * status 与 RestBean.status 一致：400 业务拒绝、401 未登录、403 越权、409 重复/并发冲突。
 */
public class BusinessException extends RuntimeException {

    private final String messageKey;
    private final Object[] args;
    private final int status;

    public BusinessException(String messageKey, int status, Object... args) {
        super(messageKey);
        this.messageKey = messageKey;
        this.status = status;
        this.args = args == null ? new Object[0] : args;
    }

    public static BusinessException badRequest(String messageKey, Object... args) {
        return new BusinessException(messageKey, 400, args);
    }

    public static BusinessException unauthorized(String messageKey, Object... args) {
        return new BusinessException(messageKey, 401, args);
    }

    public static BusinessException forbidden(String messageKey, Object... args) {
        return new BusinessException(messageKey, 403, args);
    }

    public static BusinessException conflict(String messageKey, Object... args) {
        return new BusinessException(messageKey, 409, args);
    }

    public String getMessageKey() {
        return messageKey;
    }

    public Object[] getArgs() {
        return args;
    }

    public int getStatus() {
        return status;
    }
}
