package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.auth.AuthSessionService;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.AccountStatus;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.PatientAccount;
import com.neusoft.his.domain.UserPreference;
import com.neusoft.his.dto.ChangePasswordCommand;
import com.neusoft.his.dto.ForgotPasswordCommand;
import com.neusoft.his.dto.PublicLoginCommand;
import com.neusoft.his.dto.PublicRegisterCommand;
import com.neusoft.his.dto.UpdatePreferenceCommand;
import com.neusoft.his.dto.UpdateProfileCommand;
import com.neusoft.his.mapper.PatientAccountMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.UserPreferenceMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.MaskUtils;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.support.PasswordHasher;
import com.neusoft.his.vo.PreferenceVO;
import com.neusoft.his.vo.PublicAccountVO;
import com.neusoft.his.vo.PublicLoginVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** 公众账号注册、登录、资料、密码与展示偏好（FR-26）。公众账号与员工账号体系完全隔离。 */
@Service
public class PatientAccountAppService {

    private static final Set<String> LANGUAGES = Set.of("zh-CN", "en-US");
    private static final Set<String> THEMES = Set.of("light", "dark");
    private static final Set<String> FONT_SIZES = Set.of("standard", "large", "extra_large");
    private static final Pattern NAME_PATTERN = Pattern.compile("^[\\u4e00-\\u9fa5A-Za-z0-9_.@·-]{2,50}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+\\-\\s]{5,20}$");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("^(?:\\d{15}|\\d{17}[\\dXx])$");
    private static final Pattern OTHER_DOCUMENT_PATTERN = Pattern.compile("^[A-Za-z0-9-]{3,40}$");
    private static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    private static final Set<String> DOCUMENT_TYPES = Set.of("ID_CARD", "PASSPORT", "OTHER");
    private static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "OTHER");

    private final PatientAccountMapper accountMapper;
    private final UserPreferenceMapper preferenceMapper;
    private final PatientMapper patientMapper;
    private final NoGenerator noGenerator;
    private final AuthSessionService sessionService;
    private final BusinessLogService businessLogService;
    private final P1bAppService p1bAppService;

    public PatientAccountAppService(PatientAccountMapper accountMapper, UserPreferenceMapper preferenceMapper,
                                    PatientMapper patientMapper, NoGenerator noGenerator,
                                    AuthSessionService sessionService, BusinessLogService businessLogService,
                                    P1bAppService p1bAppService) {
        this.accountMapper = accountMapper;
        this.preferenceMapper = preferenceMapper;
        this.patientMapper = patientMapper;
        this.noGenerator = noGenerator;
        this.sessionService = sessionService;
        this.businessLogService = businessLogService;
        this.p1bAppService = p1bAppService;
    }

    @Transactional
    public PublicLoginVO register(PublicRegisterCommand command) {
        if (command == null || isBlank(command.name())) {
            throw BusinessException.badRequest("account.name.required");
        }
        String name = command.name().trim();
        // 账户名直接使用真实姓名，不再单独设置登录名。
        String loginName = name;
        if (!NAME_PATTERN.matcher(name).matches()) {
            throw BusinessException.badRequest("account.name.invalid");
        }
        if (command.password() == null || command.password().length() < 6) {
            throw BusinessException.badRequest("account.password.tooShort");
        }
        if (command.password().length() > 64) {
            throw BusinessException.badRequest("account.password.tooLong");
        }
        String phone = trimToNull(command.phone());
        if (phone == null) {
            throw BusinessException.badRequest("account.phone.required");
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw BusinessException.badRequest("account.phone.invalid");
        }
        String email = trimToNull(command.email());
        if (email != null && email.length() > 100) {
            throw BusinessException.badRequest("account.email.tooLong");
        }
        validateEmailIfPresent(email);
        String documentType = isBlank(command.documentType()) ? "ID_CARD" : command.documentType().trim().toUpperCase();
        if (!DOCUMENT_TYPES.contains(documentType)) {
            throw BusinessException.badRequest("patient.documentType.invalid");
        }
        String documentNo = trimToNull(command.documentNo());
        if (documentNo == null) {
            throw BusinessException.badRequest("account.documentNo.required");
        }
        documentNo = documentNo.toUpperCase();
        if ("ID_CARD".equals(documentType)) {
            if (!ID_CARD_PATTERN.matcher(documentNo).matches()) {
                throw BusinessException.badRequest("account.documentNo.invalid");
            }
        } else if (!OTHER_DOCUMENT_PATTERN.matcher(documentNo).matches()) {
            throw BusinessException.badRequest("account.documentNo.invalid");
        }
        String gender = trimToNull(command.gender());
        if (gender == null) {
            throw BusinessException.badRequest("account.gender.required");
        }
        if (!GENDERS.contains(gender)) {
            throw BusinessException.badRequest("patient.gender.invalid");
        }
        LocalDate birthDate = null;
        if (!isBlank(command.birthDate())) {
            birthDate = DateFormats.parseDateOrNull(command.birthDate().trim());
            if (birthDate == null || birthDate.isAfter(LocalDate.now())) {
                throw BusinessException.badRequest("account.birthDate.invalid");
            }
        }
        if (accountMapper.selectByLoginName(loginName) != null || !accountMapper.selectByName(loginName).isEmpty()) {
            throw BusinessException.badRequest("account.loginName.exists");
        }
        if (patientMapper.selectByDocument(documentType, documentNo) != null) {
            throw BusinessException.badRequest("account.documentNo.exists");
        }
        PatientAccount account = new PatientAccount();
        account.setLoginName(loginName);
        account.setPasswordHash(PasswordHasher.hash(command.password()));
        account.setName(name);
        account.setPhone(phone);
        account.setEmail(email);
        account.setStatus(AccountStatus.ENABLED.name());
        try {
            accountMapper.insert(account);
        } catch (DuplicateKeyException duplicate) {
            // 并发注册同一姓名时由数据库唯一键兜底，避免返回 500
            throw BusinessException.badRequest("account.loginName.exists");
        }

        UserPreference preference = new UserPreference();
        preference.setPatientAccountId(account.getId());
        preference.setLanguage("zh-CN");
        preference.setTheme("light");
        preference.setFontSize("standard");
        preference.setElderlyMode(false);
        preferenceMapper.insert(preference);

        // 注册时登记的基础信息同步创建为首个实际就诊人档案，注册后可直接预约挂号。
        Patient patient = new Patient();
        patient.setPatientAccountId(account.getId());
        patient.setName(name);
        patient.setDocumentType(documentType);
        patient.setDocumentNo(documentNo);
        patient.setPhone(phone);
        patient.setGender(gender);
        patient.setBirthDate(birthDate);
        patient.setPatientNo(noGenerator.nextPatientNo());
        try {
            patientMapper.insert(patient);
        } catch (DuplicateKeyException duplicate) {
            throw BusinessException.badRequest("account.documentNo.exists");
        }

        businessLogService.log(BusinessObjectType.PATIENT_ACCOUNT, account.getId(), "REGISTER", null, "ENABLED",
                OperatorType.PATIENT, account.getId(), account.getName(), null, null, null, null,
                "accountName=" + loginName + ",documentType=" + documentType);
        businessLogService.log(BusinessObjectType.PATIENT, patient.getId(), "CREATE", null, "LINKED_TO_ACCOUNT",
                OperatorType.PATIENT, account.getId(), name, patient.getId(), null, null, null,
                "注册公众账号同步创建就诊人档案 " + patient.getPatientNo());

        String token = sessionService.issue(account.getId(), AuthPrincipal.CHANNEL_PUBLIC);
        return new PublicLoginVO(token, toAccountVO(account, preference));
    }

    @Transactional
    public PublicLoginVO login(PublicLoginCommand command) {
        if (command == null || isBlank(command.loginName()) || isBlank(command.password())) {
            throw BusinessException.badRequest("auth.public.invalidCredentials");
        }
        String identifier = command.loginName().trim();
        PatientAccount account = accountMapper.selectByLoginName(identifier);
        if (account == null) {
            // 兼容历史上登录名不是真实姓名的已注册账号：唯一姓名也能登录
            List<PatientAccount> byName = accountMapper.selectByName(identifier);
            if (byName != null && byName.size() == 1) {
                account = byName.get(0);
            }
        }
        if (account == null || !PasswordHasher.matches(command.password(), account.getPasswordHash())) {
            throw BusinessException.badRequest("auth.public.invalidCredentials");
        }
        if (!AccountStatus.ENABLED.name().equals(account.getStatus())) {
            throw BusinessException.badRequest("auth.account.disabled");
        }
        accountMapper.updateLastLogin(account.getId(), LocalDateTime.now());
        // P1-B：登录时惰性结算已过期预约的爽约事实（与定时任务幂等）。
        p1bAppService.settleDueNoShows();
        UserPreference preference = ensurePreference(account.getId());
        String token = sessionService.issue(account.getId(), AuthPrincipal.CHANNEL_PUBLIC);
        return new PublicLoginVO(token, toAccountVO(account, preference));
    }

    public void logout(String token) {
        sessionService.revoke(token);
    }

    public PublicAccountVO getProfile() {
        AuthPrincipal principal = AuthContext.requirePublic();
        PatientAccount account = requireAccount(principal.getId());
        return toAccountVO(account, ensurePreference(account.getId()));
    }

    @Transactional
    public PublicAccountVO updateProfile(UpdateProfileCommand command) {
        AuthPrincipal principal = AuthContext.requirePublic();
        PatientAccount account = requireAccount(principal.getId());
        if (command == null || isBlank(command.name())) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        validateEmailIfPresent(command.email());
        account.setName(command.name().trim());
        if (trimToNull(command.phone()) != null) {
            account.setPhone(command.phone().trim());
        }
        if (trimToNull(command.email()) != null) {
            account.setEmail(command.email().trim());
        }
        accountMapper.updateProfile(account);
        return toAccountVO(account, ensurePreference(account.getId()));
    }

    @Transactional
    public void changePassword(ChangePasswordCommand command) {
        AuthPrincipal principal = AuthContext.requirePublic();
        PatientAccount account = requireAccount(principal.getId());
        if (command == null || !PasswordHasher.matches(command.oldPassword(), account.getPasswordHash())) {
            throw BusinessException.badRequest("account.oldPassword.invalid");
        }
        if (command.newPassword() == null || command.newPassword().length() < 6) {
            throw BusinessException.badRequest("account.password.tooShort");
        }
        accountMapper.updatePassword(account.getId(), PasswordHasher.hash(command.newPassword()));
    }

    /**
     * 忘记密码（教学演示）：无需短信/邮箱验证，凭登录名直接设置新密码。
     * 仅启用状态的公众账号可重置；成功后该账号已有登录令牌全部失效。
     */
    @Transactional
    public void resetPassword(ForgotPasswordCommand command) {
        if (command == null || isBlank(command.loginName())) {
            throw BusinessException.badRequest("account.notFound");
        }
        if (command.newPassword() == null || command.newPassword().length() < 6) {
            throw BusinessException.badRequest("account.password.tooShort");
        }
        if (command.newPassword().length() > 64) {
            throw BusinessException.badRequest("account.password.tooLong");
        }
        String loginName = command.loginName().trim();
        PatientAccount account = accountMapper.selectByLoginName(loginName);
        if (account == null) {
            // 与登录保持一致：历史上以真实姓名作为登录名的账号也允许按姓名匹配（仅唯一时）
            List<PatientAccount> byName = accountMapper.selectByName(loginName);
            if (byName != null && byName.size() == 1) {
                account = byName.get(0);
            }
        }
        if (account == null) {
            throw BusinessException.badRequest("account.notFound");
        }
        if (!AccountStatus.ENABLED.name().equals(account.getStatus())) {
            throw BusinessException.badRequest("auth.account.disabled");
        }
        accountMapper.updatePassword(account.getId(), PasswordHasher.hash(command.newPassword()));
        sessionService.revokeAccountSessions(account.getId(), AuthPrincipal.CHANNEL_PUBLIC);
    }

    public PreferenceVO getPreference() {
        AuthPrincipal principal = AuthContext.requirePublic();
        return toPreferenceVO(ensurePreference(principal.getId()));
    }

    @Transactional
    public PreferenceVO updatePreference(UpdatePreferenceCommand command) {
        AuthPrincipal principal = AuthContext.requirePublic();
        if (command == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        String language = isBlank(command.language()) ? "zh-CN" : command.language().trim();
        String theme = isBlank(command.theme()) ? "light" : command.theme().trim();
        String fontSize = isBlank(command.fontSize()) ? "standard" : command.fontSize().trim();
        if (!LANGUAGES.contains(language)) {
            throw BusinessException.badRequest("preference.language.invalid");
        }
        if (!THEMES.contains(theme)) {
            throw BusinessException.badRequest("preference.theme.invalid");
        }
        if (!FONT_SIZES.contains(fontSize)) {
            throw BusinessException.badRequest("preference.fontSize.invalid");
        }
        UserPreference preference = new UserPreference();
        preference.setPatientAccountId(principal.getId());
        preference.setLanguage(language);
        preference.setTheme(theme);
        preference.setFontSize(fontSize);
        preference.setElderlyMode(Boolean.TRUE.equals(command.elderlyMode()));
        if (preferenceMapper.selectByAccountId(principal.getId()) == null) {
            preferenceMapper.insert(preference);
        } else {
            preferenceMapper.update(preference);
        }
        return toPreferenceVO(preference);
    }

    private UserPreference ensurePreference(Long accountId) {
        UserPreference preference = preferenceMapper.selectByAccountId(accountId);
        if (preference == null) {
            preference = new UserPreference();
            preference.setPatientAccountId(accountId);
            preference.setLanguage("zh-CN");
            preference.setTheme("light");
            preference.setFontSize("standard");
            preference.setElderlyMode(false);
            preferenceMapper.insert(preference);
        }
        return preference;
    }

    private PatientAccount requireAccount(Long id) {
        PatientAccount account = accountMapper.selectById(id);
        if (account == null) {
            throw BusinessException.unauthorized("auth.token.invalid");
        }
        return account;
    }

    private static PublicAccountVO toAccountVO(PatientAccount account, UserPreference preference) {
        return new PublicAccountVO(account.getId(), account.getLoginName(), account.getName(),
                MaskUtils.maskPhone(account.getPhone()), MaskUtils.maskEmail(account.getEmail()),
                account.getStatus(), toPreferenceVO(preference));
    }

    private static PreferenceVO toPreferenceVO(UserPreference p) {
        return new PreferenceVO(p.getLanguage(), p.getTheme(), p.getFontSize(),
                p.getElderlyMode() != null && p.getElderlyMode());
    }

    private static void validateEmailIfPresent(String email) {
        if (email != null && !email.isBlank() && !email.trim().matches(EMAIL_PATTERN)) {
            throw BusinessException.badRequest("settlement.email.invalid");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
