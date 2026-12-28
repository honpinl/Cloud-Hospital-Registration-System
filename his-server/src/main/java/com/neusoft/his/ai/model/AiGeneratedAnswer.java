package com.neusoft.his.ai.model;

import java.util.ArrayList;
import java.util.List;

/** 可选模型的结构化候选输出；必须经服务端校验后才能返回前端。 */
public class AiGeneratedAnswer {

    private String answerText;
    private List<String> citedKnowledgeKeys = new ArrayList<>();

    public AiGeneratedAnswer() {
    }

    public AiGeneratedAnswer(String answerText, List<String> citedKnowledgeKeys) {
        this.answerText = answerText;
        this.citedKnowledgeKeys = citedKnowledgeKeys == null ? new ArrayList<>() : new ArrayList<>(citedKnowledgeKeys);
    }

    public String getAnswerText() {
        return answerText;
    }

    public void setAnswerText(String answerText) {
        this.answerText = answerText;
    }

    public List<String> getCitedKnowledgeKeys() {
        return citedKnowledgeKeys;
    }

    public void setCitedKnowledgeKeys(List<String> citedKnowledgeKeys) {
        this.citedKnowledgeKeys = citedKnowledgeKeys == null ? new ArrayList<>() : new ArrayList<>(citedKnowledgeKeys);
    }
}
