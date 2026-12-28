package com.neusoft.his.dto;

import jakarta.validation.constraints.Size;

/** 作废未缴费医技申请（WF-TECH-01 / FR-30）。 */
public class VoidTechOrderCommand {

    @Size(max = 200, message = "作废原因不能超过 200 字符")
    private String reason;

    public VoidTechOrderCommand() {
    }

    public VoidTechOrderCommand(String reason) {
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
