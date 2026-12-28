package com.neusoft.his.ai.config;

import com.neusoft.his.ai.provider.OpenAiCompatibleAnswerProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * AI 模块装配：不新增 Maven 模块、端口、业务表或 Mapper。
 * 仅当 app.ai.llm-enabled=true 时注册可选的 OpenAI-compatible 服务端适配器；
 * 默认（false）不创建该 Bean，AiQaAppService 始终以 KNOWLEDGE_BASE 直答工作。
 */
@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfiguration {

    @Bean(destroyMethod = "shutdownNow")
    public ExecutorService aiProviderExecutor() {
        return Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "ai-provider-call");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.ai", name = "llm-enabled", havingValue = "true")
    public OpenAiCompatibleAnswerProvider openAiCompatibleAnswerProvider(AiProperties properties) {
        return new OpenAiCompatibleAnswerProvider(properties);
    }
}
