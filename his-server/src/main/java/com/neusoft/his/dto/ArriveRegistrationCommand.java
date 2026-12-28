package com.neusoft.his.dto;

import com.neusoft.his.common.enums.PaymentMethod;

public record ArriveRegistrationCommand(PaymentMethod paymentMethod, String changeReason) {
}
