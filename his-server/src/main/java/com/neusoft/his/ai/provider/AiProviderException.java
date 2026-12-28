package com.neusoft.his.ai.provider;

/** 可选模型调用异常：调用方捕获后统一降级，不向前端泄露原始错误、响应或密钥。 */
public class AiProviderException extends RuntimeException {

    public AiProviderException(String message) {
        super(message);
    }

    public AiProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
