package com.neusoft.his.ai.privacy;

import com.neusoft.his.ai.model.MaskResult;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 规则脱敏组件：仅对当前问题中的手机号、证件号、银行卡号、邮箱等模式做替换，供可选外部模型调用前使用。
 * 不接触账号或患者档案，不读取业务数据，不保存原文或脱敏结果；日志中不得出现原文。
 */
@Component
public class AiPrivacyMasker {

    private static final Pattern EMAIL = Pattern.compile("(?i)(?<![A-Za-z0-9._%+-])[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}(?![A-Za-z0-9._%+-])");
    private static final Pattern ID_CARD = Pattern.compile("(?<![0-9A-Za-z])\\d{17}[\\dXx](?![0-9A-Za-z])");
    private static final Pattern MOBILE = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern BANK_CARD = Pattern.compile("(?<!\\d)\\d{16,19}(?!\\d)");
    private static final String EMAIL_TOKEN = "[EMAIL_REDACTED]";
    private static final String ID_TOKEN = "[ID_REDACTED]";
    private static final String PHONE_TOKEN = "[PHONE_REDACTED]";
    private static final String CARD_TOKEN = "[CARD_REDACTED]";

    public MaskResult mask(String text) {
        if (text == null || text.isEmpty()) {
            return new MaskResult("", 0);
        }
        String masked = text;
        int count = 0;
        Replacement email = replace(masked, EMAIL, EMAIL_TOKEN);
        masked = email.text;
        count += email.count;
        Replacement id = replace(masked, ID_CARD, ID_TOKEN);
        masked = id.text;
        count += id.count;
        Replacement phone = replace(masked, MOBILE, PHONE_TOKEN);
        masked = phone.text;
        count += phone.count;
        Replacement card = replace(masked, BANK_CARD, CARD_TOKEN);
        masked = card.text;
        count += card.count;
        return new MaskResult(masked, count);
    }

    private static Replacement replace(String text, Pattern pattern, String token) {
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(builder, Matcher.quoteReplacement(token));
            count++;
        }
        matcher.appendTail(builder);
        return new Replacement(builder.toString(), count);
    }

    private record Replacement(String text, int count) {
    }
}
