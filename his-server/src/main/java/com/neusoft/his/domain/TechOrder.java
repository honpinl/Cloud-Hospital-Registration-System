package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.TechOrderStatus;
import com.neusoft.his.common.enums.TechOrderType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 医技申请聚合根（收费侧与医技域共用）。
 *
 * 状态机：
 *   WAIT_PAY -> WAIT_EXECUTE     markPaid() / 收费成功
 *   WAIT_PAY -> VOIDED           voidUnpaid() / 开立医生作废未缴费申请
 *   WAIT_EXECUTE -> COMPLETED    complete() / 提交正式结果并完成（要求已记录开始执行）
 *   WAIT_EXECUTE -> REFUNDED     markRefunded() / 退费（仅 startedAt == null 允许）
 *
 * “实际开始执行但结果未出”不新增状态，通过 startedAt / startedBy 事实表达（BR-07）。
 * 草稿不设置 startedAt，也不向门诊医生展示；是否可退只看 startedAt，不看草稿/正式结果。
 */
public class TechOrder {

    public static final int MAX_RESULT_LENGTH = 2000;

    private Long id;
    private String orderNo;
    private Long registrationId;
    private Long prescribingDoctorId;
    private Long executingDepartmentId;
    private TechOrderType techType;
    private TechOrderStatus status;
    private BigDecimal totalAmount;
    private PaymentMethod selectedPaymentMethod;
    private Long selectedBy;
    private LocalDateTime selectedAt;
    private String resultContentDraft;
    private LocalDateTime draftSavedAt;
    private Long draftSavedBy;
    private String resultContent;
    private Long resultDoctorId;
    private LocalDateTime startedAt;
    private Long startedBy;
    private LocalDateTime completedAt;
    private LocalDateTime voidedAt;
    private Long voidedBy;
    private LocalDateTime refundedAt;
    private Long refundedBy;
    private String refundReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 收费联动入口：WAIT_PAY -> WAIT_EXECUTE。 */
    public void markPaid() {
        markPaid(LocalDateTime.now());
    }

    public void markPaid(LocalDateTime now) {
        if (status != TechOrderStatus.WAIT_PAY) {
            throw BusinessException.conflict("techOrder.pay.invalidStatus", status);
        }
        this.status = TechOrderStatus.WAIT_EXECUTE;
        this.updatedAt = now;
    }

    /**
     * 医生作废未缴费申请：仅开立医生本人、且 WAIT_PAY -> VOIDED（FR-30）。
     * 已缴费只能由收费员退费；作废不生成退费，同事务由应用服务取消对应待收费单。
     */
    public void voidUnpaid(Long operatorDoctorId, LocalDateTime now) {
        if (operatorDoctorId == null || !operatorDoctorId.equals(prescribingDoctorId)) {
            throw BusinessException.forbidden("techOrder.void.notPrescribingDoctor");
        }
        if (status != TechOrderStatus.WAIT_PAY) {
            throw BusinessException.badRequest("techOrder.void.invalidStatus", status);
        }
        this.status = TechOrderStatus.VOIDED;
        this.voidedAt = now;
        this.voidedBy = operatorDoctorId;
        this.updatedAt = now;
    }

    /** 记录实际开始执行事实，状态保持 WAIT_EXECUTE；一旦记录，即使结果未出也不得退费。 */
    public void startExecution(Long operatorId, LocalDateTime now) {
        requireWaitExecute();
        if (startedAt != null) {
            throw BusinessException.conflict("tech.order.already_started");
        }
        this.startedAt = now;
        this.startedBy = operatorId;
        this.updatedAt = now;
    }

    /** 保存结果草稿：状态保持 WAIT_EXECUTE，不设置 startedAt，不写正式结果。 */
    public void saveResultDraft(String draft, Long operatorId, LocalDateTime now) {
        if (status == TechOrderStatus.COMPLETED) {
            throw BusinessException.conflict("tech.order.completed_readonly");
        }
        requireWaitExecute();
        checkResultText(draft);
        this.resultContentDraft = draft;
        this.draftSavedAt = now;
        this.draftSavedBy = operatorId;
        this.updatedAt = now;
    }

    /** 提交正式结果并完成：WAIT_EXECUTE -> COMPLETED，要求已记录开始执行，完成后只读。 */
    public void complete(String resultContent, Long resultDoctorId, LocalDateTime now) {
        if (status == TechOrderStatus.COMPLETED) {
            throw BusinessException.conflict("tech.order.completed_readonly");
        }
        requireWaitExecute();
        if (startedAt == null) {
            throw BusinessException.conflict("tech.order.not_started");
        }
        checkResultText(resultContent);
        this.status = TechOrderStatus.COMPLETED;
        this.resultContent = resultContent;
        this.resultDoctorId = resultDoctorId;
        this.completedAt = now;
        clearDraft();
        this.updatedAt = now;
    }

    /** BR-07：只有尚未开始执行（startedAt 为空）的待执行申请可退费；已开始执行/已完成不可退。 */
    public void validateRefundable() {
        if (status == TechOrderStatus.WAIT_PAY) {
            throw BusinessException.badRequest("techOrder.refund.unpaid");
        }
        if (status == TechOrderStatus.REFUNDED) {
            throw BusinessException.badRequest("techOrder.refund.alreadyRefunded");
        }
        if (status == TechOrderStatus.VOIDED) {
            throw BusinessException.badRequest("techOrder.refund.voided");
        }
        if (status == TechOrderStatus.COMPLETED) {
            throw BusinessException.badRequest("techOrder.refund.completed");
        }
        if (startedAt != null) {
            throw BusinessException.badRequest("techOrder.refund.started");
        }
        if (status != TechOrderStatus.WAIT_EXECUTE) {
            throw BusinessException.badRequest("techOrder.refund.invalidStatus", status);
        }
    }

    public void markRefunded(LocalDateTime now) {
        markRefunded(null, null, now);
    }

    /** 收费联动退费关闭：WAIT_EXECUTE 且 startedAt == null -> REFUNDED，并清空草稿。 */
    public void markRefunded(Long operatorId, String reason, LocalDateTime now) {
        validateRefundable();
        this.status = TechOrderStatus.REFUNDED;
        this.refundedAt = now;
        this.refundedBy = operatorId;
        this.refundReason = reason;
        clearDraft();
        this.updatedAt = now;
    }

    private void requireWaitExecute() {
        if (status != TechOrderStatus.WAIT_EXECUTE) {
            throw stateConflict();
        }
    }

    private BusinessException stateConflict() {
        if (status == TechOrderStatus.COMPLETED) {
            return BusinessException.conflict("tech.order.completed_readonly");
        }
        if (status == TechOrderStatus.REFUNDED) {
            return BusinessException.conflict("tech.order.refunded_readonly");
        }
        return BusinessException.conflict("tech.order.invalid_state", status);
    }

    private void checkResultText(String text) {
        if (text == null || text.isBlank()) {
            throw BusinessException.badRequest("tech.result.empty");
        }
        if (text.length() > MAX_RESULT_LENGTH) {
            throw BusinessException.badRequest("tech.result.too_long");
        }
    }

    private void clearDraft() {
        this.resultContentDraft = null;
        this.draftSavedAt = null;
        this.draftSavedBy = null;
    }

    public boolean isStarted() {
        return startedAt != null;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long registrationId) { this.registrationId = registrationId; }
    public Long getPrescribingDoctorId() { return prescribingDoctorId; }
    public void setPrescribingDoctorId(Long prescribingDoctorId) { this.prescribingDoctorId = prescribingDoctorId; }
    public Long getExecutingDepartmentId() { return executingDepartmentId; }
    public void setExecutingDepartmentId(Long executingDepartmentId) { this.executingDepartmentId = executingDepartmentId; }
    public TechOrderType getTechType() { return techType; }
    public void setTechType(TechOrderType techType) { this.techType = techType; }
    public TechOrderStatus getStatus() { return status; }
    public void setStatus(TechOrderStatus status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public PaymentMethod getSelectedPaymentMethod() { return selectedPaymentMethod; }
    public void setSelectedPaymentMethod(PaymentMethod selectedPaymentMethod) { this.selectedPaymentMethod = selectedPaymentMethod; }
    public Long getSelectedBy() { return selectedBy; }
    public void setSelectedBy(Long selectedBy) { this.selectedBy = selectedBy; }
    public LocalDateTime getSelectedAt() { return selectedAt; }
    public void setSelectedAt(LocalDateTime selectedAt) { this.selectedAt = selectedAt; }
    public String getResultContentDraft() { return resultContentDraft; }
    public void setResultContentDraft(String resultContentDraft) { this.resultContentDraft = resultContentDraft; }
    public LocalDateTime getDraftSavedAt() { return draftSavedAt; }
    public void setDraftSavedAt(LocalDateTime draftSavedAt) { this.draftSavedAt = draftSavedAt; }
    public Long getDraftSavedBy() { return draftSavedBy; }
    public void setDraftSavedBy(Long draftSavedBy) { this.draftSavedBy = draftSavedBy; }
    public String getResultContent() { return resultContent; }
    public void setResultContent(String resultContent) { this.resultContent = resultContent; }
    public Long getResultDoctorId() { return resultDoctorId; }
    public void setResultDoctorId(Long resultDoctorId) { this.resultDoctorId = resultDoctorId; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public Long getStartedBy() { return startedBy; }
    public void setStartedBy(Long startedBy) { this.startedBy = startedBy; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getVoidedAt() { return voidedAt; }
    public void setVoidedAt(LocalDateTime voidedAt) { this.voidedAt = voidedAt; }
    public Long getVoidedBy() { return voidedBy; }
    public void setVoidedBy(Long voidedBy) { this.voidedBy = voidedBy; }
    public LocalDateTime getRefundedAt() { return refundedAt; }
    public void setRefundedAt(LocalDateTime refundedAt) { this.refundedAt = refundedAt; }
    public Long getRefundedBy() { return refundedBy; }
    public void setRefundedBy(Long refundedBy) { this.refundedBy = refundedBy; }
    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
