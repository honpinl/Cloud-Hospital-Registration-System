package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.auth.AuthSessionService;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.AccountStatus;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.domain.PatientAccount;
import com.neusoft.his.domain.UserPreference;
import com.neusoft.his.dto.ChangePasswordCommand;
import com.neusoft.his.dto.PublicLoginCommand;
import com.neusoft.his.dto.PublicRegisterCommand;
import com.neusoft.his.dto.UpdatePreferenceCommand;
import com.neusoft.his.dto.UpdateProfileCommand;
import com.neusoft.his.mapper.PatientAccountMapper;
import com.neusoft.his.mapper.UserPreferenceMapper;
import com.neusoft.his.support.MaskUtils;
import com.neusoft.his.support.PasswordHasher;
import com.neusoft.his.vo.PreferenceVO;
import com.neusoft.his.vo.PublicAccountVO;
import com.neusoft.his.vo.PublicLoginVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.regex.Pattern;

/** 公众账号注册、登录、资料、密码与展示偏好（FR-26）。公众账号与员工账号体系完全隔离。 */
@Service
public class PatientAccountAppService {

    private static final Set<String> LANGUAGES = Set.of("zh-CN", "en-US");
    private static final Set<String> THEMES = Set.of("light", "dark");
    private static final Set<String> FONT_SIZES = Set.of("standard", "large", "extra_large");
    private static final Pattern LOGIN_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.@-]{3,50}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+\\-\\s]{5,20}$");
    private static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private final PatientAccountMapper accountMapper;
    private final UserPreferenceMapper preferenceMapper;
    private final AuthSessionService sessionService;
    private final BusinessLogService businessLogService;
    private final P1bAppService p1bAppService;

    public PatientAccountAppService(PatientAccountMapper accountMapper, UserPreferenceMapper preferenceMapper,
                                    AuthSessionService sessionService, BusinessLogService businessLogService, P1bAppService p1bAppService) {
        this.accountMapper = accountMapper;
        this.preferenceMapper = preferenceMapper;
        this.sessionService = sessionService;
        this.businessLogService = businessLogService;
        this.p1bAppService = p1bAppService;
    }

    @Transactional
    public PublicLoginVO register(PublicRegisterCommand command) {
        if (command == null || isBlank(command.loginName())) {
            throw BusinessException.badRequest("account.loginName.required");
        }
        String loginName = command.loginName().trim();
        if (!LOGIN_NAME_PATTERN.matcher(loginName).matches()) {
            throw BusinessException.badRequest("account.loginName.invalid");
        }
        if (isBlank(command.name())) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        String name = command.name().trim();
        if (name.length() > 60) {
            throw BusinessException.badRequest("account.name.tooLong");
        }
        if (command.password() == null || command.password().length() < 6) {
            throw BusinessException.badRequest("account.password.tooShort");
        }
        if (command.password().length() > 64) {
            throw BusinessException.badRequest("account.password.tooLong");
        }
        String phone = trimToNull(command.phone());
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            throw BusinessException.badRequest("account.phone.invalid");
        }
        String email = trimToNull(command.email());
        if (email != null && email.length() > 100) {
            throw BusinessException.badRequest("account.email.tooLong");
        }
        validateEmailIfPresent(email);
        if (accountMapper.selectByLoginName(loginName) != null) {
            throw BusinessException.badRequest("account.loginName.exists");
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
            // 并发注册同一登录名时由数据库唯一键兜底，避免返回 500
            throw BusinessException.badRequest("account.loginName.exists");
        }

        UserPreference preference = new UserPreference();
        preference.setPatientAccountId(account.getId());
        preference.setLanguage("zh-CN");
        preference.setTheme("light");
        preference.setFontSize("standard");
        preference.setElderlyMode(false);
        preferenceMapper.insert(preference);

        businessLogService.log(BusinessObjectType.PATIENT_ACCOUNT, account.getId(), "REGISTER", null, "ENABLED",
                OperatorType.PATIENT, account.getId(), account.getName(), null, null, null, null,
                "loginName=" + loginName);

        String token = sessionService.issue(account.getId(), AuthPrincipal.CHANNEL_PUBLIC);
        return new PublicLoginVO(token, toAccountVO(account, preference));
    }

    @Transactional
    public PublicLoginVO login(PublicLoginCommand command) {
        if (command == null || isBlank(command.loginName()) || isBlank(command.password())) {
            throw BusinessException.badRequest("auth.public.invalidCredentials");
        }
        PatientAccount account = accountMapper.selectByLoginName(command.loginName().trim());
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
