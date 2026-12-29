package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.domain.MedicalRecord;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.dto.AcceptRegistrationCommand;
import com.neusoft.his.dto.CompleteConsultationCommand;
import com.neusoft.his.dto.OutpatientVisitQuery;
import com.neusoft.his.dto.SaveMedicalRecordCommand;
import com.neusoft.his.mapper.MedicalRecordMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.MaskUtils;
import com.neusoft.his.vo.MedicalRecordVO;
import com.neusoft.his.vo.OutpatientVisitVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 门诊接诊、病历与结束就诊（FR-29；WF-CLIN-01/02/05）。 */
@Service
public class OutpatientAppService {

    private static final int MAX_DIAGNOSIS_LENGTH = 500;
    private static final int MAX_TEXT_LENGTH = 10000;

    private final RegistrationMapper registrationMapper;
    private final MedicalRecordMapper medicalRecordMapper;
    private final BusinessLogService businessLogService;
    private final P1bAppService p1bAppService;

    public OutpatientAppService(RegistrationMapper registrationMapper, MedicalRecordMapper medicalRecordMapper,
                                BusinessLogService businessLogService, P1bAppService p1bAppService) {
        this.registrationMapper = registrationMapper;
        this.medicalRecordMapper = medicalRecordMapper;
        this.businessLogService = businessLogService;
        this.p1bAppService = p1bAppService;
    }

    /** 当前医生本人的待诊与就诊中队列；不返回其他医生、已退号或已完成记录。 */
    public List<OutpatientVisitVO> listCurrentVisits(OutpatientVisitQuery query) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        String keyword = query == null ? null : trimToNull(query.keyword());
        return registrationMapper.list(null, null, null, null, keyword).stream()
                .filter(r -> doctor.getId().equals(r.getDoctorId()))
                .filter(r -> r.getStatus() == RegistrationStatus.WAIT_CONSULTATION
                        || r.getStatus() == RegistrationStatus.IN_CONSULTATION)
                .map(OutpatientAppService::toVisitVO)
                .toList();
    }

    /** 当前医生本人已完成的只读诊次。 */
    public List<OutpatientVisitVO> listCompletedVisits(OutpatientVisitQuery query) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        String keyword = query == null ? null : trimToNull(query.keyword());
        return registrationMapper.list(null, null, RegistrationStatus.COMPLETED.name(), null, keyword).stream()
                .filter(r -> doctor.getId().equals(r.getDoctorId()))
                .map(OutpatientAppService::toVisitVO)
                .toList();
    }

    /** 本人诊次的正式病历；尚未保存时返回 null，Controller 用空 list 表示。 */
    public MedicalRecordVO getMedicalRecord(Long registrationId) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        if (registrationId == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        Registration registration = registrationMapper.selectById(registrationId);
        requireAccessibleVisit(registration, doctor);
        MedicalRecord record = medicalRecordMapper.selectByRegistrationId(registrationId);
        return record == null ? null : toMedicalRecordVO(record, registration);
    }

    @Transactional
    public OutpatientVisitVO acceptRegistration(AcceptRegistrationCommand command) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        if (command == null || command.registrationId() == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        LocalDateTime now = LocalDateTime.now();
        Registration registration = registrationMapper.selectByIdForUpdate(command.registrationId());
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        String fromStatus = registration.getStatus() == null ? null : registration.getStatus().name();
        registration.accept(doctor.getId(), now);
        registrationMapper.update(registration);
        businessLogService.log(BusinessObjectType.REGISTRATION, registration.getId(), "ACCEPT_CONSULTATION",
                fromStatus, registration.getStatus().name(), OperatorType.STAFF, doctor.getId(),
                doctor.getDisplayName(), registration.getPatientId(), registration.getId(),
                registration.getRegistrationFee(), null, "doctorId=" + doctor.getId());
        return toVisitVO(registrationMapper.selectById(registration.getId()));
    }

    @Transactional
    public MedicalRecordVO saveMedicalRecord(SaveMedicalRecordCommand command) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        if (command == null || command.registrationId() == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        String chiefComplaint = normalizeText(command.chiefComplaint());
        String presentIllness = normalizeText(command.presentIllness());
        String pastHistory = normalizeText(command.pastHistory());
        String preliminaryDiagnosis = normalizeText(command.preliminaryDiagnosis());
        String finalDiagnosis = normalizeText(command.finalDiagnosis());
        String doctorAdvice = normalizeText(command.doctorAdvice());
        if (chiefComplaint.isEmpty() && presentIllness.isEmpty() && pastHistory.isEmpty()
                && preliminaryDiagnosis.isEmpty() && finalDiagnosis.isEmpty() && doctorAdvice.isEmpty()) {
            throw BusinessException.badRequest("medicalRecord.empty");
        }
        if (preliminaryDiagnosis.length() > MAX_DIAGNOSIS_LENGTH
                || finalDiagnosis.length() > MAX_DIAGNOSIS_LENGTH
                || chiefComplaint.length() > MAX_TEXT_LENGTH || presentIllness.length() > MAX_TEXT_LENGTH
                || pastHistory.length() > MAX_TEXT_LENGTH || doctorAdvice.length() > MAX_TEXT_LENGTH) {
            throw BusinessException.badRequest("medicalRecord.fieldTooLong");
        }
        LocalDateTime now = LocalDateTime.now();
        Registration registration = registrationMapper.selectByIdForUpdate(command.registrationId());
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (!doctor.getId().equals(registration.getDoctorId())) {
            throw BusinessException.forbidden("outpatient.visit.notOwned");
        }
        if (registration.getStatus() == RegistrationStatus.COMPLETED) {
            throw BusinessException.badRequest("medicalRecord.readOnly");
        }
        if (registration.getStatus() != RegistrationStatus.IN_CONSULTATION) {
            throw BusinessException.badRequest("outpatient.visit.notInConsultation", registration.getStatus());
        }
        MedicalRecord record = medicalRecordMapper.selectByRegistrationId(registration.getId());
        boolean created = record == null;
        if (created) {
            record = new MedicalRecord();
            record.setRegistrationId(registration.getId());
            record.setDoctorId(doctor.getId());
            record.setCreatedAt(now);
            record.setUpdatedAt(now);
        }
        record.reviseContent(chiefComplaint, presentIllness, pastHistory,
                preliminaryDiagnosis, finalDiagnosis, doctorAdvice);
        if (created) {
            medicalRecordMapper.insert(record);
        } else {
            int changed = medicalRecordMapper.updateContent(record);
            if (changed != 1) {
                throw BusinessException.conflict("outpatient.visit.concurrentChange");
            }
        }
        businessLogService.log(BusinessObjectType.MEDICALRECORD, record.getId(),
                created ? "CREATE_MEDICAL_RECORD" : "UPDATE_MEDICAL_RECORD", null, null,
                OperatorType.STAFF, doctor.getId(), doctor.getDisplayName(), registration.getPatientId(),
                registration.getId(), null, null, "doctorId=" + doctor.getId());
        MedicalRecord saved = medicalRecordMapper.selectByRegistrationId(registration.getId());
        return toMedicalRecordVO(saved, registration);
    }

    @Transactional
    public OutpatientVisitVO completeConsultation(CompleteConsultationCommand command) {
        AuthPrincipal doctor = requireOutpatientDoctor();
        if (command == null || command.registrationId() == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        LocalDateTime now = LocalDateTime.now();
        Registration registration = registrationMapper.selectByIdForUpdate(command.registrationId());
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        String fromStatus = registration.getStatus() == null ? null : registration.getStatus().name();
        registration.complete(doctor.getId(), now);
        registrationMapper.update(registration);
        // P1-B：完成一次按时就诊后按教学规则恢复少量信誉（每挂号单只记一次）。
        // 旧单元测试以Mockito手工构造本服务时没有该新协作对象；生产Spring上下文始终注入。
        if (p1bAppService != null) p1bAppService.rewardCompletedVisit(registration.getId());
        MedicalRecord record = medicalRecordMapper.selectByRegistrationId(registration.getId());
        businessLogService.log(BusinessObjectType.REGISTRATION, registration.getId(), "COMPLETE_CONSULTATION",
                fromStatus, registration.getStatus().name(), OperatorType.STAFF, doctor.getId(),
                doctor.getDisplayName(), registration.getPatientId(), registration.getId(),
                registration.getRegistrationFee(), null,
                "doctorId=" + doctor.getId() + ",medicalRecord=" + (record == null ? "none" : record.getId()));
        return toVisitVO(registrationMapper.selectById(registration.getId()));
    }

    private AuthPrincipal requireOutpatientDoctor() {
        AuthPrincipal principal = AuthContext.requireStaff();
        if (!principal.hasRole(RoleCode.OUTPATIENT_DOCTOR)) {
            throw BusinessException.forbidden("outpatient.doctor.required");
        }
        return principal;
    }

    private void requireAccessibleVisit(Registration registration, AuthPrincipal doctor) {
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (!doctor.getId().equals(registration.getDoctorId())) {
            throw BusinessException.forbidden("outpatient.visit.notOwned");
        }
        if (registration.getStatus() != RegistrationStatus.IN_CONSULTATION
                && registration.getStatus() != RegistrationStatus.COMPLETED) {
            throw BusinessException.badRequest("outpatient.visit.notInConsultation", registration.getStatus());
        }
    }

    private static MedicalRecordVO toMedicalRecordVO(MedicalRecord record, Registration registration) {
        return new MedicalRecordVO(record.getId(), record.getRegistrationId(), record.getDoctorId(),
                record.getChiefComplaint(), record.getPresentIllness(), record.getPastHistory(),
                record.getPreliminaryDiagnosis(), record.getFinalDiagnosis(), record.getDoctorAdvice(),
                DateFormats.format(record.getCreatedAt()), DateFormats.format(record.getUpdatedAt()),
                registration.getStatus() == RegistrationStatus.COMPLETED);
    }

    private static OutpatientVisitVO toVisitVO(Registration r) {
        return new OutpatientVisitVO(r.getId(), r.getRegistrationNo(), r.getPatientId(), r.getPatientNo(),
                r.getPatientName(), MaskUtils.maskDocumentNo(r.getPatientDocumentNo()),
                MaskUtils.maskPhone(r.getPatientPhone()), r.getScheduleId(), r.getDepartmentId(),
                r.getDepartmentNameZh(), r.getDepartmentNameEn(), r.getDoctorId(),
                r.getDoctorNameZh(), r.getDoctorNameEn(), DateFormats.format(r.getScheduleWorkDate()),
                r.getSchedulePeriod(), r.getQueueNo(), r.isQueueVoided(),
                r.getChannel() == null ? null : r.getChannel().name(),
                r.getStatus() == null ? null : r.getStatus().name(), r.getRegistrationFee(),
                DateFormats.format(r.getPaidAt()), DateFormats.format(r.getCreatedAt()),
                DateFormats.format(r.getUpdatedAt()));
    }

    private static String normalizeText(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
