package com.neusoft.his.handler;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.TechOrder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 三类医技结果表单的公共校验骨架。
 * 结果文本采用纯文本模板，每行一个字段：字段名：内容；不支持 HTML、未知字段或重复字段。
 */
abstract class AbstractTechOrderHandler implements TechOrderHandler {

    private static final Pattern HTML_TAG = Pattern.compile("(?i)<\\s*/?\\s*[a-z][^>]*>");
    private static final int MAX_FIELD_LENGTH = 1000;

    private final List<String> allowedLabels;
    private final List<String> requiredLabels;

    protected AbstractTechOrderHandler(List<String> allowedLabels, List<String> requiredLabels) {
        this.allowedLabels = List.copyOf(allowedLabels);
        this.requiredLabels = List.copyOf(requiredLabels);
    }

    @Override
    public void validateResultDraft(String draft) {
        Map<String, String> fields = parse(draft);
        boolean anyValue = fields.values().stream().anyMatch(value -> !value.isBlank());
        if (!anyValue) {
            throw BusinessException.badRequest("tech.result.draft_empty", exampleTemplate());
        }
    }

    @Override
    public void validateCompletion(String resultContent) {
        Map<String, String> fields = parse(resultContent);
        for (String label : requiredLabels) {
            String value = fields.get(label);
            if (value == null || value.isBlank()) {
                throw BusinessException.badRequest("tech.result.required_field_missing", label);
            }
        }
        validateTypedCompletion(fields);
    }

    /** 类型特有的正式结果规则（例如检验结果必须含可读数值或明确结果词）。 */
    protected void validateTypedCompletion(Map<String, String> fields) {
        // 默认无额外规则
    }

    protected abstract String templateDescription();

    protected abstract String exampleTemplate();

    protected Map<String, String> parse(String content) {
        if (content == null || content.isBlank()) {
            throw BusinessException.badRequest("tech.result.empty");
        }
        if (content.length() > TechOrder.MAX_RESULT_LENGTH) {
            throw BusinessException.badRequest("tech.result.too_long");
        }
        if (HTML_TAG.matcher(content).find()) {
            throw BusinessException.badRequest("tech.result.html_not_allowed");
        }
        Map<String, String> fields = new LinkedHashMap<>();
        String[] lines = content.split("\\R", -1);
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            int separator = line.indexOf('：');
            if (separator < 0) {
                separator = line.indexOf(':');
            }
            if (separator <= 0) {
                throw BusinessException.badRequest("tech.result.format_invalid", templateDescription());
            }
            String label = line.substring(0, separator).trim();
            String value = line.substring(separator + 1).trim();
            if (!allowedLabels.contains(label)) {
                throw BusinessException.badRequest("tech.result.label_invalid", label, templateDescription());
            }
            if (fields.containsKey(label)) {
                throw BusinessException.badRequest("tech.result.label_duplicate", label);
            }
            if (value.length() > MAX_FIELD_LENGTH) {
                throw BusinessException.badRequest("tech.result.field_too_long", label, MAX_FIELD_LENGTH);
            }
            fields.put(label, value);
        }
        return fields;
    }
}
