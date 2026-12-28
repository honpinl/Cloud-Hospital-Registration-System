package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.TechOrderType;
import com.neusoft.his.domain.TechItem;
import com.neusoft.his.mapper.TechItemMapper;
import com.neusoft.his.vo.TechItemVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 医技项目字典查询与种子校验（FR-01/05/30/31 依赖）。
 * 完整维护界面 FR-28 属 P1-B，且医技价格/目录维护权限 AP-02 未确认，本期不提供任何写入口。
 */
@Service
public class TechItemAppService {

    private final TechItemMapper techItemMapper;

    public TechItemAppService(TechItemMapper techItemMapper) {
        this.techItemMapper = techItemMapper;
    }

    @Transactional(readOnly = true)
    public List<TechItemVO> listEnabled(TechOrderType techType, String keyword) {
        requireDictionaryReader(AuthContext.requireStaff());
        String keywordTrimmed = keyword == null ? null : keyword.trim();
        if (keywordTrimmed != null && keywordTrimmed.length() > 50) {
            throw BusinessException.badRequest("tech.item.keyword_too_long");
        }
        if (keywordTrimmed != null && keywordTrimmed.isEmpty()) {
            keywordTrimmed = null;
        }
        return techItemMapper.listEnabledVo(techType == null ? null : techType.name(), keywordTrimmed);
    }

    /** 字典字段校验基线：校验库中全部 TechItem（含停用项）字段合法性。 */
    @Transactional(readOnly = true)
    public int validateCatalog() {
        List<TechItem> items = techItemMapper.findAll();
        for (TechItem item : items) {
            item.validate();
        }
        return items.size();
    }

    private void requireDictionaryReader(AuthPrincipal operator) {
        if (operator == null || operator.getRoleCode() == null) {
            throw BusinessException.unauthorized("auth.staff.required");
        }
        RoleCode role = operator.getRoleCode();
        if (role != RoleCode.ROOT && role != RoleCode.OUTPATIENT_DOCTOR && role != RoleCode.CHECK_DOCTOR
                && role != RoleCode.LAB_DOCTOR && role != RoleCode.TREATMENT_DOCTOR) {
            throw BusinessException.forbidden("tech.item.forbidden");
        }
    }
}
