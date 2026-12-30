package com.neusoft.his.vo;

import java.math.BigDecimal;

/**
 * cancelRemainingSeconds 为服务端计算的退号窗口剩余秒数（仅 canCancel=true 时大于0）；
 * cancelRuleCode：BEFORE_VISIT_DAY（预约日前可退）、SAME_DAY_FIVE_MINUTES（就诊当日预约后5分钟内）、NOT_CANCELLABLE。
 * 前端仅展示倒计时，是否可退仍由服务端canCancel/实际退号校验最终决定。
 * realHospitalId/realHospitalNameZh 为挂号科室所关联的龙泉驿区真实医院参考（教学模拟号源，不代表医院真实出诊）。
 */
public record RegistrationVO(Long id, String registrationNo, Long patientId, String patientName, String patientDocumentNoMasked, String patientPhoneMasked, Long scheduleId, Long departmentId, String departmentNameZh, String departmentNameEn, Long doctorId, String doctorNameZh, String doctorNameEn, String workDate, String period, String channel, String queueNo, boolean queueVoided, String status, BigDecimal registrationFee, String language, String paidAt, String cancelledAt, String createdAt, boolean canCancel, String cancellableUntil, Long settlementId, String settlementStatus, String selectedPaymentMethod, String paymentMethod, String receiptNo, long cancelRemainingSeconds, String cancelRuleCode,
                       // P1-B附加：取号/签到为独立事实；noShow为已结算事实；hasReplacementOffer用于不记爽约的展示说明。
                       String pickupAt, String pickupChannel, String checkinAt, String checkinChannel, boolean noShow, boolean hasReplacementOffer,
                       // 关联的真实医院参考（教学模拟挂号归属）
                       Long realHospitalId, Long realDepartmentId, String realHospitalNameZh, String realHospitalNameEn,
                       // 关联真实医院公开科室的具体位置（历史未关联医院的挂号为 null）
                       RegistrationLocationVO location) {
}
