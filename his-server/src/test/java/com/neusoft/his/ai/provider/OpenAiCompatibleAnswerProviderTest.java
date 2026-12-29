package com.neusoft.his.ai.provider;

import com.neusoft.his.ai.config.AiProperties;
import com.neusoft.his.ai.model.AiGeneratedAnswer;
import com.neusoft.his.ai.model.AiKnowledgeEntry;
import com.neusoft.his.ai.model.AiPromptContext;
import com.neusoft.his.ai.model.AiRetrievalQuery;
import com.neusoft.his.ai.knowledge.AiKnowledgeBase;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiCompatibleAnswerProviderTest {

    private interface Handler {
        void handle(com.sun.net.httpserver.HttpExchange exchange) throws IOException;
    }

    private HttpServer startServer(Handler handler) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> handler.handle(exchange));
        server.start();
        return server;
    }

    private AiProperties props(int port) {
        AiProperties properties = new AiProperties();
        properties.setLlmEnabled(true);
        properties.setBaseUrl("http://127.0.0.1:" + port + "/v1");
        properties.setApiKey("test-key-do-not-leak");
        properties.setModel("test-model");
        properties.setTimeoutMs(2000);
        properties.setAllowInsecureLoopback(true);
        return properties;
    }

    private AiPromptContext context() {
        AiKnowledgeBase kb = new AiKnowledgeBase(new ClassPathResource(AiKnowledgeBase.RESOURCE_PATH));
        List<AiKnowledgeEntry> entries = kb.search(new AiRetrievalQuery("挂号后怎么退号？", "zh-CN", 3));
        return new AiPromptContext("挂号后怎么退号？ 联系方式[PHONE_REDACTED]", "zh-CN", entries);
    }

    @Test
    void callsOpenAiCompatibleEndpointWithControlledPayloadAndParsesStructuredAnswer() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> userAgent = new AtomicReference<>();
        AtomicReference<String> openCodeSession = new AtomicReference<>();
        String modelContent = "{\\\"answerText\\\":\\\"挂号后可在规定时间窗内退号，请以页面说明为准。\\\",\\\"citedKnowledgeKeys\\\":[\\\"cancel.registration\\\"]}";
        HttpServer server = startServer(exchange -> {
            path.set(exchange.getRequestURI().getPath());
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            userAgent.set(exchange.getRequestHeaders().getFirst("User-Agent"));
            openCodeSession.set(exchange.getRequestHeaders().getFirst("x-opencode-session"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String response = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"" + modelContent + "\"}}]}";
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        try {
            int port = server.getAddress().getPort();
            OpenAiCompatibleAnswerProvider provider = new OpenAiCompatibleAnswerProvider(props(port));
            AiGeneratedAnswer answer = provider.generate(context());
            assertThat(answer.getAnswerText()).contains("挂号后可在规定时间窗内退号");
            assertThat(answer.getCitedKnowledgeKeys()).containsExactly("cancel.registration");
            assertThat(path.get()).isEqualTo("/v1/chat/completions");
            assertThat(auth.get()).isEqualTo("Bearer test-key-do-not-leak");
            assertThat(userAgent.get()).isEqualTo("his-ai-qa/1.0");
            assertThat(openCodeSession.get()).isNull();
            assertThat(body.get()).contains("[PHONE_REDACTED]").doesNotContain("13800138000");
            assertThat(body.get()).contains("cancel.registration").contains("approvedEntries").contains("test-model");
            assertThat(body.get()).doesNotContain("test-key-do-not-leak");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rejectsMalformedHttpAndUnconfiguredOrInsecureEndpoints() throws Exception {
        HttpServer badJson = startServer(exchange -> {
            byte[] bytes = "{\"choices\":[{\"message\":{\"content\":\"not-json\"}}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        try {
            OpenAiCompatibleAnswerProvider provider = new OpenAiCompatibleAnswerProvider(props(badJson.getAddress().getPort()));
            assertThatThrownBy(() -> provider.generate(context())).isInstanceOf(AiProviderException.class);
        } finally {
            badJson.stop(0);
        }

        HttpServer http500 = startServer(exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        try {
            OpenAiCompatibleAnswerProvider provider = new OpenAiCompatibleAnswerProvider(props(http500.getAddress().getPort()));
            assertThatThrownBy(() -> provider.generate(context())).isInstanceOf(AiProviderException.class);
        } finally {
            http500.stop(0);
        }

        OpenAiCompatibleAnswerProvider unconfigured = new OpenAiCompatibleAnswerProvider(new AiProperties());
        assertThatThrownBy(() -> unconfigured.generate(context())).isInstanceOf(AiProviderException.class);

        AiProperties insecure = props(443);
        insecure.setAllowInsecureLoopback(false);
        insecure.setBaseUrl("http://127.0.0.1:443/v1");
        assertThatThrownBy(() -> new OpenAiCompatibleAnswerProvider(insecure).generate(context()))
                .isInstanceOf(AiProviderException.class).hasMessageContaining("HTTPS");

        AiProperties remoteHttp = props(443);
        remoteHttp.setAllowInsecureLoopback(true);
        remoteHttp.setBaseUrl("http://example.com/v1");
        assertThatThrownBy(() -> new OpenAiCompatibleAnswerProvider(remoteHttp).generate(context()))
                .isInstanceOf(AiProviderException.class).hasMessageContaining("HTTPS");
    }

    @Test
    void usesGeneralPromptWhenNoApprovedEntriesAreSupplied() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        String modelContent = "{\\\"answerText\\\":\\\"我无法获取实时天气，请查看当地天气预报。\\\",\\\"citedKnowledgeKeys\\\":[]}";
        String response = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"" + modelContent + "\"}}]}";
        HttpServer server = startServer(exchange -> {
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        try {
            OpenAiCompatibleAnswerProvider provider = new OpenAiCompatibleAnswerProvider(props(server.getAddress().getPort()));
            AiGeneratedAnswer answer = provider.generate(new AiPromptContext("今天天气怎么样", "zh-CN", List.of()));
            assertThat(answer.getAnswerText()).contains("天气预报");
            assertThat(answer.getCitedKnowledgeKeys()).isEmpty();
            assertThat(body.get()).contains("general knowledge").contains("approvedEntries").doesNotContain("citedKnowledgeKeys must be a non-empty subset");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void recognizesOpenCodeEndpointHostsForSessionHeader() {
        assertThat(OpenAiCompatibleAnswerProvider.isOpenCodeEndpoint(java.net.URI.create("https://opencode.ai/inference/go/openai/v1"))).isTrue();
        assertThat(OpenAiCompatibleAnswerProvider.isOpenCodeEndpoint(java.net.URI.create("https://opencode.ai/inference/openai/v1"))).isTrue();
        assertThat(OpenAiCompatibleAnswerProvider.isOpenCodeEndpoint(java.net.URI.create("https://api.example.com/v1"))).isFalse();
        assertThat(OpenAiCompatibleAnswerProvider.isOpenCodeEndpoint(java.net.URI.create("https://evil-opencode.ai/v1"))).isFalse();
    }

    @Test
    void retriesOnceWithoutResponseFormatWhenProviderRejectsThatParameter() throws Exception {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        String modelContent = "{\\\"answerText\\\":\\\"挂号后可在规定时间窗内退号。\\\",\\\"citedKnowledgeKeys\\\":[\\\"cancel.registration\\\"]}";
        String okResponse = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"" + modelContent + "\"}}]}";
        HttpServer server = startServer(exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            calls.incrementAndGet();
            if (body.contains("response_format")) {
                byte[] err = "{\"error\":\"response_format is not supported\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(400, err.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(err);
                }
                return;
            }
            byte[] bytes = okResponse.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        try {
            int port = server.getAddress().getPort();
            OpenAiCompatibleAnswerProvider provider = new OpenAiCompatibleAnswerProvider(props(port));
            AiGeneratedAnswer answer = provider.generate(context());
            assertThat(answer.getAnswerText()).contains("规定时间窗内退号");
            assertThat(answer.getCitedKnowledgeKeys()).containsExactly("cancel.registration");
            assertThat(calls.get()).isEqualTo(2);
        } finally {
            server.stop(0);
        }
    }
}
