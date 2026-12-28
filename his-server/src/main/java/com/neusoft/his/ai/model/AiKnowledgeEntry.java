package com.neusoft.his.ai.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 只读审定知识条目（来自 ai/knowledge-base.json，不映射 MySQL 表）。
 * 字段与《AI 就医问答助手方案》V1.0 3.3 一致。
 */
public class AiKnowledgeEntry {

    private String key;
    private String category;
    private String questionZh;
    private String questionEn;
    private String answerZh;
    private String answerEn;
    private List<String> keywordsZh = new ArrayList<>();
    private List<String> keywordsEn = new ArrayList<>();
    private List<String> routeKeys = new ArrayList<>();
    private boolean enabled;

    public String question(String language) {
        return "en-US".equals(language) ? questionEn : questionZh;
    }

    public String answer(String language) {
        return "en-US".equals(language) ? answerEn : answerZh;
    }

    public List<String> keywords(String language) {
        return "en-US".equals(language) ? keywordsEn : keywordsZh;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getQuestionZh() {
        return questionZh;
    }

    public void setQuestionZh(String questionZh) {
        this.questionZh = questionZh;
    }

    public String getQuestionEn() {
        return questionEn;
    }

    public void setQuestionEn(String questionEn) {
        this.questionEn = questionEn;
    }

    public String getAnswerZh() {
        return answerZh;
    }

    public void setAnswerZh(String answerZh) {
        this.answerZh = answerZh;
    }

    public String getAnswerEn() {
        return answerEn;
    }

    public void setAnswerEn(String answerEn) {
        this.answerEn = answerEn;
    }

    public List<String> getKeywordsZh() {
        return keywordsZh;
    }

    public void setKeywordsZh(List<String> keywordsZh) {
        this.keywordsZh = keywordsZh == null ? new ArrayList<>() : new ArrayList<>(keywordsZh);
    }

    public List<String> getKeywordsEn() {
        return keywordsEn;
    }

    public void setKeywordsEn(List<String> keywordsEn) {
        this.keywordsEn = keywordsEn == null ? new ArrayList<>() : new ArrayList<>(keywordsEn);
    }

    public List<String> getRouteKeys() {
        return routeKeys;
    }

    public void setRouteKeys(List<String> routeKeys) {
        this.routeKeys = routeKeys == null ? new ArrayList<>() : new ArrayList<>(routeKeys);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
