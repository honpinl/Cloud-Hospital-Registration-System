package com.neusoft.his.ai.model;

/**
 * 公开 AI 问答输入 DTO：仅 question 与 language，不接收账号、患者、挂号、病历或任何业务上下文。
 * 字段校验在 AiQaAppService 中执行，以便返回本地化错误提示。
 */
public class AskAiQuestionCommand {

    private String question;
    private String language;

    public AskAiQuestionCommand() {
    }

    public AskAiQuestionCommand(String question, String language) {
        this.question = question;
        this.language = language;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }
}
