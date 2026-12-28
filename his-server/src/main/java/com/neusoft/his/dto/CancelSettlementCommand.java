package com.neusoft.his.dto;

/** 取消未缴费收费单（来源单据已作废/取消后）的入参。 */
public record CancelSettlementCommand(String reason) {
}
