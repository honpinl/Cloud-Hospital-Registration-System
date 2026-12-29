package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.SettlementStatus;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.RefundException;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.Settlement;
import com.neusoft.his.dto.CreateRefundExceptionCommand;
import com.neusoft.his.dto.ResolveRefundExceptionCommand;
import com.neusoft.his.mapper.P1AssistMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.SettlementMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.RefundExceptionVO;
import com.neusoft.his.vo.RefundProgressVO;
import com.neusoft.his.vo.RefundTimelineStepVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * P1-A 退费进度演示。资金仍是模拟：原收费单REFUNDED即视为受理，展示预计24小时内模拟到账；
 * 到账只由“模拟到账”动作或演示时间到达触发，不代表真实银行/第三方渠道。异常复核是站内演示队列。
 */
@Service
public class RefundProgressAppService {
    private final P1AssistMapper assistMapper;
    private final SettlementMapper settlementMapper;
    private final RegistrationMapper registrationMapper;
    private final PatientMapper patientMapper;
    private final SimulatedNotificationService notificationService;
    private final NoGenerator noGenerator;

    public RefundProgressAppService(P1AssistMapper assistMapper, SettlementMapper settlementMapper,
                                    RegistrationMapper registrationMapper, PatientMapper patientMapper,
                                    SimulatedNotificationService notificationService, NoGenerator noGenerator) {
        this.assistMapper = assistMapper;
        this.settlementMapper = settlementMapper;
        this.registrationMapper = registrationMapper;
        this.patientMapper = patientMapper;
        this.notificationService = notificationService;
        this.noGenerator = noGenerator;
    }

    public RefundProgressVO getPublicProgress(Long settlementId) {
        AuthPrincipal principal = AuthContext.requirePublic();
        Settlement settlement = requireOwnedSettlement(settlementId, principal.getId());
        return buildProgress(settlement, LocalDateTime.now());
    }

    public RefundProgressVO getStaffProgress(Long settlementId) {
        AuthContext.requireStaff();
        Settlement settlement = settlementMapper.selectById(settlementId);
        if (settlement == null) throw BusinessException.badRequest("settlement.notFound");
        return buildProgress(settlement, LocalDateTime.now());
    }

    @Transactional
    public RefundProgressVO reportPublicException(Long settlementId, CreateRefundExceptionCommand command) {
        AuthPrincipal principal = AuthContext.requirePublic();
        // 验收修正：先对收费单加行锁，串行化同一收费单的公开异常报告，避免“查无OPEN→双方插入两条OPEN”。
        Settlement settlement = settlementMapper.selectByIdForUpdate(settlementId);
        if (settlement == null) throw BusinessException.badRequest("settlement.notFound");
        Long patientId = patientIdOf(settlement);
        Patient patient = patientId == null ? null : patientMapper.selectById(patientId);
        if (patient == null || patient.getPatientAccountId() == null || !patient.getPatientAccountId().equals(principal.getId())) {
            throw BusinessException.forbidden("settlement.notOwned");
        }
        LocalDateTime now = LocalDateTime.now();
        requireRefunded(settlement);
        if (settlement.getSimulatedArrivalAt() != null || !now.isBefore(settlement.getRefundedAt().plusHours(24))) {
            throw BusinessException.badRequest("refund.exception.alreadyArrived");
        }
        if (assistMapper.selectOpenRefundException(settlementId) != null) {
            throw BusinessException.conflict("refund.exception.alreadyOpen");
        }
        String reason = command == null ? null : trimToNull(command.reason());
        if (reason == null) throw BusinessException.badRequest("refund.exception.reasonRequired");
        if (reason.length() > 200) throw BusinessException.badRequest("refund.exception.reasonTooLong");
        RefundException exception = new RefundException();
        exception.setExceptionNo(noGenerator.nextRefundExceptionNo());
        exception.setSettlementId(settlementId);
        exception.setReportedByAccount(principal.getId());
        exception.setReason(reason);
        exception.setStatus("OPEN");
        exception.setCreatedAt(now);
        exception.setUpdatedAt(now);
        try {
            assistMapper.insertRefundException(exception);
        } catch (DuplicateKeyException duplicate) {
            // uk_refund_exception_open 数据库唯一约束兜底：并发下另一请求已先写入OPEN，按已存在处理。
            throw BusinessException.conflict("refund.exception.alreadyOpen");
        }
        return buildProgress(settlementMapper.selectById(settlementId), now);
    }

    public List<RefundExceptionVO> listStaffExceptions(String status) {
        AuthContext.requireStaff();
        return assistMapper.listRefundExceptions(trimToNull(status)).stream().map(this::toExceptionVO).toList();
    }

    @Transactional
    public RefundExceptionVO resolveStaffException(Long id, ResolveRefundExceptionCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (command == null) throw BusinessException.badRequest("generic.badRequest");
        String result = command.reviewResult() == null ? "" : command.reviewResult().trim().toUpperCase();
        if (!"CONFIRMED_ARRIVED".equals(result) && !"KEEP_PROCESSING".equals(result)) {
            throw BusinessException.badRequest("refund.review.resultInvalid");
        }
        String note = trimToNull(command.reviewNote());
        if (note == null) throw BusinessException.badRequest("refund.review.noteRequired");
        if (note.length() > 200) throw BusinessException.badRequest("refund.review.noteTooLong");
        RefundException exception = assistMapper.selectRefundExceptionById(id);
        if (exception == null) throw BusinessException.badRequest("refund.review.notFound");
        if (!"OPEN".equals(exception.getStatus())) throw BusinessException.conflict("refund.review.alreadyHandled");
        LocalDateTime now = LocalDateTime.now();
        int updated = assistMapper.resolveRefundException(id, result, note, operator.getId(), now);
        if (updated != 1) throw BusinessException.conflict("refund.review.alreadyHandled");
        if ("CONFIRMED_ARRIVED".equals(result)) {
            int arrived = assistMapper.markSimulatedArrival(exception.getSettlementId(), now);
            if (arrived == 1) {
                Settlement settlement = settlementMapper.selectById(exception.getSettlementId());
                Long patientId = patientIdOf(settlement);
                if (patientId != null) notificationService.refundArrived(settlement, patientId, now);
            }
        }
        return toExceptionVO(assistMapper.selectRefundExceptionById(id));
    }

    @Transactional
    public RefundProgressVO simulateArrival(Long settlementId) {
        AuthContext.requireStaff();
        // 与公开异常报告共用同一收费单行锁，避免“报告异常”与“模拟到账”并发交叉。
        Settlement settlement = settlementMapper.selectByIdForUpdate(settlementId);
        if (settlement == null) throw BusinessException.badRequest("settlement.notFound");
        requireRefunded(settlement);
        if (assistMapper.selectOpenRefundException(settlementId) != null) {
            throw BusinessException.conflict("refund.arrival.openException");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = assistMapper.markSimulatedArrival(settlementId, now);
        if (updated != 1) throw BusinessException.conflict("refund.arrival.alreadyArrived");
        Long patientId = patientIdOf(settlement);
        if (patientId != null) notificationService.refundArrived(settlement, patientId, now);
        return buildProgress(settlementMapper.selectById(settlementId), now);
    }

    private Settlement requireOwnedSettlement(Long settlementId, Long publicAccountId) {
        Settlement settlement = settlementMapper.selectById(settlementId);
        if (settlement == null) throw BusinessException.badRequest("settlement.notFound");
        Long patientId = patientIdOf(settlement);
        Patient patient = patientId == null ? null : patientMapper.selectById(patientId);
        if (patient == null || patient.getPatientAccountId() == null || !patient.getPatientAccountId().equals(publicAccountId)) {
            throw BusinessException.forbidden("settlement.notOwned");
        }
        return settlement;
    }

    private static void requireRefunded(Settlement settlement) {
        if (settlement.getStatus() != SettlementStatus.REFUNDED || settlement.getRefundedAt() == null) {
            throw BusinessException.badRequest("refund.progress.notRefunded");
        }
    }

    private RefundProgressVO buildProgress(Settlement settlement, LocalDateTime now) {
        requireRefunded(settlement);
        LocalDateTime expected = settlement.getRefundedAt().plusHours(24);
        LocalDateTime arrived = settlement.getSimulatedArrivalAt();
        RefundException open = assistMapper.selectOpenRefundException(settlement.getId());
        boolean reachedExpected = !now.isBefore(expected);
        boolean effectiveArrived = arrived != null || reachedExpected;
        String stage = open != null ? "EXCEPTION_REVIEW" : effectiveArrived ? "ARRIVED_SIMULATED" : "PROCESSING_SIMULATED";
        long remaining = effectiveArrived || open != null ? 0L : Math.max(0L, Duration.between(now, expected).getSeconds());
        String occurredArrival = arrived != null ? DateFormats.format(arrived) : null;
        List<RefundTimelineStepVO> timeline = List.of(
                new RefundTimelineStepVO("SUBMITTED", DateFormats.format(settlement.getRefundedAt()), null, true, false),
                new RefundTimelineStepVO("SIMULATED_PROCESSING", null, null, effectiveArrived, false),
                new RefundTimelineStepVO("SIMULATED_ARRIVED", occurredArrival,
                        effectiveArrived ? null : DateFormats.format(expected), effectiveArrived, !effectiveArrived));
        return new RefundProgressVO(settlement.getId(), settlement.getSettlementNo(), money(settlement.getRefundedAmount()),
                settlement.getPaymentMethod() == null ? null : settlement.getPaymentMethod().name(), settlement.getStatus().name(),
                DateFormats.format(settlement.getRefundedAt()), DateFormats.format(expected), occurredArrival, stage,
                remaining, true, now.isBefore(expected), false, open == null ? null : toExceptionVO(open), timeline);
    }

    private RefundExceptionVO toExceptionVO(RefundException e) {
        Settlement s = settlementMapper.selectById(e.getSettlementId());
        return new RefundExceptionVO(e.getId(), e.getExceptionNo(), e.getSettlementId(),
                s == null ? null : s.getSettlementNo(), s == null ? null : s.getPatientName(),
                s == null ? null : s.getRefundedAmount(), s == null ? null : DateFormats.format(s.getRefundedAt()),
                s == null || s.getPaymentMethod() == null ? null : s.getPaymentMethod().name(), e.getReason(),
                e.getStatus(), e.getReviewResult(), e.getReviewNote(), DateFormats.format(e.getReviewedAt()),
                DateFormats.format(e.getCreatedAt()));
    }

    private Long patientIdOf(Settlement settlement) {
        if (settlement == null || settlement.getRegistrationId() == null) return null;
        Registration registration = registrationMapper.selectById(settlement.getRegistrationId());
        return registration == null ? null : registration.getPatientId();
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.toPlainString();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
