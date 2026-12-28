package com.neusoft.his.dto;

/** 作废本人开立且尚未缴费的处方；reason 可选，仅作审计备注。 */
public record VoidPrescriptionCommand(Long prescriptionId, String reason) {
}
