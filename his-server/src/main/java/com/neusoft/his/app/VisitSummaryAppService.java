package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.domain.PatientVisitSummary;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.dto.SaveVisitSummaryCommand;
import com.neusoft.his.mapper.PatientVisitSummaryMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.VisitSummaryVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** B1正式患者版小结：仅开单医生本人诊次可写；草稿独立，发布冻结版本，修订须新版本并替代旧版。 */
@Service
public class VisitSummaryAppService {
    private static final String DRAFT = "DRAFT", PUBLISHED = "PUBLISHED", SUPERSEDED = "SUPERSEDED";
    private final PatientVisitSummaryMapper summaryMapper;
    private final RegistrationMapper registrationMapper;

    public VisitSummaryAppService(PatientVisitSummaryMapper summaryMapper, RegistrationMapper registrationMapper) {
        this.summaryMapper = summaryMapper;
        this.registrationMapper = registrationMapper;
    }

    @Transactional(readOnly = true)
    public List<VisitSummaryVO> listMine() {
        AuthPrincipal doctor = requireDoctor();
        List<VisitSummaryVO> result = new ArrayList<>();
        for (Registration r : registrationMapper.list(null, null, RegistrationStatus.COMPLETED.name(), null, null)) {
            if (doctor.getId().equals(r.getDoctorId())) {
                for (PatientVisitSummary s : summaryMapper.listByRegistrationId(r.getId())) result.add(toVO(s, r));
            }
        }
        return result;
    }

    @Transactional
    public VisitSummaryVO createDraft(Long registrationId, SaveVisitSummaryCommand command) {
        AuthPrincipal doctor = requireDoctor();
        Registration r = registrationMapper.selectByIdForUpdate(registrationId);
        requireOwnedCompleted(r, doctor);
        if (summaryMapper.selectDraftByRegistrationId(registrationId) != null) throw BusinessException.conflict("summary.draft.exists");
        if (summaryMapper.selectPublishedByRegistrationId(registrationId) != null) throw BusinessException.conflict("summary.published.exists");
        return insertDraft(r, doctor, command);
    }

    @Transactional
    public VisitSummaryVO updateDraft(Long id, SaveVisitSummaryCommand command) {
        AuthPrincipal doctor = requireDoctor();
        PatientVisitSummary snap = id == null ? null : summaryMapper.selectById(id);
        if (snap == null) throw BusinessException.forbidden("summary.notFound");
        Registration r = registrationMapper.selectByIdForUpdate(snap.getRegistrationId());
        requireOwnedCompleted(r, doctor);
        PatientVisitSummary s = summaryMapper.selectByIdForUpdate(id);
        if (s == null) throw BusinessException.forbidden("summary.notFound");
        if (!DRAFT.equals(s.getStatus())) throw BusinessException.conflict("summary.notDraft");
        apply(s, command);
        s.setUpdatedAt(LocalDateTime.now());
        if (summaryMapper.updateDraft(s) != 1) throw BusinessException.conflict("summary.stateChanged");
        return toVO(s, r);
    }

    @Transactional
    public VisitSummaryVO publish(Long id) {
        AuthPrincipal doctor = requireDoctor();
        PatientVisitSummary snap = id == null ? null : summaryMapper.selectById(id);
        if (snap == null) throw BusinessException.forbidden("summary.notFound");
        Registration r = registrationMapper.selectByIdForUpdate(snap.getRegistrationId());
        requireOwnedCompleted(r, doctor);
        PatientVisitSummary s = summaryMapper.selectByIdForUpdate(id);
        if (s == null) throw BusinessException.forbidden("summary.notFound");
        if (!DRAFT.equals(s.getStatus())) throw BusinessException.conflict("summary.notDraft");
        PatientVisitSummary previous = summaryMapper.selectPublishedByRegistrationId(r.getId());
        if (previous != null && !previous.getId().equals(s.getId())) {
            if (summaryMapper.supersedePublished(r.getId(), s.getId()) != 1) throw BusinessException.conflict("summary.stateChanged");
        }
        LocalDateTime now = LocalDateTime.now();
        s.setPublishedBy(doctor.getId()); s.setPublishedAt(now); s.setUpdatedAt(now);
        if (summaryMapper.publish(s) != 1) throw BusinessException.conflict("summary.stateChanged");
        s.setStatus(PUBLISHED);
        return toVO(s, r);
    }

    /** 对已发布版本发起修订：复制旧版到新的DRAFT，原PUBLISHED继续对患者可见直到新版发布。 */
    @Transactional
    public VisitSummaryVO revise(Long registrationId) {
        AuthPrincipal doctor = requireDoctor();
        Registration r = registrationMapper.selectByIdForUpdate(registrationId);
        requireOwnedCompleted(r, doctor);
        PatientVisitSummary published = summaryMapper.selectPublishedByRegistrationId(registrationId);
        if (published == null) throw BusinessException.conflict("summary.revision.noPublished");
        if (summaryMapper.selectDraftByRegistrationId(registrationId) != null) throw BusinessException.conflict("summary.draft.exists");
        PatientVisitSummary draft = new PatientVisitSummary();
        draft.setRegistrationId(registrationId);
        draft.setVersionNo(summaryMapper.selectMaxVersion(registrationId) + 1);
        draft.setStatus(DRAFT); draft.setTitle(published.getTitle()); draft.setSummaryText(published.getSummaryText());
        draft.setAdviceText(published.getAdviceText()); draft.setFollowupNote(published.getFollowupNote());
        draft.setCreatedBy(doctor.getId()); LocalDateTime now = LocalDateTime.now();
        draft.setCreatedAt(now); draft.setUpdatedAt(now);
        summaryMapper.insert(draft);
        return toVO(draft, r);
    }

    private VisitSummaryVO insertDraft(Registration r, AuthPrincipal doctor, SaveVisitSummaryCommand command) {
        PatientVisitSummary s = new PatientVisitSummary();
        s.setRegistrationId(r.getId()); s.setVersionNo(summaryMapper.selectMaxVersion(r.getId()) + 1); s.setStatus(DRAFT);
        apply(s, command); s.setCreatedBy(doctor.getId()); LocalDateTime now = LocalDateTime.now();
        s.setCreatedAt(now); s.setUpdatedAt(now); summaryMapper.insert(s);
        return toVO(s, r);
    }
    private void apply(PatientVisitSummary s, SaveVisitSummaryCommand c) {
        if (c == null) throw BusinessException.badRequest("summary.content.required");
        s.setTitle(required(c.title(), 200, "summary.title.invalid"));
        s.setSummaryText(required(c.summaryText(), 2000, "summary.text.invalid"));
        s.setAdviceText(required(c.adviceText(), 2000, "summary.advice.invalid"));
        String note = c.followupNote() == null ? null : c.followupNote().trim();
        if (note != null && note.isEmpty()) note = null;
        if (note != null && note.length() > 500) throw BusinessException.badRequest("summary.followup.invalid");
        s.setFollowupNote(note);
    }
    private String required(String v, int max, String key) {
        if (v == null || v.trim().isEmpty()) throw BusinessException.badRequest(key);
        String x = v.trim(); if (x.length() > max) throw BusinessException.badRequest(key); return x;
    }
    private AuthPrincipal requireDoctor() {
        AuthPrincipal p = AuthContext.requireStaff();
        if (!p.hasRole(RoleCode.OUTPATIENT_DOCTOR)) throw BusinessException.forbidden("summary.doctorOnly");
        return p;
    }
    private void requireOwnedCompleted(Registration r, AuthPrincipal doctor) {
        if (r == null) throw BusinessException.forbidden("summary.notFound");
        if (!doctor.getId().equals(r.getDoctorId())) throw BusinessException.forbidden("summary.notOwned");
        if (r.getStatus() != RegistrationStatus.COMPLETED) throw BusinessException.badRequest("summary.visit.notCompleted");
    }
    private VisitSummaryVO toVO(PatientVisitSummary s, Registration r) {
        return new VisitSummaryVO(s.getId(), s.getRegistrationId(), r.getRegistrationNo(), r.getPatientName(), r.getDoctorNameZh(),
                DateFormats.format(r.getScheduleWorkDate()), r.getSchedulePeriod(), s.getVersionNo(), s.getStatus(), s.getTitle(),
                s.getSummaryText(), s.getAdviceText(), s.getFollowupNote(), DateFormats.format(s.getCreatedAt()),
                DateFormats.format(s.getUpdatedAt()), DateFormats.format(s.getPublishedAt()));
    }
}
