package com.neusoft.his.app;

import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.Schedule;
import com.neusoft.his.domain.Settlement;
import com.neusoft.his.domain.SmsNotification;
import com.neusoft.his.mapper.P1AssistMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.MaskUtils;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.SmsNotificationVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * P1-A 模拟短信网关。只在业务成功后写发送记录；不调用任何外部网络、不保存完整手机号、不保证真实送达。
 */
@Service
public class SimulatedNotificationService {
    private static final String PROVIDER = "DEMO_SMS_GATEWAY";
    private final P1AssistMapper assistMapper;
    private final PatientMapper patientMapper;
    private final NoGenerator noGenerator;

    public SimulatedNotificationService(P1AssistMapper assistMapper, PatientMapper patientMapper, NoGenerator noGenerator) {
        this.assistMapper = assistMapper;
        this.patientMapper = patientMapper;
        this.noGenerator = noGenerator;
    }

    public void registrationCreated(Registration registration, Schedule schedule, Patient patient, LocalDateTime now) {
        String name = displayName(patient, registration);
        String dept = registration.getDepartmentNameZh() == null && schedule != null ? schedule.getDepartmentNameZh() : registration.getDepartmentNameZh();
        String doctor = registration.getDoctorNameZh() == null && schedule != null ? schedule.getDoctorNameZh() : registration.getDoctorNameZh();
        String workDate = registration.getScheduleWorkDate() != null ? DateFormats.format(registration.getScheduleWorkDate())
                : schedule == null ? "-" : DateFormats.format(schedule.getWorkDate());
        String period = registration.getSchedulePeriod() == null && schedule != null ? schedule.getPeriod() : registration.getSchedulePeriod();
        String hospitalZh = registration.getRealHospitalNameZh();
        String hospitalEn = registration.getRealHospitalNameEn() == null ? hospitalZh : registration.getRealHospitalNameEn();
        String hospitalZhScope = hospitalZh == null ? "" : "【" + hospitalZh + "·教学模拟号源】";
        String hospitalEnScope = hospitalZh == null ? "" : "[" + hospitalEn + " · simulated teaching slots] ";
        String zh = "【东软云医院·模拟短信】" + name + "，" + hospitalZhScope + "您的预约/挂号已成功：" + dept + " " + doctor + "，"
                + workDate + " " + periodName(period, false) + "，排队号 " + registration.getQueueNo()
                + "，状态 " + registration.getStatus().name() + "。医生、排班与号源均为教学模拟，不代表医院真实出诊信息；本短信不连接真实短信网关。";
        String en = "[Dongruan Cloud Hospital · SIMULATED SMS] " + hospitalEnScope + name + ", your appointment/registration succeeded: "
                + dept + " " + doctor + ", " + workDate + " " + periodName(period, true) + ", queue " + registration.getQueueNo()
                + ", status " + registration.getStatus().name() + ". Doctors, schedules and slots are simulated teaching data, not the hospital's real outpatient schedule; this is not a real SMS.";
        deliver(patient, registration, null, "REGISTRATION_SUCCESS", zh, en, now);

        // 仅线上预约（RESERVED）可退号；退号时限提醒单独成模板，展示预约成功后的5分钟窗口及预约日前规则。
        if (registration.getCreatedAt() != null && registration.getScheduleWorkDate() != null
                && "RESERVED".equals(registration.getStatus().name())) {
            LocalDateTime deadline = cancelDeadline(registration);
            String zhWindow = "【东软云医院·模拟短信】退号时限提醒：" + name + "，预约 " + workDate + " " + periodName(period, false)
                    + "。预约日前可退号；如就诊当日预约，仅在预约成功后5分钟内可退。"
                    + (deadline == null ? "" : "当前规则最晚可退时间：" + DateFormats.format(deadline) + "。")
                    + "请进入“我的挂号”查看实时倒计时并以页面规则为准。";
            String enWindow = "[Dongruan Cloud Hospital · SIMULATED SMS] Cancellation window: " + name + ", appointment "
                    + workDate + " " + periodName(period, true) + ". You may cancel before the appointment date; on the same day, "
                    + "only within 5 minutes after booking. " + (deadline == null ? "" : "Current rule deadline: "
                    + DateFormats.format(deadline) + ". ") + "Check My Registrations for the live countdown and controlling rules.";
            deliver(patient, registration, null, "CANCEL_WINDOW", zhWindow, enWindow, now);
        }
    }

    public void registrationCancelled(Registration registration, LocalDateTime now) {
        Patient patient = patientMapper.selectById(registration.getPatientId());
        String name = displayName(patient, registration);
        String hospitalZh = registration.getRealHospitalNameZh();
        String hospitalEn = registration.getRealHospitalNameEn() == null ? hospitalZh : registration.getRealHospitalNameEn();
        String hospitalZhScope = hospitalZh == null ? "" : "（" + hospitalZh + "·教学模拟号源）";
        String hospitalEnScope = hospitalZh == null ? "" : " (" + hospitalEn + " · simulated teaching slots)";
        String zh = "【东软云医院·模拟短信】" + name + "，挂号单 " + registration.getRegistrationNo() + hospitalZhScope
                + " 已退号，号源1个已释放，原排队号作废。如已缴挂号费，将按原模拟支付方式退回。";
        String en = "[Dongruan Cloud Hospital · SIMULATED SMS] Registration " + registration.getRegistrationNo()
                + " was cancelled for " + name + hospitalEnScope + ". One slot was released and the old queue number is void. Any paid registration fee "
                + "will be returned via the original simulated payment method.";
        deliver(patient, registration, null, "REGISTRATION_CANCELLED", zh, en, now);
    }

    /** P1-B：非患者原因替诊告知（站内模拟短信；公众端“替诊安排”可查看并选择）。 */
    public void replacementOffered(Registration registration, String offerNo, String reason, String originalLevel,
                                   String proposedLevel, String proposedDoctor, java.time.LocalDate proposedDate,
                                   String proposedPeriod, String offeredAt) {
        Patient patient = patientMapper.selectById(registration.getPatientId());
        String name = displayName(patient, registration);
        String originalDoctor = registration.getDoctorNameZh() == null ? "原预约医生" : registration.getDoctorNameZh();
        String date = proposedDate == null ? "-" : DateFormats.format(proposedDate);
        String period = "AM".equals(proposedPeriod) ? "上午" : "PM".equals(proposedPeriod) ? "下午" : proposedPeriod;
        String zh = "【东软云医院·模拟短信】" + name + "，因非患者原因（" + reason + "），原预约医生" + originalDoctor
                + "（" + originalLevel + "）无法按原安排接诊。现有更高等级" + proposedDoctor + "（" + proposedLevel + "），"
                + date + " " + period + "的替诊安排，仍按原挂号价格收费，不记爽约、不扣信誉。请登录公众端“替诊安排”在"
                + "收到告知后选择接受或拒绝；拒绝后将转工作人员人工跟进。教学模拟，不接真实短信/挂号系统。"
                + "（告知单" + offerNo + "）";
        String en = "[Dongruan Cloud Hospital · SIMULATED SMS] " + name + ", for a non-patient reason (" + reason
                + "), originally booked " + originalDoctor + " (" + originalLevel + ") cannot attend. A higher-level doctor "
                + proposedDoctor + " (" + proposedLevel + ") is offered on " + date + " " + proposedPeriod
                + " at the original fee. No no-show penalty applies. Open Replacement Offers in the portal to accept or decline; "
                + "declining opens manual staff follow-up. Teaching simulation only (offer " + offerNo + ").";
        deliver(patient, registration, null, "REPLACEMENT_OFFER", zh, en, LocalDateTime.now());
    }

    public void refundAccepted(Settlement settlement, Long patientId, LocalDateTime now) {
        Patient patient = patientMapper.selectById(patientId);
        if (patient == null) return;
        String name = patient.getName() == null ? "" : patient.getName();
        BigDecimal amount = settlement.getRefundedAmount() == null ? BigDecimal.ZERO : settlement.getRefundedAmount();
        String expected = DateFormats.format(now.plusHours(24));
        String method = methodLabel(settlement.getPaymentMethod(), false);
        String zh = "【东软云医院·模拟短信】" + name + "，收费单 " + settlement.getSettlementNo() + " 已退费 "
                + amount.toPlainString() + " 元，原支付方式：" + method + "。已进入模拟退款进度，预计最迟 "
                + expected + " 前模拟到账（自受理起24小时内）。这是教学模拟，不会发生真实资金退回。"
                + "可登录公众端“费用与凭据”查看进度或报告异常。";
        String en = "[Dongruan Cloud Hospital · SIMULATED SMS] Settlement " + settlement.getSettlementNo() + " for " + name
                + " was refunded " + amount.toPlainString() + " CNY via " + methodLabel(settlement.getPaymentMethod(), true)
                + ". Simulated refund is in progress, expected to arrive by " + expected + " (within 24 hours). "
                + "No real funds are moved. Sign in to view progress or report an exception.";
        deliver(patient, null, settlement, "REFUND_ACCEPTED", zh, en, now);
    }

    public void refundArrived(Settlement settlement, Long patientId, LocalDateTime now) {
        Patient patient = patientMapper.selectById(patientId);
        if (patient == null) return;
        String name = patient.getName() == null ? "" : patient.getName();
        String zh = "【东软云医院·模拟短信】" + name + "，收费单 " + settlement.getSettlementNo()
                + " 的退费已模拟到账（原支付方式：" + methodLabel(settlement.getPaymentMethod(), false)
                + "）。本次为教学模拟，未发生真实资金变动。";
        String en = "[Dongruan Cloud Hospital · SIMULATED SMS] Refund for settlement " + settlement.getSettlementNo()
                + " for " + name + " is now marked as arrived via " + methodLabel(settlement.getPaymentMethod(), true)
                + " (simulated only). No real funds were moved.";
        deliver(patient, null, settlement, "REFUND_ARRIVED", zh, en, now);
    }

    /** 当前账号的模拟短信记录；无账号绑定的窗口患者记录不会泄漏给其他人。 */
    public List<SmsNotificationVO> listForPublicAccount(Long patientAccountId) {
        return assistMapper.listSmsByAccount(patientAccountId).stream().map(this::toVO).toList();
    }

    private void deliver(Patient patient, Registration registration, Settlement settlement, String templateCode,
                         String zh, String en, LocalDateTime now) {
        if (patient == null) return;
        String phone = patient.getPhone();
        boolean english = "en-US".equalsIgnoreCase(registration != null ? registration.getLanguage() : null);
        SmsNotification n = new SmsNotification();
        n.setNotificationNo(noGenerator.nextNotificationNo());
        n.setPatientAccountId(patient.getPatientAccountId());
        n.setPatientId(patient.getId());
        n.setRegistrationId(registration != null ? registration.getId() : settlement == null ? null : settlement.getRegistrationId());
        n.setRecipientPhoneMask(phone == null || phone.isBlank() ? "未登记 / not provided" : MaskUtils.maskPhone(phone));
        n.setTemplateCode(templateCode);
        n.setLanguage(english ? "en-US" : "zh-CN");
        n.setContent(english ? en : zh);
        n.setStatus(phone == null || phone.isBlank() ? "SKIPPED_NO_PHONE" : "SIMULATED_SENT");
        n.setProvider(PROVIDER);
        n.setSimulatedSentAt(now);
        n.setCreatedAt(now);
        assistMapper.insertSmsNotification(n);
    }

    private SmsNotificationVO toVO(SmsNotification n) {
        return new SmsNotificationVO(n.getId(), n.getNotificationNo(), n.getRegistrationId(), n.getRecipientPhoneMask(),
                n.getTemplateCode(), n.getLanguage(), n.getContent(), n.getStatus(), n.getProvider(),
                DateFormats.format(n.getSimulatedSentAt()));
    }

    private static LocalDateTime cancelDeadline(Registration r) {
        if (r.getScheduleWorkDate() == null || r.getCreatedAt() == null) return null;
        LocalDateTime beforeWorkDate = r.getScheduleWorkDate().atStartOfDay().minusSeconds(1);
        LocalDateTime withinFiveMinutes = r.getCreatedAt().plusMinutes(Registration.CANCEL_WINDOW_MINUTES);
        return beforeWorkDate.isAfter(withinFiveMinutes) ? beforeWorkDate : withinFiveMinutes;
    }

    private static String periodName(String period, boolean english) {
        if ("AM".equals(period)) return english ? "morning" : "上午";
        if ("PM".equals(period)) return english ? "afternoon" : "下午";
        return period == null ? "-" : period;
    }

    private static String methodLabel(com.neusoft.his.common.enums.PaymentMethod method, boolean english) {
        if (method == null) return "-";
        return switch (method) {
            case SIMULATED_CASH -> english ? "simulated cash" : "模拟现金";
            case SIMULATED_ONLINE -> english ? "simulated online payment" : "模拟线上";
            case MEDICAL_INSURANCE_CARD_DEMO -> english ? "medical insurance card (demo)" : "医保卡（演示）";
        };
    }

    private static String displayName(Patient patient, Registration r) {
        if (patient != null && patient.getName() != null) return patient.getName();
        if (r != null && r.getPatientName() != null) return r.getPatientName();
        return "";
    }
}
