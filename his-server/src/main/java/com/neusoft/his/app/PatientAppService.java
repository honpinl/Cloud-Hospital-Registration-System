package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.dto.PatientCommand;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.MaskUtils;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.PatientVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** 患者档案（FR-02）：窗口建档查档 + 公众端本人/名下就诊人维护。 */
@Service
public class PatientAppService {

    private static final Set<String> DOCUMENT_TYPES = Set.of("ID_CARD", "PASSPORT", "OTHER");
    private static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "OTHER");

    private final PatientMapper patientMapper;
    private final NoGenerator noGenerator;
    private final BusinessLogService businessLogService;

    public PatientAppService(PatientMapper patientMapper, NoGenerator noGenerator, BusinessLogService businessLogService) {
        this.patientMapper = patientMapper;
        this.noGenerator = noGenerator;
        this.businessLogService = businessLogService;
    }

    public List<PatientVO> searchStaff(String keyword, String documentType, String documentNo) {
        return patientMapper.search(trimToNull(keyword), trimToNull(documentType), trimToNull(documentNo))
                .stream().map(PatientAppService::toVO).toList();
    }

    public PatientVO getStaff(Long id) {
        Patient patient = patientMapper.selectById(id);
        if (patient == null) {
            throw BusinessException.badRequest("patient.notFound");
        }
        return toVO(patient);
    }

    @Transactional
    public PatientVO createStaff(PatientCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        Patient patient = buildPatient(command, null);
        return create(patient, OperatorType.STAFF, operator.getId(), operator.getDisplayName());
    }

    @Transactional
    public PatientVO createPublic(PatientCommand command) {
        AuthPrincipal operator = AuthContext.requirePublic();
        Patient patient = buildPatient(command, operator.getId());
        return create(patient, OperatorType.PATIENT, operator.getId(), operator.getDisplayName());
    }

    public List<PatientVO> listMine() {
        AuthPrincipal operator = AuthContext.requirePublic();
        return patientMapper.listByAccountId(operator.getId()).stream().map(PatientAppService::toVO).toList();
    }

    @Transactional
    public PatientVO updateMine(Long id, PatientCommand command) {
        AuthPrincipal operator = AuthContext.requirePublic();
        Patient existing = patientMapper.selectById(id);
        if (existing == null) {
            throw BusinessException.badRequest("patient.notFound");
        }
        if (existing.getPatientAccountId() == null || !existing.getPatientAccountId().equals(operator.getId())) {
            throw BusinessException.forbidden("patient.notOwned");
        }
        Patient updated = buildPatient(command, operator.getId());
        Patient sameDocument = patientMapper.selectByDocument(updated.getDocumentType(), updated.getDocumentNo());
        if (sameDocument != null && !sameDocument.getId().equals(id)) {
            throw BusinessException.badRequest("patient.document.exists");
        }
        existing.setName(updated.getName());
        existing.setDocumentType(updated.getDocumentType());
        existing.setDocumentNo(updated.getDocumentNo());
        existing.setPhone(updated.getPhone() == null ? existing.getPhone() : updated.getPhone());
        existing.setGender(updated.getGender());
        existing.setBirthDate(updated.getBirthDate());
        patientMapper.update(existing);
        businessLogService.log(BusinessObjectType.PATIENT, existing.getId(), "UPDATE", null, null,
                OperatorType.PATIENT, operator.getId(), operator.getDisplayName(), existing.getId(), null, null, null,
                "患者自助更新就诊人资料");
        return toVO(patientMapper.selectById(id));
    }

    private PatientVO create(Patient patient, OperatorType operatorType, Long operatorId, String operatorName) {
        Patient existing = patientMapper.selectByDocument(patient.getDocumentType(), patient.getDocumentNo());
        if (existing != null) {
            throw BusinessException.badRequest("patient.document.exists");
        }
        patient.setPatientNo(noGenerator.nextPatientNo());
        patientMapper.insert(patient);
        businessLogService.log(BusinessObjectType.PATIENT, patient.getId(), "CREATE", null, null,
                operatorType, operatorId, operatorName, patient.getId(), null, null, null,
                "新建患者档案 " + patient.getPatientNo());
        return toVO(patient);
    }

    private Patient buildPatient(PatientCommand command, Long accountId) {
        if (command == null || isBlank(command.name()) || isBlank(command.documentType()) || isBlank(command.documentNo())) {
            throw BusinessException.badRequest("patient.requiredFields");
        }
        String documentType = command.documentType().trim();
        if (!DOCUMENT_TYPES.contains(documentType)) {
            throw BusinessException.badRequest("patient.documentType.invalid");
        }
        String gender = trimToNull(command.gender());
        if (gender != null && !GENDERS.contains(gender)) {
            throw BusinessException.badRequest("patient.gender.invalid");
        }
        LocalDate birthDate = null;
        if (!isBlank(command.birthDate())) {
            birthDate = DateFormats.parseDateOrNull(command.birthDate());
            if (birthDate == null) {
                throw BusinessException.badRequest("generic.badRequest");
            }
        }
        Patient patient = new Patient();
        patient.setPatientAccountId(accountId);
        patient.setName(command.name().trim());
        patient.setDocumentType(documentType);
        patient.setDocumentNo(command.documentNo().trim().toUpperCase());
        patient.setPhone(trimToNull(command.phone()));
        patient.setGender(gender);
        patient.setBirthDate(birthDate);
        return patient;
    }

    public static PatientVO toVO(Patient p) {
        return new PatientVO(p.getId(), p.getPatientNo(), p.getPatientAccountId(), p.getName(), p.getDocumentType(),
                MaskUtils.maskDocumentNo(p.getDocumentNo()), MaskUtils.maskPhone(p.getPhone()), p.getGender(),
                DateFormats.format(p.getBirthDate()), DateFormats.format(p.getCreatedAt()));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
