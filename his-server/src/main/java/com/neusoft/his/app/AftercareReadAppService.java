package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.ReportStatus;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.TechOrderStatus;
import com.neusoft.his.domain.MedicalRecord;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.Prescription;
import com.neusoft.his.domain.PrescriptionItem;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.PatientVisitSummary;
import com.neusoft.his.domain.TechOrderItem;
import com.neusoft.his.domain.TechOrder;
import com.neusoft.his.domain.TechReport;
import com.neusoft.his.mapper.MedicalRecordMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.PrescriptionItemMapper;
import com.neusoft.his.mapper.PrescriptionMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.TechOrderItemMapper;
import com.neusoft.his.mapper.TechOrderMapper;
import com.neusoft.his.mapper.PatientVisitSummaryMapper;
import com.neusoft.his.mapper.TechReportMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.AftercareExaminationVO;
import com.neusoft.his.vo.AftercareMedicationVO;
import com.neusoft.his.vo.AftercareMedicationGuidanceVO;
import com.neusoft.his.vo.AftercarePublishedSummaryVO;
import com.neusoft.his.vo.AftercareReleasedReportVO;
import com.neusoft.his.vo.AftercareVisitDetailVO;
import com.neusoft.his.vo.AftercareVisitSummaryVO;
import com.neusoft.his.vo.ReportRowVO;
import com.neusoft.his.vo.TechOrderVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * P1-D0 患者诊后只读派生视图（零新增表、零写状态）。
 * 安全边界：归属由登录公众账号与服务端实际就诊人关系判定；只返回已完成诊次的白名单字段，
 * 检查/检验原始结果、初步诊断、病史等内部文本不对外返回。
 */
@Service
public class AftercareReadAppService {

    private final RegistrationMapper registrationMapper;
    private final PatientMapper patientMapper;
    private final MedicalRecordMapper medicalRecordMapper;
    private final PrescriptionMapper prescriptionMapper;
    private final PrescriptionItemMapper prescriptionItemMapper;
    private final TechOrderMapper techOrderMapper;
    private final TechOrderItemMapper techOrderItemMapper;
    private final PrescriptionReviewAppService prescriptionReviewAppService;
    private final PatientVisitSummaryMapper visitSummaryMapper;
    private final TechReportMapper techReportMapper;
    private final ObjectMapper objectMapper;

    public AftercareReadAppService(RegistrationMapper registrationMapper, PatientMapper patientMapper,
                                   MedicalRecordMapper medicalRecordMapper, PrescriptionMapper prescriptionMapper,
                                   PrescriptionItemMapper prescriptionItemMapper, TechOrderMapper techOrderMapper,
                                   TechOrderItemMapper techOrderItemMapper,
                                   PrescriptionReviewAppService prescriptionReviewAppService,
                                   PatientVisitSummaryMapper visitSummaryMapper,
                                   TechReportMapper techReportMapper, ObjectMapper objectMapper) {
        this.registrationMapper = registrationMapper;
        this.patientMapper = patientMapper;
        this.medicalRecordMapper = medicalRecordMapper;
        this.prescriptionMapper = prescriptionMapper;
        this.prescriptionItemMapper = prescriptionItemMapper;
        this.techOrderMapper = techOrderMapper;
        this.techOrderItemMapper = techOrderItemMapper;
        this.prescriptionReviewAppService = prescriptionReviewAppService;
        this.visitSummaryMapper = visitSummaryMapper;
        this.techReportMapper = techReportMapper;
        this.objectMapper = objectMapper;
    }

    /** 仅当前登录公众账号名下的实际就诊人，且仅COMPLETED诊次；排序沿用注册列表的创建时间倒序。 */
    @Transactional(readOnly = true)
    public List<AftercareVisitSummaryVO> listMyVisits() {
        AuthPrincipal principal = AuthContext.requirePublic();
        return registrationMapper.list(null, principal.getId(), RegistrationStatus.COMPLETED.name(), null, null)
                .stream()
                .filter(registration -> registration.getStatus() == RegistrationStatus.COMPLETED)
                .map(this::toSummary)
                .toList();
    }

    /**
     * 缺少、非本人、未完成均用同一不可见响应，避免通过ID枚举别人的挂号状态。
     */
    @Transactional(readOnly = true)
    public AftercareVisitDetailVO getMyVisit(Long registrationId) {
        AuthPrincipal principal = AuthContext.requirePublic();
        Registration registration = registrationId == null ? null : registrationMapper.selectById(registrationId);
        if (registration == null || registration.getStatus() != RegistrationStatus.COMPLETED) {
            throw BusinessException.forbidden("aftercare.visit.notFound");
        }
        Patient patient = patientMapper.selectById(registration.getPatientId());
        if (patient == null || patient.getPatientAccountId() == null
                || !patient.getPatientAccountId().equals(principal.getId())) {
            throw BusinessException.forbidden("aftercare.visit.notFound");
        }

        MedicalRecord record = medicalRecordMapper.selectByRegistrationId(registration.getId());
        List<AftercareMedicationVO> medications = new ArrayList<>();
        List<AftercareMedicationGuidanceVO> medicationGuidances = new ArrayList<>();
        for (Prescription prescription : prescriptionMapper.listByRegistrationId(registration.getId())) {
            // 只有已发药处方可展示；未缴费/待发药/作废/已退/已退药均不在患者用药清单里。
            if (prescription.getStatus() != PrescriptionStatus.DISPENSED) {
                continue;
            }
            AftercareMedicationGuidanceVO guidance = prescriptionReviewAppService.readGuidance(prescription);
            if (guidance != null) medicationGuidances.add(guidance);
            for (PrescriptionItem item : prescriptionItemMapper.listByPrescriptionId(prescription.getId())) {
                medications.add(new AftercareMedicationVO(item.getDrugNameSnapshot(), item.getSpecSnapshot(),
                        item.getQuantity(), item.getUsageMethod(), item.getDosage(), item.getFrequency(), item.getDays()));
            }
        }

        List<AftercareExaminationVO> examinations = new ArrayList<>();
        for (TechOrderVO order : techOrderMapper.listByRegistrationId(registration.getId())) {
            if (!TechOrderStatus.COMPLETED.name().equals(order.getStatus())) {
                continue;
            }
            List<String> names = techOrderItemMapper.listByOrderId(order.getId()).stream()
                    .map(TechOrderItem::getItemNameSnapshot)
                    .toList();
            examinations.add(new AftercareExaminationVO(order.getOrderNo(), order.getTechType(), names,
                    order.getCompletedAt()));
        }

        // A1：只返回已发布报告；草稿/待审/退回/被替代、内部审核意见及旧结果原文均不返回。
        List<AftercareReleasedReportVO> releasedReports = new ArrayList<>();
        for (TechOrder order : completedOrdersFor(registration.getId())) {
            for (TechReport report : techReportMapper.listByOrderId(order.getId())) {
                if (report.getStatus() != ReportStatus.PUBLISHED) continue;
                List<ReportRowVO> rows;
                try {
                    List<com.neusoft.his.dto.ReportRowCommand> raw = objectMapper.readValue(report.getStructuredJson(),
                            new TypeReference<List<com.neusoft.his.dto.ReportRowCommand>>() {});
                    rows = raw.stream().map(x -> new ReportRowVO(x.itemName(), x.resultText(), x.unit(),
                            x.referenceRange(), x.abnormalFlag())).toList();
                } catch (Exception e) {
                    throw new IllegalStateException("Cannot read structured report rows", e);
                }
                releasedReports.add(new AftercareReleasedReportVO(report.getId(), order.getOrderNo(),
                        order.getTechType().name(), report.getReportTitle(), report.getVersionNo(),
                        report.getFindings(), report.getConclusion(), rows,
                        rows.stream().anyMatch(x -> "CRITICAL".equals(x.abnormalFlag())),
                        DateFormats.format(report.getPublishedAt())));
            }
        }

        PatientVisitSummary summary = visitSummaryMapper.selectPublishedByRegistrationId(registration.getId());
        AftercarePublishedSummaryVO publishedSummary = summary == null ? null : new AftercarePublishedSummaryVO(
                summary.getId(), summary.getVersionNo(), summary.getTitle(), summary.getSummaryText(), summary.getAdviceText(),
                summary.getFollowupNote(), DateFormats.format(summary.getPublishedAt()));
        return new AftercareVisitDetailVO(registration.getId(), registration.getRegistrationNo(),
                DateFormats.format(registration.getScheduleWorkDate()), registration.getSchedulePeriod(),
                registration.getDepartmentNameZh(), registration.getDepartmentNameEn(),
                registration.getDoctorNameZh(), registration.getDoctorNameEn(),
                record == null ? null : record.getFinalDiagnosis(),
                record == null ? null : record.getDoctorAdvice(),
                List.copyOf(medications), List.copyOf(examinations), List.copyOf(releasedReports),
                List.copyOf(medicationGuidances), publishedSummary);
    }

    private List<TechOrder> completedOrdersFor(Long registrationId) {
        return techOrderMapper.listByRegistrationId(registrationId).stream()
                .map(v -> techOrderMapper.selectById(v.getId()))
                .filter(o -> o != null && o.getStatus() == TechOrderStatus.COMPLETED)
                .toList();
    }

    private AftercareVisitSummaryVO toSummary(Registration registration) {
        return new AftercareVisitSummaryVO(registration.getId(), registration.getRegistrationNo(),
                DateFormats.format(registration.getScheduleWorkDate()), registration.getSchedulePeriod(),
                registration.getDepartmentNameZh(), registration.getDepartmentNameEn(),
                registration.getDoctorNameZh(), registration.getDoctorNameEn());
    }
}
