package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.TechOrderType;
import com.neusoft.his.domain.Department;
import com.neusoft.his.domain.TechItem;
import com.neusoft.his.mapper.DepartmentMapper;
import com.neusoft.his.mapper.TechItemMapper;
import com.neusoft.his.vo.TechItemVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.math.BigDecimal;

/**
 * 医技项目字典查询、种子校验与 P1-B 教学候选目录维护（FR-01/05/30/31/28）。
 * 普通医生/医技角色仅可查询启用字典；目录新增/修改/启停写接口仅 ROOT 可用（AP-02 尚未正式确认）。
 */
@Service
public class TechItemAppService {

    private final TechItemMapper techItemMapper;
    private final DepartmentMapper departmentMapper;
    private final BusinessLogService businessLogService;

    public TechItemAppService(TechItemMapper techItemMapper, DepartmentMapper departmentMapper, BusinessLogService businessLogService) {
        this.techItemMapper = techItemMapper;
        this.departmentMapper = departmentMapper;
        this.businessLogService = businessLogService;
    }

    /** P1-B教学候选：FR-28医技项目目录维护仅ROOT可用；药品目录不在此接口授权。 */
    public record TechItemAdminCommand(String itemCode, String techType, Long departmentId, String nameZh,
                                       String nameEn, BigDecimal unitPrice, Boolean enabled) {}

    private AuthPrincipal requireRoot() {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (operator.getRoleCode() != RoleCode.ROOT) throw BusinessException.forbidden("tech.item.admin.forbidden");
        return operator;
    }

    public List<TechItemVO> listAllForAdmin() {
        requireRoot();
        return techItemMapper.listAllVoForAdmin();
    }

    private TechItem validateAdminCommand(Long id, TechItemAdminCommand cmd) {
        if (cmd == null) throw BusinessException.badRequest("generic.badRequest");
        TechItem item = new TechItem();
        item.setId(id);
        String code = cmd.itemCode() == null ? "" : cmd.itemCode().trim().toUpperCase();
        String type = cmd.techType() == null ? "" : cmd.techType().trim().toUpperCase();
        TechOrderType orderType;
        try { orderType = TechOrderType.valueOf(type); } catch (Exception e) { throw BusinessException.badRequest("tech.item.type_required"); }
        item.setTechType(orderType);
        item.setItemCode(code);
        item.setDepartmentId(cmd.departmentId());
        item.setNameZh(cmd.nameZh() == null ? null : cmd.nameZh().trim());
        item.setNameEn(cmd.nameEn() == null ? null : cmd.nameEn().trim());
        item.setUnitPrice(cmd.unitPrice());
        item.setEnabled(cmd.enabled() == null || cmd.enabled());
        item.validate();
        String prefix = orderType == TechOrderType.CHECK ? "CHECK-" : orderType == TechOrderType.LAB ? "LAB-" : "TREAT-";
        if (!code.startsWith(prefix)) throw BusinessException.badRequest("tech.item.codeTypeMismatch", prefix);
        Department department = departmentMapper.selectById(cmd.departmentId());
        String expectedDeptType = orderType == TechOrderType.TREATMENT ? "TREAT" : orderType.name();
        if (department == null || !Boolean.TRUE.equals(department.getEnabled()) || !expectedDeptType.equals(department.getDeptType())) {
            throw BusinessException.badRequest("tech.item.admin.departmentMismatch");
        }
        for (TechItem existing : techItemMapper.findAll()) {
            if (id != null && id.equals(existing.getId())) continue;
            if (existing.getItemCode().equalsIgnoreCase(code)) throw BusinessException.conflict("tech.item.admin.codeExists", code);
        }
        return item;
    }

    @Transactional
    public TechItemVO createForAdmin(TechItemAdminCommand cmd) {
        AuthPrincipal operator = requireRoot();
        TechItem item = validateAdminCommand(null, cmd);
        techItemMapper.insert(item);
        businessLogService.log(BusinessObjectType.TECH_ITEM, item.getId(), "CREATE", null, item.isEnabled() ? "ENABLED" : "DISABLED",
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, item.getUnitPrice(), null,
                "FR-28 admin create; code=" + item.getItemCode() + ",type=" + item.getTechType() + ",department=" + item.getDepartmentId());
        return findVo(item.getId());
    }

    @Transactional
    public TechItemVO updateForAdmin(Long id, TechItemAdminCommand cmd) {
        AuthPrincipal operator = requireRoot();
        TechItem existing = techItemMapper.findAll().stream().filter(i -> i.getId().equals(id)).findFirst().orElseThrow(() -> BusinessException.badRequest("tech.item.not_found", id));
        TechItem item = validateAdminCommand(id, cmd);
        techItemMapper.updateCatalog(item);
        String before = existing.isEnabled() ? "ENABLED" : "DISABLED";
        String after = item.isEnabled() ? "ENABLED" : "DISABLED";
        businessLogService.log(BusinessObjectType.TECH_ITEM, id, "UPDATE", before, after,
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, item.getUnitPrice(), null,
                "FR-28 admin update; code=" + existing.getItemCode() + "->" + item.getItemCode() + ",price=" + existing.getUnitPrice() + "->" + item.getUnitPrice() + ",name=" + existing.getNameZh() + "->" + item.getNameZh() + ",enabled=" + before + "->" + after);
        return findVo(id);
    }

    private TechItemVO findVo(Long id) {
        return techItemMapper.listAllVoForAdmin().stream().filter(v -> v.getId().equals(id)).findFirst().orElseThrow();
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
