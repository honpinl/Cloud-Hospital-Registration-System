package com.neusoft.his.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 保存医技结果草稿（WF-TECH-02 / FR-31）；字段名沿用命名约定 resultContentDraft。 */
public class SaveTechResultDraftCommand {

    @NotBlank(message = "结果草稿不能为空")
    @Size(max = 2000, message = "结果草稿长度不能超过 2000 字符")
    private String resultContentDraft;

    public SaveTechResultDraftCommand() {
    }

    public SaveTechResultDraftCommand(String resultContentDraft) {
        this.resultContentDraft = resultContentDraft;
    }

    public String getResultContentDraft() {
        return resultContentDraft;
    }

    public void setResultContentDraft(String resultContentDraft) {
        this.resultContentDraft = resultContentDraft;
    }
}
