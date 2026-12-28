package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.common.enums.TechOrderStatus;
import com.neusoft.his.common.enums.TechOrderType;
import com.neusoft.his.domain.BusinessLog;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.Settlement;
import com.neusoft.his.domain.TechItem;
import com.neusoft.his.domain.TechOrder;
import com.neusoft.his.domain.TechOrderItem;
import com.neusoft.his.dto.CompleteTechOrderCommand;
import com.neusoft.his.dto.CreateSettlementCommand;
import com.neusoft.his.dto.CreateTechOrdersCommand;
import com.neusoft.his.dto.SaveTechResultDraftCommand;
import com.neusoft.his.dto.VoidTechOrderCommand;
import com.neusoft.his.handler.TechOrderHandler;
import com.neusoft.his.mapper.BusinessLogMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.TechItemMapper;
import com.neusoft.his.mapper.TechOrderItemMapper;
import com.neusoft.his.mapper.TechOrderMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.BusinessLogVO;
import com.neusoft.his.vo.TechOrderItemVO;
import com.neusoft.his.vo.TechOrderVO;
import com.neusoft.his.vo.TechRefundEligibilityVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 医技域应用服务（李陈继主责）：
 *  - FR-30 开立医技申请（与范天辰医生工作台交接）及生成待收费单/收费明细
 *  - 作废未缴费申请（同步关闭待收费单 CANCELLED）
 *  - BR-07 记录实际开始执行事实 startedAt/startedBy
 *  - FR-31 保存结果草稿（不改变状态、不向门诊医生展示）与提交正式结果（完成只读）
 *  - 三类医技角色本科室/本类型隔离、草稿与正式结果隔离
 *  - 向收费员提供退费资格只读校验（退费/收费主流程仍由 SettlementAppService 承担）
 *
 * 收费联动：SettlementAppService.pay 调用 TechOrder.markPaid；退费调用 TechOrder.markRefunded(operatorId, reason, now)。
 */
@Service
public class TechOrderAppService {

    private static final String VIEW_PENDING = "pending";
    private static final String VIEW_COMPLETED = "completed";
    private static final int MAX_ORDERS_PER_COMMAND = 20;
    private static final int MAX_ITEMS_PER_ORDER = 20;
    private static final int MAX_LOG_PAGE = 200;

    private final TechItemMapper techItemMapper;
    private final TechOrderMapper techOrderMapper;
    private final TechOrderItemMapper techOrderItemMapper;
    private final RegistrationMapper registrationMapper;
    private final BusinessLogMapper businessLogMapper;
    private final BusinessLogService businessLogService;
    private final SettlementAppService settlementAppService;
    private final NoGenerator noGenerator;
    private final Map<TechOrderType, TechOrderHandler> handlers = new EnumMap<>(TechOrderType.class);

    public TechOrderAppService(TechItemMapper techItemMapper,
                               TechOrderMapper techOrderMapper,
                               TechOrderItemMapper techOrderItemMapper,
                               RegistrationMapper registrationMapper,
                               BusinessLogMapper businessLogMapper,
                               BusinessLogService businessLogService,
                               SettlementAppService settlementAppService,
                               NoGenerator noGenerator,
                               List<TechOrderHandler> handlerList) {
        this.techItemMapper = techItemMapper;
        this.techOrderMapper = techOrderMapper;
        this.techOrderItemMapper = techOrderItemMapper;
        this.registrationMapper = registrationMapper;
        this.businessLogMapper = businessLogMapper;
        this.businessLogService = businessLogService;
        this.settlementAppService = settlementAppService;
        this.noGenerator = noGenerator;
        if (handlerList != null) {
            for (TechOrderHandler handler : handlerList) {
                handlers.put(handler.supportedType(), handler);
            }
        }
        for (TechOrderType type : TechOrderType.values()) {
            if (!handlers.containsKey(type)) {
                throw new IllegalStateException("Missing TechOrderHandler for type " + type);
            }
        }
    }

    // ====================== 开立申请（FR-30 / BR-18） ======================

    @Transactional
    public List<TechOrderVO> createOrders(CreateTechOrdersCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        requireDoctor(operator);
        if (command == null || command.getRegistrationId() == null) {
            throw BusinessException.badRequest("tech.order.registration_required");
        }
        if (command.getOrders() == null || command.getOrders().isEmpty()) {
            throw BusinessException.badRequest("tech.order.items_required");
        }
        if (command.getOrders().size() > MAX_ORDERS_PER_COMMAND) {
            throw BusinessException.badRequest("tech.order.too_many", MAX_ORDERS_PER_COMMAND);
        }
        Registration registration = requireTreatingRegistration(operator, command.getRegistrationId());
        LocalDateTime now = LocalDateTime.now();

        List<TechOrder> ordersToInsert = new ArrayList<>();
        List<List<TechOrderItem>> itemsToInsert = new ArrayList<>();

        // 先完成全部项目校验与构造，再落库；任一项失败整笔事务回滚，不残留半张申请或待收费单。
        for (CreateTechOrdersCommand.OrderLine line : command.getOrders()) {
            if (line == null) {
                throw BusinessException.badRequest("tech.order.line_required");
            }
            if (line.getTechType() == null) {
                throw BusinessException.badRequest("tech.order.type_required");
            }
            if (line.getPaymentMethod() == null) {
                throw BusinessException.badRequest("tech.order.payment_method_required");
            }
            // P0 支付口径统一：医保卡仅保留预留枚举，不作为可选/可受理支付方式。
            if (!line.getPaymentMethod().isAvailableNow()) {
                throw BusinessException.badRequest("settlement.paymentMethod.invalid");
            }
            if (line.getItems() == null || line.getItems().isEmpty()) {
                throw BusinessException.badRequest("tech.order.items_required");
            }
            if (line.getItems().size() > MAX_ITEMS_PER_ORDER) {
                throw BusinessException.badRequest("tech.order.too_many_items", MAX_ITEMS_PER_ORDER);
            }
            Map<Long, Integer> quantityByItem = validateItemLines(line);
            List<TechItem> items = techItemMapper.findByIds(quantityByItem.keySet());
            Map<Long, TechItem> itemById = new LinkedHashMap<>();
            for (TechItem item : items) {
                itemById.put(item.getId(), item);
            }
            Long executingDepartmentId = null;
            BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            List<TechOrderItem> orderItems = new ArrayList<>();
            for (Map.Entry<Long, Integer> entry : quantityByItem.entrySet()) {
                TechItem item = itemById.get(entry.getKey());
                if (item == null) {
                    throw BusinessException.badRequest("tech.item.not_found", entry.getKey());
                }
                if (!item.isEnabled()) {
                    throw BusinessException.badRequest("tech.item.disabled", item.getNameZh());
                }
                if (item.getTechType() != line.getTechType()) {
                    throw BusinessException.badRequest("tech.item.type_mismatch", item.getNameZh(), line.getTechType());
                }
                if (item.getDepartmentId() == null) {
                    throw BusinessException.badRequest("tech.item.department_missing", item.getItemCode());
                }
                if (executingDepartmentId == null) {
                    executingDepartmentId = item.getDepartmentId();
                } else if (!executingDepartmentId.equals(item.getDepartmentId())) {
                    throw BusinessException.badRequest("tech.order.mixed_departments");
                }
                int quantity = entry.getValue();
                BigDecimal amount = item.getUnitPrice().multiply(BigDecimal.valueOf(quantity))
                        .setScale(2, RoundingMode.HALF_UP);
                totalAmount = totalAmount.add(amount);
                TechOrderItem orderItem = new TechOrderItem();
                orderItem.setTechItemId(item.getId());
                orderItem.setItemNameSnapshot(item.getNameZh());
                orderItem.setUnitPriceSnapshot(item.getUnitPrice());
                orderItem.setQuantity(quantity);
                orderItem.setAmount(amount);
                orderItem.setCreatedAt(now);
                orderItems.add(orderItem);
            }

            TechOrder order = new TechOrder();
            order.setOrderNo(noGenerator.nextTechOrderNo());
            order.setRegistrationId(registration.getId());
            order.setPrescribingDoctorId(operator.getId());
            order.setExecutingDepartmentId(executingDepartmentId);
            order.setTechType(line.getTechType());
            order.setStatus(TechOrderStatus.WAIT_PAY);
            order.setTotalAmount(totalAmount);
            order.setSelectedPaymentMethod(line.getPaymentMethod());
            order.setSelectedBy(operator.getId());
            order.setSelectedAt(now);
            order.setCreatedAt(now);
            order.setUpdatedAt(now);
            ordersToInsert.add(order);
            itemsToInsert.add(orderItems);
        }

        List<TechOrderVO> created = new ArrayList<>();
        for (int i = 0; i < ordersToInsert.size(); i++) {
            TechOrder order = ordersToInsert.get(i);
            List<TechOrderItem> items = itemsToInsert.get(i);
            techOrderMapper.insert(order);
            for (TechOrderItem item : items) {
                item.setTechOrderId(order.getId());
            }
            techOrderItemMapper.batchInsert(items);
            Settlement settlement = createPendingSettlement(order, items, operator);
            String settlementNo = settlement.getSettlementNo();
            businessLogService.log(BusinessObjectType.TECH_ORDER, order.getId(), "CREATE_TECH_ORDER",
                    null, TechOrderStatus.WAIT_PAY.name(), OperatorType.STAFF, operator.getId(),
                    operator.getDisplayName(), registration.getPatientId(), registration.getId(),
                    order.getTotalAmount(), null,
                    "开立" + order.getTechType().name() + "申请；明细" + items.size()
                            + "项；执行科室ID=" + order.getExecutingDepartmentId()
                            + "；选定支付方式=" + order.getSelectedPaymentMethod().name()
                            + "；生成待收费单 " + settlementNo);
            created.add(loadDetail(order.getId()));
        }
        return created;
    }

    // ====================== 作废未缴费申请 ======================

    @Transactional
    public TechOrderVO voidUnpaid(Long techOrderId, VoidTechOrderCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        requireDoctor(operator);
        TechOrder order = requireOrderForUpdate(techOrderId);
        Registration registration = requireTreatingRegistration(operator, order.getRegistrationId());
        String reason = command == null || command.getReason() == null ? "" : command.getReason().trim();
        if (reason.length() > 200) {
            throw BusinessException.badRequest("tech.reason.too_long");
        }
        if (reason.isEmpty()) {
            reason = "医生作废未缴费申请";
        }
        LocalDateTime now = LocalDateTime.now();
        // 仅开立医生本人且 WAIT_PAY -> VOIDED（由领域对象守卫）；同事务通过收费域关闭待收费单
        order.voidUnpaid(operator.getId(), now);
        int rows = techOrderMapper.voidUnpaid(order);
        if (rows != 1) {
            throw stateChanged();
        }
        settlementAppService.cancelPendingByVoidedSource(SettlementSourceType.TECH_ORDER, order.getId(), reason,
                OperatorType.STAFF, operator.getId(), operator.getDisplayName());
        businessLogService.log(BusinessObjectType.TECH_ORDER, order.getId(), "VOID_UNPAID",
                TechOrderStatus.WAIT_PAY.name(), TechOrderStatus.VOIDED.name(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), registration.getPatientId(), registration.getId(),
                order.getTotalAmount(), reason,
                "作废未缴费医技申请；不产生收费或退费；对应待收费单同步关闭为 CANCELLED");
        return loadDetail(order.getId());
    }

    // ====================== BR-07 记录实际开始执行 ======================

    @Transactional
    public TechOrderVO startExecution(Long techOrderId) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechOrderType roleType = requireTechRole(operator);
        TechOrder order = requireOrderForUpdate(techOrderId);
        requireTechScope(operator, roleType, order);
        LocalDateTime now = LocalDateTime.now();
        order.startExecution(operator.getId(), now);
        int rows = techOrderMapper.startExecution(order);
        if (rows != 1) {
            throw stateChanged();
        }
        Registration registration = registrationMapper.selectById(order.getRegistrationId());
        businessLogService.log(BusinessObjectType.TECH_ORDER, order.getId(), "START_EXECUTION",
                TechOrderStatus.WAIT_EXECUTE.name(), TechOrderStatus.WAIT_EXECUTE.name(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), patientIdOf(registration), order.getRegistrationId(),
                null, null,
                "记录实际开始执行事实（startedAt=" + DateFormats.format(now) + "）；状态保持待执行，此后不得退费");
        return loadDetail(order.getId());
    }

    // ====================== 保存结果草稿 ======================

    @Transactional
    public TechOrderVO saveResultDraft(Long techOrderId, SaveTechResultDraftCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechOrderType roleType = requireTechRole(operator);
        TechOrder order = requireOrderForUpdate(techOrderId);
        requireTechScope(operator, roleType, order);
        ensureResultEditable(order);
        String draft = command == null ? null : command.getResultContentDraft();
        handlers.get(order.getTechType()).validateResultDraft(draft);
        String normalized = draft.trim();
        LocalDateTime now = LocalDateTime.now();
        order.saveResultDraft(normalized, operator.getId(), now);
        int rows = techOrderMapper.saveResultDraft(order);
        if (rows != 1) {
            throw stateChanged();
        }
        Registration registration = registrationMapper.selectById(order.getRegistrationId());
        businessLogService.log(BusinessObjectType.TECH_ORDER, order.getId(), "SAVE_RESULT_DRAFT",
                TechOrderStatus.WAIT_EXECUTE.name(), TechOrderStatus.WAIT_EXECUTE.name(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), patientIdOf(registration), order.getRegistrationId(),
                null, null,
                "结果草稿已保存（长度 " + normalized.length() + " 字符）；状态保持待执行；草稿不向门诊医生展示");
        return loadDetail(order.getId());
    }

    // ====================== 提交正式结果并完成 ======================

    @Transactional
    public TechOrderVO completeOrder(Long techOrderId, CompleteTechOrderCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechOrderType roleType = requireTechRole(operator);
        TechOrder order = requireOrderForUpdate(techOrderId);
        requireTechScope(operator, roleType, order);
        ensureResultEditable(order);
        if (order.getStartedAt() == null) {
            throw BusinessException.conflict("tech.order.not_started");
        }
        String content = command == null ? null : command.getResultContent();
        handlers.get(order.getTechType()).validateCompletion(content);
        String normalized = content.trim();
        LocalDateTime now = LocalDateTime.now();
        order.complete(normalized, operator.getId(), now);
        int rows = techOrderMapper.complete(order);
        if (rows != 1) {
            throw stateChanged();
        }
        Registration registration = registrationMapper.selectById(order.getRegistrationId());
        businessLogService.log(BusinessObjectType.TECH_ORDER, order.getId(), "COMPLETE_TECH_ORDER",
                TechOrderStatus.WAIT_EXECUTE.name(), TechOrderStatus.COMPLETED.name(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), patientIdOf(registration), order.getRegistrationId(),
                null, null,
                "正式结果已提交（长度 " + normalized.length() + " 字符）；记录执行医生与完成时间；结果只读");
        return loadDetail(order.getId());
    }

    // ====================== 查询 ======================

    @Transactional(readOnly = true)
    public List<TechOrderVO> listWorklist(String view) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechOrderType roleType = requireTechRole(operator);
        String normalizedView = view == null || view.isBlank() ? VIEW_PENDING : view.trim().toLowerCase();
        String status;
        if (VIEW_PENDING.equals(normalizedView)) {
            status = TechOrderStatus.WAIT_EXECUTE.name();
        } else if (VIEW_COMPLETED.equals(normalizedView)) {
            status = TechOrderStatus.COMPLETED.name();
        } else {
            throw BusinessException.badRequest("tech.worklist.view_invalid");
        }
        if (operator.getDepartmentId() == null) {
            return List.of();
        }
        List<TechOrderVO> orders = techOrderMapper.listWorklist(roleType.name(), operator.getDepartmentId(), status);
        for (TechOrderVO order : orders) {
            enrichItems(order);
        }
        return orders;
    }

    /** 供范天辰医生工作台调用：医生只能查看本人接诊患者的申请，且草稿永不可见、结果仅在 COMPLETED 后可见。 */
    @Transactional(readOnly = true)
    public List<TechOrderVO> listOrdersForDoctor(Long registrationId) {
        AuthPrincipal operator = AuthContext.requireStaff();
        requireDoctor(operator);
        if (registrationId == null) {
            throw BusinessException.badRequest("tech.order.registration_required");
        }
        Registration registration = registrationMapper.selectById(registrationId);
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (!operator.getId().equals(registration.getDoctorId())) {
            throw BusinessException.forbidden("tech.order.not_treating_doctor");
        }
        List<TechOrderVO> orders = techOrderMapper.listByRegistrationId(registrationId);
        for (TechOrderVO order : orders) {
            enrichItems(order);
            sanitizeForDoctor(order);
        }
        return orders;
    }

    @Transactional(readOnly = true)
    public TechOrderVO getDetail(Long techOrderId) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechOrder order = requireOrder(techOrderId);
        TechOrderType techRole = techRoleType(operator);
        if (techRole != null) {
            requireTechScope(operator, techRole, order);
            return loadDetail(order.getId());
        }
        if (operator.getRoleCode() == RoleCode.OUTPATIENT_DOCTOR) {
            Registration registration = registrationMapper.selectById(order.getRegistrationId());
            if (registration == null || !operator.getId().equals(registration.getDoctorId())) {
                throw BusinessException.forbidden("tech.order.not_treating_doctor");
            }
            TechOrderVO vo = loadDetail(order.getId());
            sanitizeForDoctor(vo);
            return vo;
        }
        throw BusinessException.forbidden("tech.order.forbidden");
    }

    @Transactional(readOnly = true)
    public List<BusinessLogVO> listLogs(Long techOrderId) {
        AuthPrincipal operator = AuthContext.requireStaff();
        TechOrder order = requireOrder(techOrderId);
        TechOrderType techRole = techRoleType(operator);
        if (operator.getRoleCode() == RoleCode.ROOT) {
            // ROOT 仅按既定约定只读查看审计，不获得业务操作权
        } else if (techRole != null) {
            requireTechScope(operator, techRole, order);
        } else if (operator.getRoleCode() == RoleCode.OUTPATIENT_DOCTOR) {
            Registration registration = registrationMapper.selectById(order.getRegistrationId());
            if (registration == null || !operator.getId().equals(registration.getDoctorId())) {
                throw BusinessException.forbidden("tech.order.not_treating_doctor");
            }
        } else {
            throw BusinessException.forbidden("tech.logs.forbidden");
        }
        List<BusinessLog> logs = new ArrayList<>(businessLogMapper.list(
                BusinessObjectType.TECH_ORDER.name(), order.getId(), null, null, 0, MAX_LOG_PAGE));
        Collections.reverse(logs);
        List<BusinessLogVO> result = new ArrayList<>();
        for (BusinessLog log : logs) {
            result.add(new BusinessLogVO(log.getId(), log.getBusinessType(), log.getBusinessId(), log.getAction(),
                    log.getFromStatus(), log.getToStatus(), log.getOperatorType(), log.getOperatorId(),
                    log.getOperatorName(), log.getPatientId(), log.getRegistrationId(), log.getAmount(),
                    log.getReason(), log.getRemark(), DateFormats.format(log.getOccurredAt())));
        }
        return result;
    }

    /** 退费资格只读校验（收费员）：只以是否已开始执行（startedAt）判断，草稿与是否提交结果均不作为依据。 */
    @Transactional(readOnly = true)
    public TechRefundEligibilityVO checkRefundEligibility(Long techOrderId) {
        AuthPrincipal operator = AuthContext.requireStaff();
        requireCashier(operator);
        TechOrder order = requireOrder(techOrderId);
        return buildRefundEligibility(order);
    }

    // ====================== 内部辅助 ======================

    /** 通过收费域统一待收费单入口创建结算单与明细（BR-03，同一事务，按来源幂等）。 */
    private Settlement createPendingSettlement(TechOrder order, List<TechOrderItem> items, AuthPrincipal operator) {
        List<CreateSettlementCommand.ChargeItemCommand> chargeItems = new ArrayList<>();
        for (TechOrderItem item : items) {
            chargeItems.add(new CreateSettlementCommand.ChargeItemCommand(
                    SettlementSourceType.TECH_ORDER.name(), item.getItemNameSnapshot(),
                    item.getUnitPriceSnapshot(), item.getQuantity()));
        }
        CreateSettlementCommand command = new CreateSettlementCommand(
                SettlementSourceType.TECH_ORDER, order.getId(), order.getRegistrationId(),
                order.getTotalAmount(), chargeItems);
        return settlementAppService.createPendingSettlement(command, OperatorType.STAFF,
                operator.getId(), operator.getDisplayName());
    }

    private Map<Long, Integer> validateItemLines(CreateTechOrdersCommand.OrderLine line) {
        Map<Long, Integer> quantityByItem = new LinkedHashMap<>();
        Set<Long> duplicateCheck = new HashSet<>();
        for (CreateTechOrdersCommand.ItemLine itemLine : line.getItems()) {
            if (itemLine == null || itemLine.getTechItemId() == null) {
                throw BusinessException.badRequest("tech.order.item_required");
            }
            if (!duplicateCheck.add(itemLine.getTechItemId())) {
                throw BusinessException.badRequest("tech.order.duplicate_item");
            }
            Integer quantity = itemLine.getQuantity();
            if (quantity == null || quantity < 1 || quantity > 99) {
                throw BusinessException.badRequest("tech.order.quantity_invalid");
            }
            quantityByItem.put(itemLine.getTechItemId(), quantity);
        }
        return quantityByItem;
    }

    private TechOrderVO loadDetail(Long techOrderId) {
        TechOrderVO vo = techOrderMapper.findVoById(techOrderId);
        if (vo == null) {
            throw BusinessException.badRequest("tech.order.not_found");
        }
        enrichItems(vo);
        return vo;
    }

    private void enrichItems(TechOrderVO vo) {
        List<TechOrderItem> items = techOrderItemMapper.listByOrderId(vo.getId());
        List<TechOrderItemVO> itemVOs = new ArrayList<>();
        for (TechOrderItem item : items) {
            itemVOs.add(new TechOrderItemVO(item.getId(), item.getTechOrderId(), item.getTechItemId(),
                    item.getItemNameSnapshot(), item.getUnitPriceSnapshot(), item.getQuantity(), item.getAmount()));
        }
        vo.setItems(itemVOs);
    }

    private void sanitizeForDoctor(TechOrderVO vo) {
        vo.setResultContentDraft(null);
        vo.setDraftSavedAt(null);
        vo.setDraftSavedBy(null);
        if (!TechOrderStatus.COMPLETED.name().equals(vo.getStatus())) {
            vo.setResultContent(null);
            vo.setResultDoctorId(null);
            vo.setResultDoctorName(null);
            vo.setCompletedAt(null);
        }
    }

    private TechRefundEligibilityVO buildRefundEligibility(TechOrder order) {
        TechOrderStatus status = order.getStatus();
        if (status == TechOrderStatus.WAIT_PAY) {
            return new TechRefundEligibilityVO(order.getId(), order.getOrderNo(), false, false, "NOT_PAID",
                    "尚未缴费，当前无费可退；请由医生作废或先完成缴费", "Not paid yet; nothing to refund",
                    status.name(), DateFormats.format(order.getStartedAt()), order.getTotalAmount());
        }
        if (status == TechOrderStatus.WAIT_EXECUTE) {
            if (order.getStartedAt() == null) {
                return new TechRefundEligibilityVO(order.getId(), order.getOrderNo(), true, true, "ELIGIBLE",
                        "尚未开始执行，可整单退费；退费前须先向患者说明后果并确认",
                        "Execution has not started; the whole order is refundable after explaining the consequences to the patient",
                        status.name(), null, order.getTotalAmount());
            }
            return new TechRefundEligibilityVO(order.getId(), order.getOrderNo(), false, false, "STARTED_EXECUTION",
                    "已开始执行，即使结果未出或未正式提交也不能退费",
                    "Execution has already started; no refund even if the result is not out or not submitted",
                    status.name(), DateFormats.format(order.getStartedAt()), order.getTotalAmount());
        }
        if (status == TechOrderStatus.COMPLETED) {
            return new TechRefundEligibilityVO(order.getId(), order.getOrderNo(), false, false, "COMPLETED",
                    "已完成，不能退费", "Completed; not refundable", status.name(),
                    DateFormats.format(order.getStartedAt()), order.getTotalAmount());
        }
        if (status == TechOrderStatus.REFUNDED) {
            return new TechRefundEligibilityVO(order.getId(), order.getOrderNo(), false, false, "REFUNDED",
                    "已退费，不能重复退费", "Already refunded; duplicate refund is not allowed", status.name(),
                    DateFormats.format(order.getStartedAt()), order.getTotalAmount());
        }
        return new TechRefundEligibilityVO(order.getId(), order.getOrderNo(), false, false, "VOIDED",
                "已作废，无费用可退", "Voided; nothing to refund", status.name(),
                DateFormats.format(order.getStartedAt()), order.getTotalAmount());
    }

    private void ensureResultEditable(TechOrder order) {
        if (order.getStatus() == TechOrderStatus.COMPLETED) {
            throw BusinessException.conflict("tech.order.completed_readonly");
        }
        if (order.getStatus() == TechOrderStatus.REFUNDED) {
            throw BusinessException.conflict("tech.order.refunded_readonly");
        }
        if (order.getStatus() != TechOrderStatus.WAIT_EXECUTE) {
            throw BusinessException.conflict("tech.order.invalid_state", order.getStatus());
        }
    }

    private TechOrder requireOrder(Long techOrderId) {
        if (techOrderId == null) {
            throw BusinessException.badRequest("tech.order.id_required");
        }
        TechOrder order = techOrderMapper.selectById(techOrderId);
        if (order == null) {
            throw BusinessException.badRequest("tech.order.not_found");
        }
        return order;
    }

    private TechOrder requireOrderForUpdate(Long techOrderId) {
        if (techOrderId == null) {
            throw BusinessException.badRequest("tech.order.id_required");
        }
        TechOrder order = techOrderMapper.selectByIdForUpdate(techOrderId);
        if (order == null) {
            throw BusinessException.badRequest("tech.order.not_found");
        }
        return order;
    }

    private Registration requireTreatingRegistration(AuthPrincipal operator, Long registrationId) {
        Registration registration = registrationMapper.selectById(registrationId);
        if (registration == null) {
            throw BusinessException.badRequest("registration.notFound");
        }
        if (registration.getStatus() != RegistrationStatus.IN_CONSULTATION) {
            throw BusinessException.conflict("tech.registration.not_in_consultation");
        }
        if (!operator.getId().equals(registration.getDoctorId())) {
            throw BusinessException.forbidden("tech.registration.not_treating_doctor");
        }
        return registration;
    }

    private void requireDoctor(AuthPrincipal operator) {
        if (operator.getRoleCode() != RoleCode.OUTPATIENT_DOCTOR) {
            throw BusinessException.forbidden("tech.role.doctor_only");
        }
    }

    private void requireCashier(AuthPrincipal operator) {
        if (operator.getRoleCode() != RoleCode.REGISTRATION_CASHIER) {
            throw BusinessException.forbidden("tech.role.cashier_only");
        }
    }

    private TechOrderType techRoleType(AuthPrincipal operator) {
        if (operator == null || operator.getRoleCode() == null) {
            return null;
        }
        return switch (operator.getRoleCode()) {
            case CHECK_DOCTOR -> TechOrderType.CHECK;
            case LAB_DOCTOR -> TechOrderType.LAB;
            case TREATMENT_DOCTOR -> TechOrderType.TREATMENT;
            default -> null;
        };
    }

    private TechOrderType requireTechRole(AuthPrincipal operator) {
        TechOrderType type = techRoleType(operator);
        if (type == null) {
            throw BusinessException.forbidden("tech.role.tech_only");
        }
        return type;
    }

    private void requireTechScope(AuthPrincipal operator, TechOrderType roleType, TechOrder order) {
        boolean typeMatches = roleType == order.getTechType();
        boolean deptMatches = operator.getDepartmentId() != null
                && operator.getDepartmentId().equals(order.getExecutingDepartmentId());
        if (!typeMatches || !deptMatches) {
            throw BusinessException.forbidden("tech.order.out_of_scope");
        }
    }

    private BusinessException stateChanged() {
        return BusinessException.conflict("tech.order.state_changed");
    }

    private static Long patientIdOf(Registration registration) {
        return registration == null ? null : registration.getPatientId();
    }
}
