package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.PatientPriorityApplication;
import com.neusoft.his.dto.ApplyPriorityPolicyCommand;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.PatientPriorityMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.support.PriorityPolicyCatalog;
import com.neusoft.his.support.PriorityPolicyCatalog.Policy;
import com.neusoft.his.vo.PatientPriorityStatusVO;
import com.neusoft.his.vo.PatientPriorityStatusVO.ActivePolicyVO;
import com.neusoft.his.vo.PatientPriorityStatusVO.ApplicationVO;
import com.neusoft.his.vo.PatientPriorityStatusVO.PolicyOptionVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * P2 FR-23 教学模拟优待政策：登录账号只为名下实际就诊人填写对应模拟申请，提交即自动通过。
 * 无员工审核接口；只保存自述与策略快照，不接真实证件/政府接口、不给收费/挂号/排队赋权。
 */
@Service
public class PatientPriorityPolicyAppService {
    private static final String APPROVED = "APPROVED";
    private static final String REPLACED = "REPLACED";
    private static final String WITHDRAWN = "WITHDRAWN";

    private final PatientMapper patientMapper;
    private final PatientPriorityMapper priorityMapper;
    private final NoGenerator noGenerator;

    public PatientPriorityPolicyAppService(PatientMapper patientMapper, PatientPriorityMapper priorityMapper,
                                           NoGenerator noGenerator) {
        this.patientMapper = patientMapper;
        this.priorityMapper = priorityMapper;
        this.noGenerator = noGenerator;
    }

    /** 只读取当前公众账号名下实际就诊人；不返回其他人的申请/声明。 */
    @Transactional(readOnly = true)
    public List<PatientPriorityStatusVO> myPriorityPolicies() {
        AuthPrincipal operator = AuthContext.requirePublic();
        return patientMapper.listByAccountId(operator.getId()).stream().map(p -> toVO(p, operator)).toList();
    }

    /** 模拟申请：填写说明并确认自述声明后立即通过；改选时旧有效申请保留为REPLACED。 */
    @Transactional
    public PatientPriorityStatusVO apply(ApplyPriorityPolicyCommand command) {
        AuthPrincipal operator = AuthContext.requirePublic();
        if (command == null || command.patientId() == null) {
            throw BusinessException.badRequest("priority.patient.required");
        }
        String policyCode = command.policyCode() == null ? "" : command.policyCode().trim().toUpperCase(Locale.ROOT);
        Policy policy = PriorityPolicyCatalog.find(policyCode);
        if (policy == null) {
            throw BusinessException.badRequest("priority.policy.invalid");
        }
        if (!Boolean.TRUE.equals(command.confirmed())) {
            throw BusinessException.badRequest("priority.confirm.required");
        }
        String statement = command.statement() == null ? "" : command.statement().trim();
        if (statement.length() < 4 || statement.length() > 300) {
            throw BusinessException.badRequest("priority.statement.invalid");
        }
        // 锁实际就诊人行，串行化该患者的所有改选/撤回；同时校验当前公众账号归属。
        Patient patient = patientMapper.selectByIdForUpdate(command.patientId());
        if (patient == null || !Objects.equals(operator.getId(), patient.getPatientAccountId())) {
            throw BusinessException.forbidden("priority.patient.notFound");
        }
        PatientPriorityApplication active = priorityMapper.selectActiveByPatientId(patient.getId());
        if (active != null && policy.code().equals(active.getPolicyCode())) {
            throw BusinessException.conflict("priority.alreadySelected");
        }
        LocalDateTime now = LocalDateTime.now();
        String applicationNo = noGenerator.nextPriorityApplicationNo();
        if (active != null) {
            if (priorityMapper.replaceActive(patient.getId(), now) != 1) {
                throw BusinessException.conflict("priority.stateChanged");
            }
            priorityMapper.insertEvent(active.getId(), patient.getId(), "REPLACED", APPROVED, REPLACED,
                    operator.getId(), "REPLACED_BY:" + applicationNo);
        }
        PatientPriorityApplication application = new PatientPriorityApplication();
        application.setApplicationNo(applicationNo);
        application.setPatientId(patient.getId());
        application.setApplicantAccountId(operator.getId());
        application.setPolicyCode(policy.code());
        application.setPolicyNameZh(policy.nameZh());
        application.setPolicyNameEn(policy.nameEn());
        application.setConditionSnapshotZh(policy.conditionZh());
        application.setConditionSnapshotEn(policy.conditionEn());
        application.setDeclaredStatement(statement);
        application.setDeclarationConfirmed(true);
        application.setApprovalMode(PriorityPolicyCatalog.APPROVAL_MODE);
        application.setStatus(APPROVED);
        application.setSubmittedAt(now);
        try {
            priorityMapper.insert(application);
        } catch (DuplicateKeyException duplicate) {
            // 行锁外的极端重放/并发请求：唯一活动患者索引兜底，不产生第二个当前类型。
            throw BusinessException.conflict("priority.stateChanged");
        }
        priorityMapper.insertEvent(application.getId(), patient.getId(), "AUTO_APPROVED", null, APPROVED,
                operator.getId(), "TEACHING_SIMULATION_SELF_DECLARATION_NO_STAFF_REVIEW");
        return toVO(patient, operator);
    }

    /** 本人可撤回当前类型；历史记录与事件不删除。撤回后可重新填写申请。 */
    @Transactional
    public PatientPriorityStatusVO withdraw(Long applicationId) {
        AuthPrincipal operator = AuthContext.requirePublic();
        PatientPriorityApplication snapshot = applicationId == null ? null : priorityMapper.selectById(applicationId);
        if (snapshot == null || !Objects.equals(operator.getId(), snapshot.getApplicantAccountId())) {
            throw BusinessException.forbidden("priority.application.notFound");
        }
        Patient patient = patientMapper.selectByIdForUpdate(snapshot.getPatientId());
        if (patient == null || !Objects.equals(operator.getId(), patient.getPatientAccountId())) {
            throw BusinessException.forbidden("priority.application.notFound");
        }
        PatientPriorityApplication application = priorityMapper.selectByIdForUpdate(applicationId);
        if (application == null || !Objects.equals(operator.getId(), application.getApplicantAccountId())) {
            throw BusinessException.forbidden("priority.application.notFound");
        }
        if (!APPROVED.equals(application.getStatus())) {
            throw BusinessException.conflict("priority.application.notActive");
        }
        LocalDateTime now = LocalDateTime.now();
        if (priorityMapper.withdraw(applicationId, patient.getId(), now) != 1) {
            throw BusinessException.conflict("priority.stateChanged");
        }
        priorityMapper.insertEvent(application.getId(), patient.getId(), "WITHDRAWN", APPROVED, WITHDRAWN,
                operator.getId(), "WITHDRAWN_BY_ACCOUNT_HOLDER");
        return toVO(patient, operator);
    }

    private PatientPriorityStatusVO toVO(Patient patient, AuthPrincipal operator) {
        PatientPriorityApplication active = priorityMapper.selectActiveByPatientId(patient.getId());
        ActivePolicyVO current = active == null ? null : new ActivePolicyVO(active.getId(), active.getApplicationNo(),
                active.getPolicyCode(), active.getPolicyNameZh(), active.getPolicyNameEn(), active.getDeclaredStatement(),
                active.getStatus(), active.getApprovalMode(), DateFormats.format(active.getSubmittedAt()));
        List<PolicyOptionVO> policies = PriorityPolicyCatalog.all().stream().map(p -> new PolicyOptionVO(
                p.code(), p.nameZh(), p.nameEn(), p.conditionZh(), p.conditionEn(),
                active != null && p.code().equals(active.getPolicyCode()))).toList();
        List<ApplicationVO> history = priorityMapper.listByPatientId(patient.getId()).stream().limit(20).map(a -> new ApplicationVO(
                a.getId(), a.getApplicationNo(), a.getPolicyCode(), a.getPolicyNameZh(), a.getPolicyNameEn(),
                a.getDeclaredStatement(), a.getStatus(), a.getApprovalMode(),
                DateFormats.format(a.getSubmittedAt()), DateFormats.format(a.getEndedAt()))).toList();
        return new PatientPriorityStatusVO(patient.getId(), patient.getName(), current, policies, history);
    }
}
