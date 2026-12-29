package com.neusoft.his.ai.knowledge;

import com.neusoft.his.ai.model.AiKnowledgeEntry;
import com.neusoft.his.ai.model.AiRetrievalQuery;
import com.neusoft.his.ai.model.AiRouteKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiKnowledgeBaseTest {

    private static AiKnowledgeBase knowledgeBase;

    @BeforeAll
    static void load() {
        knowledgeBase = new AiKnowledgeBase(new ClassPathResource(AiKnowledgeBase.RESOURCE_PATH));
    }

    @Test
    void loadsVersionedBilingualApprovedKnowledge() {
        assertThat(knowledgeBase.knowledgeVersion()).isEqualTo("1.1.0");
        assertThat(knowledgeBase.updatedAt()).isEqualTo("2026-12-28");
        assertThat(knowledgeBase.enabledEntries()).hasSizeBetween(15, 20);
        assertThat(knowledgeBase.enabledEntries()).hasSize(20);
        assertThat(knowledgeBase.allEntries()).hasSize(20);

        Set<String> keys = new HashSet<>();
        Set<String> categories = new HashSet<>();
        for (AiKnowledgeEntry entry : knowledgeBase.enabledEntries()) {
            assertThat(keys.add(entry.getKey())).isTrue();
            assertThat(entry.getCategory()).isNotBlank();
            assertThat(entry.getQuestionZh()).isNotBlank();
            assertThat(entry.getQuestionEn()).isNotBlank();
            assertThat(entry.getAnswerZh()).isNotBlank();
            assertThat(entry.getAnswerEn()).isNotBlank();
            assertThat(entry.getKeywordsZh()).isNotEmpty();
            assertThat(entry.getKeywordsEn()).isNotEmpty();
            for (String routeKey : entry.getRouteKeys()) {
                assertThat(AiRouteKey.valueOf(routeKey)).isNotNull();
            }
            categories.add(entry.getCategory());
        }
        // 覆盖方案要求的主题组：挂号/账号、退号退费、门诊医技、处方取药退药、包容性使用、隐私与人工求助、AI 边界与自述
        assertThat(categories).contains("REGISTRATION", "REFUND", "PHARMACY", "ACCESSIBILITY",
                "PRIVACY", "AI_BOUNDARY", "PAYMENT", "VISIT");
    }

    @Test
    void retrievesChineseCancellationEntryAsTopOne() {
        List<AiKnowledgeEntry> result = knowledgeBase.search(new AiRetrievalQuery("挂号后怎么退号？", "zh-CN", 3));
        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getKey()).isEqualTo("cancel.registration");
        assertThat(result.get(0).getRouteKeys()).contains("MY_REGISTRATIONS");
    }

    @Test
    void retrievesEnglishAccessibilityEntry() {
        List<AiKnowledgeEntry> result = knowledgeBase.search(
                new AiRetrievalQuery("How do I enable elder-friendly mode and larger text?", "en-US", 3));
        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getKey()).isEqualTo("accessibility.preferences");
        assertThat(result.get(0).getRouteKeys()).containsExactly("PREFERENCES");
    }

    @Test
    void retrievesExpectedEntriesForRepresentativeQuestions() {
        assertThat(knowledgeBase.search(new AiRetrievalQuery("线上预约要先付款吗？", "zh-CN", 3)).get(0).getKey())
                .isEqualTo("registration.online");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("怎么查号源挂号", "zh-CN", 3)).get(0).getKey())
                .isEqualTo("schedule.search");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("已经拿到药了怎么退药退费？", "zh-CN", 3)).get(0).getKey())
                .isEqualTo("return.drugs");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("医技结果什么时候医生能看到？", "zh-CN", 3)).get(0).getKey())
                .isEqualTo("results.tech");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("怎么切换中文和英文？", "zh-CN", 3)).get(0).getKey())
                .isEqualTo("language.switch");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("what can you do", "en-US", 3)).get(0).getKey())
                .isEqualTo("assistant.greeting");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("你好", "zh-CN", 3)).get(0).getKey())
                .isEqualTo("assistant.greeting");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("你是谁？", "zh-CN", 3)).get(0).getKey())
                .isEqualTo("assistant.greeting");
        assertThat(knowledgeBase.search(new AiRetrievalQuery("hello", "en-US", 3)).get(0).getKey())
                .isEqualTo("assistant.greeting");
    }

    @Test
    void p1ReviewedAnswersUseCurrentInsuranceRefundAndNotificationFacts() {
        AiKnowledgeEntry payment = knowledgeBase.search(new AiRetrievalQuery("医保卡怎么付？", "zh-CN", 3)).get(0);
        assertThat(payment.getKey()).isEqualTo("payment.methods");
        assertThat(payment.getAnswerZh()).contains("模拟读卡成功", "120秒", "读卡失败").doesNotContain("暂未开放", "入口已隐藏");

        AiKnowledgeEntry cancel = knowledgeBase.search(new AiRetrievalQuery("退号倒计时还剩多久？", "zh-CN", 3)).get(0);
        assertThat(cancel.getKey()).isEqualTo("cancel.registration");
        assertThat(cancel.getAnswerZh()).contains("实时倒计时", "服务端");
        assertThat(cancel.getAnswerEn()).contains("live countdown", "server");

        AiKnowledgeEntry refund = knowledgeBase.search(new AiRetrievalQuery("退费进度怎么看，可以报告异常吗？", "zh-CN", 3)).get(0);
        assertThat(refund.getKey()).isEqualTo("calendar.refund.progress");
        assertThat(refund.getAnswerZh()).contains("费用与凭据", "异常复核", "actualFundsMoved").doesNotContain("即时显示");
        assertThat(refund.getAnswerZh()).contains("模拟处理中");

        AiKnowledgeEntry sms = knowledgeBase.search(new AiRetrievalQuery("在哪里看模拟短信通知？", "zh-CN", 3)).get(0);
        assertThat(sms.getKey()).isEqualTo("notifications.simulated");
        assertThat(sms.getRouteKeys()).containsExactly("NOTIFICATIONS");
        assertThat(sms.getAnswerZh()).contains("不连接运营商", "已模拟发送");
        assertThat(sms.getAnswerEn()).contains("No carrier is connected", "Simulated as sent");
    }

    @Test
    void limitsTopKAndReturnsEmptyForUnknownQuestion() {
        assertThat(knowledgeBase.search(new AiRetrievalQuery("退号 退费 退药 取药", "zh-CN", 1))).hasSizeLessThanOrEqualTo(1);
        assertThat(knowledgeBase.search(new AiRetrievalQuery("退号 退费 退药 取药", "zh-CN", 2))).hasSizeLessThanOrEqualTo(2);
        assertThat(knowledgeBase.search(new AiRetrievalQuery("退号 退费 退药 取药", "zh-CN", 3))).hasSizeLessThanOrEqualTo(3);
        assertThat(knowledgeBase.search(new AiRetrievalQuery("今天天气怎么样", "zh-CN", 3))).isEmpty();
        assertThat(knowledgeBase.search(new AiRetrievalQuery("   ", "zh-CN", 3))).isEmpty();
        assertThatThrownBy(() -> new AiRetrievalQuery("q", "zh-CN", 4)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AiRetrievalQuery("q", "zh-CN", 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void excludesDisabledEntriesAndRejectsInvalidKnowledgeFiles() {
        String validEntry = """
                {"key":"a.enabled","category":"REGISTRATION","questionZh":"怎么挂号","questionEn":"How to book",
                 "answerZh":"请先登录后预约。","answerEn":"Sign in and book.","keywordsZh":["挂号"],"keywordsEn":["book"],
                 "routeKeys":["SCHEDULE_SEARCH"],"enabled":true}
                """;
        String disabledEntry = """
                {"key":"b.disabled","category":"REGISTRATION","questionZh":"挂号","questionEn":"book",
                 "answerZh":"旧规则","answerEn":"old","keywordsZh":["挂号"],"keywordsEn":["book"],
                 "routeKeys":[],"enabled":false}
                """;
        String json = "{\"knowledgeVersion\":\"test-1\",\"updatedAt\":\"2026-12-27\",\"entries\":[" + validEntry + "," + disabledEntry + "]}";
        AiKnowledgeBase custom = new AiKnowledgeBase(new ByteArrayResource(json.getBytes(StandardCharsets.UTF_8)));
        assertThat(custom.enabledEntries()).extracting(AiKnowledgeEntry::getKey).containsExactly("a.enabled");
        assertThat(custom.search(new AiRetrievalQuery("怎么挂号", "zh-CN", 3)))
                .extracting(AiKnowledgeEntry::getKey).containsExactly("a.enabled");

        String badRoute = json.replace("\"routeKeys\":[\"SCHEDULE_SEARCH\"]", "\"routeKeys\":[\"https://evil.example\"]");
        assertThatThrownBy(() -> new AiKnowledgeBase(new ByteArrayResource(badRoute.getBytes(StandardCharsets.UTF_8))))
                .isInstanceOf(IllegalStateException.class);
        String duplicate = "{\"knowledgeVersion\":\"t\",\"updatedAt\":\"2026-12-27\",\"entries\":[" + validEntry + "," + validEntry + "]}";
        assertThatThrownBy(() -> new AiKnowledgeBase(new ByteArrayResource(duplicate.getBytes(StandardCharsets.UTF_8))))
                .isInstanceOf(IllegalStateException.class);
    }
}
