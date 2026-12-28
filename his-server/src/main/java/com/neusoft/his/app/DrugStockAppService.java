package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.StockFlowType;
import com.neusoft.his.domain.Drug;
import com.neusoft.his.domain.StockFlow;
import com.neusoft.his.dto.DrugCatalogCommand;
import com.neusoft.his.dto.StockAdjustCommand;
import com.neusoft.his.dto.StockInboundCommand;
import com.neusoft.his.mapper.DrugMapper;
import com.neusoft.his.mapper.StockFlowMapper;
import com.neusoft.his.vo.DrugVO;
import com.neusoft.his.vo.StockFlowVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 药库与库存应用服务（张鹏飞主责，FR-33 / AP-01）：
 *  - 药品目录查询；AP-01 已确认归药房管理员，新增/改价/启停仅 PHARMACIST 可写，只改目录不改库存与历史价格快照；
 *  - 入库：数量为正整数、原因必填；库存增加并写 INBOUND 流水与审计日志；
 *  - 库存调整：数量为非零整数（盘盈为正、盘亏为负）、原因必填；调整后库存不得为负，拒绝整笔调整；
 *  - 库存流水只追加、可追溯：INBOUND / DISPENSE_OUT / RETURN_IN / ADJUST_INCREASE / ADJUST_DECREASE；
 *  - 所有库存变更使用行锁 + CAS 更新 + 流水同事务，after_quantity = before_quantity + quantity_change。
 */
@Service
public class DrugStockAppService {

    private static final int MAX_QUANTITY = 99999;
    private static final int MAX_REASON_LENGTH = 200;
    private static final int MAX_KEYWORD_LENGTH = 50;
    private static final int DEFAULT_FLOW_LIMIT = 200;
    private static final int MAX_FLOW_LIMIT = 500;

    private final DrugMapper drugMapper;
    private final StockFlowMapper stockFlowMapper;
    private final BusinessLogService businessLogService;

    public DrugStockAppService(DrugMapper drugMapper, StockFlowMapper stockFlowMapper,
                               BusinessLogService businessLogService) {
        this.drugMapper = drugMapper;
        this.stockFlowMapper = stockFlowMapper;
        this.businessLogService = businessLogService;
    }

    // ====================== 查询 ======================

    @Transactional(readOnly = true)
    public List<DrugVO> listDrugs(String keyword) {
        AuthContext.requireStaff();
        String kw = normalizeKeyword(keyword);
        return drugMapper.listVo(kw);
    }

    @Transactional(readOnly = true)
    public List<StockFlowVO> listFlows(Long drugId, String flowType, String keyword, Integer limit) {
        AuthContext.requireStaff();
        if (drugId != null && drugMapper.selectById(drugId) == null) {
            throw BusinessException.badRequest("pharmacy.drug.notFound");
        }
        String normalizedType = normalizeFlowType(flowType);
        String kw = normalizeKeyword(keyword);
        int safeLimit = limit == null ? DEFAULT_FLOW_LIMIT : Math.max(1, Math.min(limit, MAX_FLOW_LIMIT));
        return stockFlowMapper.listVo(drugId, normalizedType, kw, safeLimit);
    }

    // ====================== 药品目录维护（AP-01 已确认归 PHARMACIST） ======================

    @Transactional
    public DrugVO createDrug(DrugCatalogCommand command) {
        AuthPrincipal operator = requireCatalogOperator();
        DrugCatalogCommand cmd = command == null ? new DrugCatalogCommand(null, null, null, null, null, null, null) : command;
        String code = requiredField(cmd.drugCode(), 30, "pharmacy.catalog.codeRequired", "pharmacy.catalog.codeTooLong");
        String nameZh = requiredField(cmd.nameZh(), 100, "pharmacy.catalog.nameZhRequired", "pharmacy.catalog.nameZhTooLong");
        String nameEn = optionalField(cmd.nameEn(), 150, "pharmacy.catalog.nameEnTooLong", nameZh);
        String spec = requiredField(cmd.spec(), 80, "pharmacy.catalog.specRequired", "pharmacy.catalog.specTooLong");
        String unit = requiredField(cmd.unit(), 20, "pharmacy.catalog.unitRequired", "pharmacy.catalog.unitTooLong");
        BigDecimal price = validPrice(cmd.unitPrice());
        if (drugMapper.selectByCode(code) != null) {
            throw BusinessException.badRequest("pharmacy.catalog.codeDuplicate", code);
        }
        Drug drug = new Drug();
        drug.setDrugCode(code);
        drug.setNameZh(nameZh);
        drug.setNameEn(nameEn);
        drug.setSpec(spec);
        drug.setUnit(unit);
        drug.setUnitPrice(price);
        drug.setStockQuantity(0);
        drug.setEnabled(Boolean.TRUE.equals(cmd.enabled()) || cmd.enabled() == null);
        drugMapper.insert(drug);
        businessLogService.log(BusinessObjectType.DRUG, drug.getId(), "DRUG_CREATE",
                null, drug.getEnabled() ? "ENABLED" : "DISABLED", OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), null, null, null, null,
                drug.getDrugCode() + " · " + drug.getNameZh() + " · ¥" + price.toPlainString()
                        + "；初始库存 0，不改动库存流水");
        return drugMapper.findVoById(drug.getId());
    }

    @Transactional
    public DrugVO updateDrug(Long drugId, DrugCatalogCommand command) {
        AuthPrincipal operator = requireCatalogOperator();
        DrugCatalogCommand cmd = command == null ? new DrugCatalogCommand(null, null, null, null, null, null, null) : command;
        if (cmd.drugCode() != null && !cmd.drugCode().trim().isEmpty()) {
            throw BusinessException.badRequest("pharmacy.catalog.codeImmutable");
        }
        Drug drug = drugMapper.selectByIdForUpdate(drugId);
        if (drug == null) {
            throw BusinessException.badRequest("pharmacy.drug.notFound");
        }
        String nameZh = requiredField(cmd.nameZh(), 100, "pharmacy.catalog.nameZhRequired", "pharmacy.catalog.nameZhTooLong");
        String nameEn = optionalField(cmd.nameEn(), 150, "pharmacy.catalog.nameEnTooLong", nameZh);
        String spec = requiredField(cmd.spec(), 80, "pharmacy.catalog.specRequired", "pharmacy.catalog.specTooLong");
        String unit = requiredField(cmd.unit(), 20, "pharmacy.catalog.unitRequired", "pharmacy.catalog.unitTooLong");
        BigDecimal price = validPrice(cmd.unitPrice());
        boolean beforeEnabled = Boolean.TRUE.equals(drug.getEnabled());
        boolean afterEnabled = cmd.enabled() == null ? beforeEnabled : Boolean.TRUE.equals(cmd.enabled());
        if (beforeEnabled && !afterEnabled && drug.getStockQuantity() != null && drug.getStockQuantity() > 0) {
            throw BusinessException.badRequest("pharmacy.catalog.disableWithStock", drug.getStockQuantity());
        }
        String before = drug.getNameZh() + " / " + drug.getSpec() + " / " + drug.getUnit() + " / ¥" + drug.getUnitPrice().toPlainString()
                + (beforeEnabled ? " / 启用" : " / 停用");

        drug.setNameZh(nameZh);
        drug.setNameEn(nameEn);
        drug.setSpec(spec);
        drug.setUnit(unit);
        drug.setUnitPrice(price);
        drug.setEnabled(afterEnabled);
        drugMapper.updateCatalog(drug);

        String action = beforeEnabled && !afterEnabled ? "DRUG_DISABLE"
                : !beforeEnabled && afterEnabled ? "DRUG_ENABLE" : "DRUG_UPDATE";
        String after = nameZh + " / " + spec + " / " + unit + " / ¥" + price.toPlainString()
                + (afterEnabled ? " / 启用" : " / 停用");
        businessLogService.log(BusinessObjectType.DRUG, drugId, action,
                beforeEnabled ? "ENABLED" : "DISABLED", afterEnabled ? "ENABLED" : "DISABLED",
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, null, null,
                drug.getDrugCode() + " 目录修改：" + before + " → " + after + "；仅改目录，不改库存与历史价格快照");
        return drugMapper.findVoById(drugId);
    }

    private AuthPrincipal requireCatalogOperator() {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (!operator.hasRole(RoleCode.PHARMACIST)) {
            throw BusinessException.badRequest("pharmacy.catalog.forbidden");
        }
        return operator;
    }

    private String requiredField(String raw, int maxLen, String requiredKey, String tooLongKey) {
        String value = raw == null ? null : raw.trim();
        if (value == null || value.isEmpty()) {
            throw BusinessException.badRequest(requiredKey);
        }
        if (value.length() > maxLen) {
            throw BusinessException.badRequest(tooLongKey, maxLen);
        }
        return value;
    }

    private String optionalField(String raw, int maxLen, String tooLongKey, String fallback) {
        String value = raw == null ? "" : raw.trim();
        if (value.length() > maxLen) {
            throw BusinessException.badRequest(tooLongKey, maxLen);
        }
        return value.isEmpty() ? fallback : value;
    }

    private BigDecimal validPrice(BigDecimal price) {
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw BusinessException.badRequest("pharmacy.catalog.priceInvalid");
        }
        if (price.scale() > 2) {
            throw BusinessException.badRequest("pharmacy.catalog.priceScaleInvalid");
        }
        try {
            BigDecimal normalized = price.setScale(2, java.math.RoundingMode.UNNECESSARY);
            if (normalized.compareTo(new BigDecimal("99999999.99")) > 0) {
                throw BusinessException.badRequest("pharmacy.catalog.priceInvalid");
            }
            return normalized;
        } catch (ArithmeticException e) {
            throw BusinessException.badRequest("pharmacy.catalog.priceScaleInvalid");
        }
    }

    // ====================== 入库（FR-33） ======================

    @Transactional
    public DrugVO inbound(Long drugId, StockInboundCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        Integer quantity = exactInt(command == null ? null : command.quantity());
        if (quantity == null || quantity <= 0 || quantity > MAX_QUANTITY) {
            throw BusinessException.badRequest("pharmacy.stock.quantityInvalid");
        }
        String reason = requireReason(command == null ? null : command.reason(), "pharmacy.stock.inboundReasonRequired");

        LocalDateTime now = LocalDateTime.now();
        Drug drug = drugMapper.selectByIdForUpdate(drugId);
        if (drug == null) {
            throw BusinessException.badRequest("pharmacy.drug.notFound");
        }
        int before = drug.getStockQuantity() == null ? 0 : drug.getStockQuantity();
        drug.increase(quantity);
        int after = drug.getStockQuantity();
        int rows = drugMapper.compareAndSetStock(drugId, after, before);
        if (rows != 1) {
            throw BusinessException.conflict("pharmacy.stock.concurrent");
        }
        StockFlow flow = insertFlow(drug, StockFlowType.INBOUND, quantity, before, after,
                "DRUG", drugId, operator.getId(), now, reason);

        businessLogService.log(BusinessObjectType.DRUG, drugId, "STOCK_INBOUND",
                String.valueOf(before), String.valueOf(after), OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), null, null, null, reason,
                drug.getNameZh() + " 入库 +" + quantity + " " + drug.getUnit()
                        + "；库存 " + before + " → " + after + "；流水 ID " + flow.getId());
        return drugMapper.findVoById(drugId);
    }

    // ====================== 库存调整（FR-33） ======================

    @Transactional
    public DrugVO adjust(Long drugId, StockAdjustCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        Integer delta = exactInt(command == null ? null : command.signedQuantityChange());
        if (delta == null || delta == 0 || Math.abs(delta) > MAX_QUANTITY) {
            throw BusinessException.badRequest("pharmacy.stock.deltaInvalid");
        }
        String reason = requireReason(command == null ? null : command.reason(), "pharmacy.stock.adjustReasonRequired");

        LocalDateTime now = LocalDateTime.now();
        Drug drug = drugMapper.selectByIdForUpdate(drugId);
        if (drug == null) {
            throw BusinessException.badRequest("pharmacy.drug.notFound");
        }
        int before = drug.getStockQuantity() == null ? 0 : drug.getStockQuantity();
        int target = before + delta;
        drug.adjustTo(target); // 调整后库存不得为负，拒绝整笔调整
        int after = drug.getStockQuantity();
        int rows = drugMapper.compareAndSetStock(drugId, after, before);
        if (rows != 1) {
            throw BusinessException.conflict("pharmacy.stock.concurrent");
        }
        StockFlowType type = delta > 0 ? StockFlowType.ADJUST_INCREASE : StockFlowType.ADJUST_DECREASE;
        StockFlow flow = insertFlow(drug, type, delta, before, after, "DRUG", drugId, operator.getId(), now, reason);

        businessLogService.log(BusinessObjectType.DRUG, drugId,
                delta > 0 ? "STOCK_ADJUST_INCREASE" : "STOCK_ADJUST_DECREASE",
                String.valueOf(before), String.valueOf(after), OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), null, null, null, reason,
                drug.getNameZh() + " 库存调整 " + (delta > 0 ? "+" : "") + delta + " " + drug.getUnit()
                        + "；库存 " + before + " → " + after + "；流水 ID " + flow.getId());
        return drugMapper.findVoById(drugId);
    }

    // ====================== 内部辅助 ======================

    private StockFlow insertFlow(Drug drug, StockFlowType type, int change, int before, int after,
                                 String businessType, Long businessId, Long operatorId, LocalDateTime now, String remark) {
        StockFlow flow = new StockFlow();
        flow.setDrugId(drug.getId());
        flow.setFlowType(type);
        flow.setQuantityChange(change);
        flow.setBeforeQuantity(before);
        flow.setAfterQuantity(after);
        flow.setBusinessType(businessType);
        flow.setBusinessId(businessId);
        flow.setOperatorId(operatorId);
        flow.setOccurredAt(now);
        flow.setRemark(remark);
        stockFlowMapper.insert(flow);
        return flow;
    }

    /** 严格整数校验：1.5、1e20 等非整数/超范围值返回 null（Jackson 默认会把 1.5 静默截断为 Integer 1，故 DTO 用 BigDecimal 接收）。 */
    private Integer exactInt(BigDecimal value) {
        if (value == null) {
            return null;
        }
        try {
            return value.intValueExact();
        } catch (ArithmeticException e) {
            return null;
        }
    }

    private String requireReason(String raw, String requiredKey) {
        String reason = raw == null ? null : raw.trim();
        if (reason == null || reason.isEmpty()) {
            throw BusinessException.badRequest(requiredKey);
        }
        if (reason.length() > MAX_REASON_LENGTH) {
            throw BusinessException.badRequest("pharmacy.stock.reasonTooLong");
        }
        return reason;
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String kw = keyword.trim();
        if (kw.isEmpty()) {
            return null;
        }
        if (kw.length() > MAX_KEYWORD_LENGTH) {
            throw BusinessException.badRequest("pharmacy.keyword.tooLong");
        }
        return kw;
    }

    private String normalizeFlowType(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return StockFlowType.valueOf(raw.trim().toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("pharmacy.flow.typeInvalid", raw.trim());
        }
    }
}
