package com.neusoft.his.dto;

import com.neusoft.his.common.enums.PaymentMethod;

import java.util.List;

/** 医生一次开立一张或多张处方；每张处方独立选支付方式、编号、金额与待收费单。 */
public record CreatePrescriptionsCommand(Long registrationId, List<PrescriptionDraft> prescriptions) {

    /** 单张处方草稿；selectedPaymentMethod 为医生询问患者后记录，不表示已收款。 */
    public record PrescriptionDraft(PaymentMethod selectedPaymentMethod, List<PrescriptionItemDraft> items) {
    }

    /** 药品与用法用量录入；不接收客户端价格、名称快照或金额。 */
    public record PrescriptionItemDraft(Long drugId, Integer quantity, String usageMethod,
                                        String dosage, String frequency, Integer days) {
    }
}
