package com.neusoft.his.ai.model;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 问答对外展示对象。字段集合由约定固定：answerText、language、answerMode、
 * citedKnowledgeKeys、suggestedActions、disclaimer；不新增工具调用、链接或业务命令字段。
 */
public class AiAnswerVO {

    private String answerText;
    private String language;
    private AiAnswerMode answerMode;
    private List<String> citedKnowledgeKeys = new ArrayList<>();
    private List<AiSuggestedActionVO> suggestedActions = new ArrayList<>();
    private String disclaimer;

    public AiAnswerVO() {
    }

    public AiAnswerVO(String answerText, String language, AiAnswerMode answerMode,
                      List<String> citedKnowledgeKeys, List<AiSuggestedActionVO> suggestedActions, String disclaimer) {
        this.answerText = answerText;
        this.language = language;
        this.answerMode = answerMode;
        this.citedKnowledgeKeys = citedKnowledgeKeys == null ? new ArrayList<>() : new ArrayList<>(citedKnowledgeKeys);
        this.suggestedActions = suggestedActions == null ? new ArrayList<>() : new ArrayList<>(suggestedActions);
        this.disclaimer = disclaimer;
    }

    public String getAnswerText() {
        return answerText;
    }

    public void setAnswerText(String answerText) {
        this.answerText = answerText;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public AiAnswerMode getAnswerMode() {
        return answerMode;
    }

    public void setAnswerMode(AiAnswerMode answerMode) {
        this.answerMode = answerMode;
    }

    public List<String> getCitedKnowledgeKeys() {
        return citedKnowledgeKeys;
    }

    public void setCitedKnowledgeKeys(List<String> citedKnowledgeKeys) {
        this.citedKnowledgeKeys = citedKnowledgeKeys == null ? new ArrayList<>() : new ArrayList<>(citedKnowledgeKeys);
    }

    public List<AiSuggestedActionVO> getSuggestedActions() {
        return suggestedActions;
    }

    public void setSuggestedActions(List<AiSuggestedActionVO> suggestedActions) {
        this.suggestedActions = suggestedActions == null ? new ArrayList<>() : new ArrayList<>(suggestedActions);
    }

    public String getDisclaimer() {
        return disclaimer;
    }

    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }
}
