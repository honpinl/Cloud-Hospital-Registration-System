package com.neusoft.his.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 问答配置（前缀 app.ai）。在线模型默认关闭；未配置密钥时知识库直答与安全拒答仍完整可用。
 * 环境变量映射：APP_AI_LLM_ENABLED / APP_AI_BASE_URL / APP_AI_API_KEY / APP_AI_MODEL / APP_AI_TIMEOUT_MS。
 */
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    private boolean llmEnabled = false;
    private String baseUrl = "";
    private String apiKey = "";
    private String model = "";
    private long timeoutMs = 8000;
    private int rateLimitPerMinute = 10;
    private int maxQuestionLength = 300;
    private int topK = 3;
    private int maxAnswerLength = 2000;
    private boolean trustForwardedFor = false;
    private boolean allowInsecureLoopback = false;
    /** 调用外部模型时标识本应用的 User-Agent（OpenCode Go 等网关要求使用自己的客户端标识，而非通用 HTTP 库名）。 */
    private String userAgent = "his-ai-qa/1.0";

    public boolean isLlmEnabled() {
        return llmEnabled;
    }

    public void setLlmEnabled(boolean llmEnabled) {
        this.llmEnabled = llmEnabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public int getRateLimitPerMinute() {
        return rateLimitPerMinute;
    }

    public void setRateLimitPerMinute(int rateLimitPerMinute) {
        this.rateLimitPerMinute = rateLimitPerMinute;
    }

    public int getMaxQuestionLength() {
        return maxQuestionLength;
    }

    public void setMaxQuestionLength(int maxQuestionLength) {
        this.maxQuestionLength = maxQuestionLength;
    }

    public int getTopK() {
        return topK;
    }

    public void setTopK(int topK) {
        this.topK = topK;
    }

    public int getMaxAnswerLength() {
        return maxAnswerLength;
    }

    public void setMaxAnswerLength(int maxAnswerLength) {
        this.maxAnswerLength = maxAnswerLength;
    }

    public boolean isTrustForwardedFor() {
        return trustForwardedFor;
    }

    public void setTrustForwardedFor(boolean trustForwardedFor) {
        this.trustForwardedFor = trustForwardedFor;
    }

    public boolean isAllowInsecureLoopback() {
        return allowInsecureLoopback;
    }

    public void setAllowInsecureLoopback(boolean allowInsecureLoopback) {
        this.allowInsecureLoopback = allowInsecureLoopback;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }
}
