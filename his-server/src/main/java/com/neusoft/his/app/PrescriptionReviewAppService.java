package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.domain.Drug;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.Prescription;
import com.neusoft.his.domain.PrescriptionGuidance;
import com.neusoft.his.domain.PrescriptionItem;
import com.neusoft.his.domain.PrescriptionReview;
import com.neusoft.his.dto.ResubmitPrescriptionReviewCommand;
import com.neusoft.his.dto.ReviewPrescriptionCommand;
import com.neusoft.his.mapper.DrugMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.PrescriptionItemMapper;
import com.neusoft.his.mapper.PrescriptionMapper;
import com.neusoft.his.mapper.PrescriptionReviewMapper;
import com.neusoft.his.mapper.StaffAccountMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.MedicationTeachingCatalog;
import com.neusoft.his.vo.AftercareMedicationGuidanceVO;
import com.neusoft.his.vo.PrescriptionReviewVO;
import com.neusoft.his.vo.PrescriptionVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A2药师人工审方（教学规则仅提示）+ 批准时冻结用药指导；新处方未通过不得收费发药。 */
@Service
public class PrescriptionReviewAppService {
    private static final String PENDING = "PENDING";
    private static final String APPROVED = "APPROVED";
    private static final String RETURNED = "RETURNED";
    private static final String CANCELLED = "CANCELLED";

    private final PrescriptionReviewMapper reviewMapper;
    private final PrescriptionMapper prescriptionMapper;
    private final PrescriptionItemMapper itemMapper;
    private final PatientMapper patientMapper;
    private final DrugMapper drugMapper;
    private final StaffAccountMapper staffAccountMapper;
    private final ObjectMapper json;

    public PrescriptionReviewAppService(PrescriptionReviewMapper reviewMapper, PrescriptionMapper prescriptionMapper,
                                        PrescriptionItemMapper itemMapper, PatientMapper patientMapper,
                                        DrugMapper drugMapper, StaffAccountMapper staffAccountMapper, ObjectMapper json) {
        this.reviewMapper = reviewMapper;
        this.prescriptionMapper = prescriptionMapper;
        this.itemMapper = itemMapper;
        this.patientMapper = patientMapper;
        this.drugMapper = drugMapper;
        this.staffAccountMapper = staffAccountMapper;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<PrescriptionReviewVO> list(String status) {
        requirePharmacist();
        String normalized = status == null || status.isBlank() || "ALL".equalsIgnoreCase(status) ? null : status.trim().toUpperCase(Locale.ROOT);
        if (normalized != null && !List.of(PENDING, APPROVED, RETURNED, CANCELLED).contains(normalized)) {
            throw BusinessException.badRequest("review.status.invalid");
        }
        return reviewMapper.listAll(normalized).stream().map(r -> toVO(r, true)).toList();
    }

    @Transactional(readOnly = true)
    public PrescriptionReviewVO get(Long id) {
        requirePharmacist();
        PrescriptionReview review = id == null ? null : reviewMapper.selectById(id);
        if (review == null) throw BusinessException.forbidden("review.notFound");
        return toVO(review, true);
    }

    /** 医生端：查看本人开立处方的全部审方版本，用于处理退回并重提。 */
    @Transactional(readOnly = true)
    public List<PrescriptionReviewVO> listMine() {
        AuthPrincipal doctor = AuthContext.requireStaff();
        if (!doctor.hasRole(RoleCode.OUTPATIENT_DOCTOR)) throw BusinessException.forbidden("review.doctor.required");
        return reviewMapper.listAll(null).stream()
                .filter(r -> { Prescription p = prescriptionMapper.selectById(r.getPrescriptionId()); return p != null && doctor.getId().equals(p.getDoctorId()); })
                .map(r -> toVO(r, true)).toList();
    }

    @Transactional
    public PrescriptionReviewVO decide(Long id, ReviewPrescriptionCommand command) {
        AuthPrincipal pharmacist = requirePharmacist();
        if (command == null || command.decision() == null) throw BusinessException.badRequest("review.decision.invalid");
        String decision = command.decision().trim().toUpperCase(Locale.ROOT);
        if (!"APPROVE".equals(decision) && !"RETURN".equals(decision)) throw BusinessException.badRequest("review.decision.invalid");
        String comment = optional(command.comment(), 500, "review.comment.tooLong");
        if ("RETURN".equals(decision) && comment == null) throw BusinessException.badRequest("review.return.commentRequired");
        PrescriptionReview snapshot = id == null ? null : reviewMapper.selectById(id);
        if (snapshot == null) throw BusinessException.forbidden("review.notFound");
        // 与收费保持 prescription -> review 的加锁顺序。
        Prescription prescription = prescriptionMapper.selectByIdForUpdate(snapshot.getPrescriptionId());
        PrescriptionReview review = reviewMapper.selectByIdForUpdate(id);
        if (prescription == null || review == null) throw BusinessException.forbidden("review.notFound");
        if (!PENDING.equals(review.getStatus())) throw BusinessException.conflict("review.alreadyDecided");
        if (prescription.getStatus() != PrescriptionStatus.WAIT_PAY) throw BusinessException.conflict("review.prescription.notReviewable");
        List<PrescriptionItem> items = itemMapper.listByPrescriptionId(prescription.getId());
        if (items.isEmpty()) throw BusinessException.badRequest("review.items.missing");
        Patient patient = patientMapper.selectById(prescriptionPatientId(prescription));
        List<PrescriptionReviewVO.RuleHitVO> hits = evaluate(items, patient);
        LocalDateTime now = LocalDateTime.now();
        review.setRuleVersion(MedicationTeachingCatalog.RULE_VERSION);
        review.setRuleHitsJson(writeHits(hits));
        review.setReviewerId(pharmacist.getId());
        review.setReviewedAt(now);
        review.setReviewComment(comment);
        review.setStatus("APPROVE".equals(decision) ? APPROVED : RETURNED);
        if (reviewMapper.decide(review) != 1) throw BusinessException.conflict("review.alreadyDecided");
        if (APPROVED.equals(review.getStatus())) publishGuidance(review, prescription, items, now);
        return toVO(review, true);
    }

    /** 医生对已退回处方提交新的审方版本，必须填写回应；原处方内容不改，库存/收费不动。 */
    @Transactional
    public PrescriptionReviewVO resubmit(Long prescriptionId, ResubmitPrescriptionReviewCommand command) {
        AuthPrincipal doctor = AuthContext.requireStaff();
        if (!doctor.hasRole(RoleCode.OUTPATIENT_DOCTOR)) throw BusinessException.forbidden("review.doctor.required");
        Prescription prescription = prescriptionMapper.selectByIdForUpdate(prescriptionId);
        if (prescription == null || !doctor.getId().equals(prescription.getDoctorId())) throw BusinessException.forbidden("review.prescription.notOwned");
        if (prescription.getStatus() != PrescriptionStatus.WAIT_PAY) throw BusinessException.conflict("review.prescription.notReviewable");
        PrescriptionReview latest = reviewMapper.selectLatestByPrescriptionId(prescriptionId);
        if (latest == null || !RETURNED.equals(latest.getStatus())) throw BusinessException.conflict("review.resubmit.returnedOnly");
        String response = command == null ? null : optional(command.response(), 500, "review.comment.tooLong");
        if (response == null || response.length() < 2) throw BusinessException.badRequest("review.resubmit.responseRequired");
        PrescriptionReview next = new PrescriptionReview();
        next.setPrescriptionId(prescriptionId);
        next.setVersionNo(reviewMapper.selectMaxVersion(prescriptionId) + 1);
        next.setStatus(PENDING);
        next.setSubmittedBy(doctor.getId());
        next.setSubmittedAt(LocalDateTime.now());
        // 医生回应独立保存到 doctor_response，不占用药师审方意见 review_comment。
        next.setDoctorResponse(response);
        reviewMapper.insert(next);
        return toVO(next, true);
    }

    /** A2患者端：只在处方 COMPLETED/已发药时返回药师通过时冻结的指导，不返回审方内部意见或规则命中。 */
    @Transactional(readOnly = true)
    public AftercareMedicationGuidanceVO readGuidance(Prescription dispensed) {
        if (dispensed == null || dispensed.getStatus() != PrescriptionStatus.DISPENSED) return null;
        PrescriptionGuidance guidance = reviewMapper.selectGuidanceByPrescriptionId(dispensed.getId());
        if (guidance == null) return null;
        try {
            return json.readValue(guidance.getGuidanceJson(), new TypeReference<AftercareMedicationGuidanceVO>() {});
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read medication guidance", e);
        }
    }

    private void publishGuidance(PrescriptionReview review, Prescription prescription, List<PrescriptionItem> items, LocalDateTime now) {
        if (reviewMapper.selectGuidanceByPrescriptionId(prescription.getId()) != null) {
            throw BusinessException.conflict("review.guidance.exists");
        }
        List<AftercareMedicationGuidanceVO.ItemVO> rows = new ArrayList<>();
        for (PrescriptionItem item : items) {
            Drug drug = drugMapper.selectById(item.getDrugId());
            MedicationTeachingCatalog.DrugNote note = drug == null ? null : MedicationTeachingCatalog.NOTES.get(drug.getDrugCode());
            rows.add(new AftercareMedicationGuidanceVO.ItemVO(item.getDrugNameSnapshot(), item.getSpecSnapshot(),
                    item.getUsageMethod(), item.getDosage(), item.getFrequency(), item.getDays(),
                    note == null ? "该药品尚未配置教学指导模板，请以药品说明书或药师指导为准。" : note.noteZh(),
                    note == null ? "No teaching guidance template is configured for this medicine; refer to its leaflet or pharmacist." : note.noteEn()));
        }
        AftercareMedicationGuidanceVO content = new AftercareMedicationGuidanceVO(
                MedicationTeachingCatalog.GENERAL_NOTE_ZH, MedicationTeachingCatalog.GENERAL_NOTE_EN,
                MedicationTeachingCatalog.GUIDANCE_VERSION, rows);
        PrescriptionGuidance g = new PrescriptionGuidance();
        g.setPrescriptionId(prescription.getId());
        g.setReviewId(review.getId());
        g.setTemplateVersion(MedicationTeachingCatalog.GUIDANCE_VERSION);
        g.setPublishedAt(now);
        try { g.setGuidanceJson(json.writeValueAsString(content)); } catch (Exception e) { throw new IllegalStateException("Cannot write medication guidance", e); }
        reviewMapper.insertGuidance(g);
    }

    private List<PrescriptionReviewVO.RuleHitVO> evaluate(List<PrescriptionItem> items, Patient patient) {
        List<PrescriptionReviewVO.RuleHitVO> hits = new ArrayList<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (PrescriptionItem item : items) {
            Drug drug = drugMapper.selectById(item.getDrugId());
            MedicationTeachingCatalog.Ingredient ing = drug == null ? null : MedicationTeachingCatalog.INGREDIENTS.get(drug.getDrugCode());
            if (ing != null) counts.merge(ing.nameEn(), 1, Integer::sum);
        }
        for (var entry : counts.entrySet()) {
            if (entry.getValue() > 1) {
                MedicationTeachingCatalog.Ingredient ing = MedicationTeachingCatalog.INGREDIENTS.values().stream()
                        .filter(i -> i.nameEn().equals(entry.getKey())).findFirst().orElse(null);
                String zh = ing == null ? entry.getKey() : ing.nameZh();
                hits.add(new PrescriptionReviewVO.RuleHitVO("DUP_INGREDIENT", "CAUTION",
                        "同一处方中“" + zh + "”成分出现" + entry.getValue() + "次，请人工核对是否重复用药。",
                        "The active ingredient " + entry.getKey() + " appears " + entry.getValue() + " times in this prescription; manually check for duplication."));
            }
        }
        Integer age = patient == null || patient.getBirthDate() == null ? null : Period.between(patient.getBirthDate(), LocalDate.now()).getYears();
        if (age == null) hits.add(new PrescriptionReviewVO.RuleHitVO("AGE_UNKNOWN", "INFO", "患者出生日期缺失，请人工核对年龄相关用药注意事项。", "Patient birth date is missing; manually check age-related cautions."));
        else if (age < 18) hits.add(new PrescriptionReviewVO.RuleHitVO("PEDIATRIC_REVIEW", "CAUTION", "患者为未成年人（" + age + "岁），请人工核对儿童适用性、用法用量及监护要求；系统不计算剂量。", "The patient is a minor (" + age + " years); manually check paediatric suitability, dosing and supervision. The system does not calculate doses."));
        else if (age >= 65) hits.add(new PrescriptionReviewVO.RuleHitVO("GERIATRIC_REVIEW", "CAUTION", "患者年满65岁，请人工核对老年用药注意事项及相互作用；系统不自动调整剂量。", "The patient is aged 65 or above; manually check geriatric cautions and interactions. The system does not adjust doses."));
        return hits;
    }

    private List<PrescriptionReviewVO.RuleHitVO> readHits(PrescriptionReview review) {
        if (review.getRuleHitsJson() == null) return List.of();
        try { return json.readValue(review.getRuleHitsJson(), new TypeReference<List<PrescriptionReviewVO.RuleHitVO>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Cannot read review hits", e); }
    }
    private String writeHits(List<PrescriptionReviewVO.RuleHitVO> hits) {
        try { return json.writeValueAsString(hits); } catch (Exception e) { throw new IllegalStateException("Cannot write review hits", e); }
    }
    private PrescriptionReviewVO toVO(PrescriptionReview r, boolean liveRulesForPending) {
        PrescriptionVO p = prescriptionMapper.findPharmacyVoById(r.getPrescriptionId());
        if (p == null) throw new IllegalStateException("Prescription missing for review " + r.getId());
        Patient patient = patientMapper.selectById(p.getPatientId());
        Prescription prescription = prescriptionMapper.selectById(r.getPrescriptionId());
        List<PrescriptionItem> raw = itemMapper.listByPrescriptionId(r.getPrescriptionId());
        Integer age = patient == null || patient.getBirthDate() == null ? null : Period.between(patient.getBirthDate(), LocalDate.now()).getYears();
        List<PrescriptionReviewVO.RuleHitVO> hits = PENDING.equals(r.getStatus()) && liveRulesForPending
                ? evaluate(raw, patient) : readHits(r);
        List<PrescriptionReviewVO.ItemVO> items = raw.stream().map(i -> new PrescriptionReviewVO.ItemVO(i.getId(),
                i.getDrugNameSnapshot(), i.getSpecSnapshot(), i.getQuantity(), i.getUsageMethod(), i.getDosage(),
                i.getFrequency(), i.getDays())).toList();
        String reviewerName = r.getReviewerId() == null ? null : staffName(r.getReviewerId());
        return new PrescriptionReviewVO(r.getId(), r.getPrescriptionId(), p.getPrescriptionNo(), r.getVersionNo(), r.getStatus(),
                p.getPatientId(), p.getPatientName(), age, p.getPatientGender(), p.getDoctorId(), p.getDoctorName(),
                p.getTotalAmount(), prescription == null ? p.getStatus() : prescription.getStatus().name(),
                PENDING.equals(r.getStatus()) ? MedicationTeachingCatalog.RULE_VERSION : r.getRuleVersion(), hits, items,
                DateFormats.format(r.getSubmittedAt()), reviewerName, DateFormats.format(r.getReviewedAt()), r.getReviewComment(),
                r.getDoctorResponse());
    }
    private String staffName(Long id) {
        var account = staffAccountMapper.selectById(id);
        return account == null ? null : account.getNameZh();
    }
    private Long prescriptionPatientId(Prescription p) {
        PrescriptionVO vo = prescriptionMapper.findPharmacyVoById(p.getId());
        return vo == null ? null : vo.getPatientId();
    }
    private AuthPrincipal requirePharmacist() {
        AuthPrincipal p = AuthContext.requireStaff();
        if (!p.hasRole(RoleCode.PHARMACIST)) throw BusinessException.forbidden("review.pharmacist.required");
        return p;
    }
    private static String optional(String v, int max, String key) {
        if (v == null || v.isBlank()) return null;
        String x = v.trim(); if (x.length() > max) throw BusinessException.badRequest(key); return x;
    }
}
