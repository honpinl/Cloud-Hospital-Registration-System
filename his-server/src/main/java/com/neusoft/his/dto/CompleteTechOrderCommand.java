package com.neusoft.his.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 提交医技正式结果并完成（WF-TECH-03 / FR-31）。 */
public class CompleteTechOrderCommand {

    @NotBlank(message = "正式结果不能为空")
    @Size(max = 2000, message = "正式结果长度不能超过 2000 字符")
    private String resultContent;

    public CompleteTechOrderCommand() {
    }

    public CompleteTechOrderCommand(String resultContent) {
        this.resultContent = resultContent;
    }

    public String getResultContent() {
        return resultContent;
    }

    public void setResultContent(String resultContent) {
        this.resultContent = resultContent;
    }
}
