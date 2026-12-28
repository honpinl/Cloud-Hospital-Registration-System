package com.neusoft.his.dto;

import com.neusoft.his.common.enums.PaymentMethod;

public record PaySettlementCommand(PaymentMethod paymentMethod, String changeReason, Boolean patientConfirmedChange) {
}
