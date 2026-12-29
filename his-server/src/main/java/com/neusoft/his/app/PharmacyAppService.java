package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.ReturnOrderStatus;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.common.enums.SettlementStatus;
import com.neusoft.his.common.enums.StockFlowType;
import com.neusoft.his.domain.BusinessLog;
import com.neusoft.his.domain.DispenseRecord;
import com.neusoft.his.domain.Drug;
import com.neusoft.his.domain.Prescription;
import com.neusoft.his.domain.PrescriptionItem;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.ReturnOrder;
import com.neusoft.his.domain.ReturnOrderItem;
import com.neusoft.his.domain.Settlement;
import com.neusoft.his.domain.StockFlow;
import com.neusoft.his.dto.AcceptReturnCommand;
import com.neusoft.his.mapper.BusinessLogMapper;
import com.neusoft.his.mapper.DispenseRecordMapper;
import com.neusoft.his.mapper.DrugMapper;
import com.neusoft.his.mapper.PrescriptionItemMapper;
import com.neusoft.his.mapper.PrescriptionMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.ReturnOrderItemMapper;
import com.neusoft.his.mapper.ReturnOrderMapper;
import com.neusoft.his.mapper.SettlementMapper;
import com.neusoft.his.mapper.StockFlowMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.BusinessLogVO;
import com.neusoft.his.vo.PrescriptionItemVO;
import com.neusoft.his.vo.PrescriptionVO;
import com.neusoft.his.vo.ReturnOrderItemVO;
import com.neusoft.his.vo.ReturnOrderVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 药房域应用服务（张鹏飞主责）：
 *  - FR-32 发药：仅已缴费待发药处方；全量校验库存，任一不足整单拒绝、不扣减任何库存；
 *    生成发药记录、逐项扣减库存并写 DISPENSE_OUT 流水、处方 WAIT_DISPENSE → DISPENSED。
 *  - BR-08 退药核收（第一阶段事务）：仅已发药且无退药单的处方；核验原发药记录与原已收费单，
 *    回补库存、写 RETURN_IN 流水、生成 WAIT_REFUND 退药单；处方保持 DISPENSED、收费单保持 PAID。
 *    收费员第二阶段调用 SettlementAppService.refundReturnOrder 完成三单联动，药房不办理退款。
 *  - 药房域不修改药品目录（AP-01 未确认前目录只读）、不修改收费单、不执行退费。
 *  - 并发：处方行锁 + 药品行锁（按 drugId 升序）+ 库存 CAS 更新 + 唯一约束兜底；全部在同一事务内回滚。
 */
@Service
public class PharmacyAppService {

    private static final int MAX_KEYWORD_LENGTH = 50;
    private static final int MAX_REASON_LENGTH = 200;
    private static final int MAX_LOG_PAGE = 200;

    private final PrescriptionMapper prescriptionMapper;
    private final PrescriptionItemMapper prescriptionItemMapper;
    private final DrugMapper drugMapper;
    private final DispenseRecordMapper dispenseRecordMapper;
    private final ReturnOrderMapper returnOrderMapper;
    private final ReturnOrderItemMapper returnOrderItemMapper;
    private final StockFlowMapper stockFlowMapper;
    private final SettlementMapper settlementMapper;
    private final RegistrationMapper registrationMapper;
    private final BusinessLogMapper businessLogMapper;
    private final BusinessLogService businessLogService;
    private final NoGenerator noGenerator;

    public PharmacyAppService(PrescriptionMapper prescriptionMapper, PrescriptionItemMapper prescriptionItemMapper,
                              DrugMapper drugMapper, DispenseRecordMapper dispenseRecordMapper,
                              ReturnOrderMapper returnOrderMapper, ReturnOrderItemMapper returnOrderItemMapper,
                              StockFlowMapper stockFlowMapper, SettlementMapper settlementMapper,
                              RegistrationMapper registrationMapper, BusinessLogMapper businessLogMapper,
                              BusinessLogService businessLogService, NoGenerator noGenerator) {
        this.prescriptionMapper = prescriptionMapper;
        this.prescriptionItemMapper = prescriptionItemMapper;
        this.drugMapper = drugMapper;
        this.dispenseRecordMapper = dispenseRecordMapper;
        this.returnOrderMapper = returnOrderMapper;
        this.returnOrderItemMapper = returnOrderItemMapper;
        this.stockFlowMapper = stockFlowMapper;
        this.settlementMapper = settlementMapper;
        this.registrationMapper = registrationMapper;
        this.businessLogMapper = businessLogMapper;
        this.businessLogService = businessLogService;
        this.noGenerator = noGenerator;
    }

    // ====================== 查询 ======================

    /** 药房处方列表：status 为空返回全部（含待缴费等非药房待办，仅用于查询）；keyword 匹配处方号/挂号号/患者姓名/档案号。 */
    @Transactional(readOnly = true)
    public List<PrescriptionVO> listPrescriptions(String status, String keyword) {
        AuthContext.requireStaff();
        String normalizedStatus = normalizeEnum(status, PrescriptionStatus.class);
        String kw = normalizeKeyword(keyword);
        List<PrescriptionVO> list = prescriptionMapper.listPharmacyVo(normalizedStatus, kw);
        for (PrescriptionVO vo : list) {
            hydrate(vo);
        }
        return list;
    }

    @Transactional(readOnly = true)
    public PrescriptionVO getPrescription(Long prescriptionId) {
        AuthContext.requireStaff();
        return buildPrescriptionVO(prescriptionId);
    }

    @Transactional(readOnly = true)
    public List<ReturnOrderVO> listReturnOrders(String status, String keyword) {
        AuthContext.requireStaff();
        String normalizedStatus = normalizeEnum(status, ReturnOrderStatus.class);
        String kw = normalizeKeyword(keyword);
        List<ReturnOrderVO> list = returnOrderMapper.listVo(normalizedStatus, kw);
        for (ReturnOrderVO vo : list) {
            hydrate(vo);
        }
        return list;
    }

    @Transactional(readOnly = true)
    public ReturnOrderVO getReturnOrder(Long returnOrderId) {
        AuthContext.requireStaff();
        return buildReturnOrderVO(returnOrderId);
    }

    @Transactional(readOnly = true)
    public List<BusinessLogVO> listPrescriptionLogs(Long prescriptionId) {
        AuthContext.requireStaff();
        if (prescriptionMapper.selectById(prescriptionId) == null) {
            throw BusinessException.badRequest("pharmacy.prescription.notFound");
        }
        return queryLogs(BusinessObjectType.PRESCRIPTION, prescriptionId);
    }

    @Transactional(readOnly = true)
    public List<BusinessLogVO> listReturnOrderLogs(Long returnOrderId) {
        AuthContext.requireStaff();
        if (returnOrderMapper.selectById(returnOrderId) == null) {
            throw BusinessException.badRequest("pharmacy.returnOrder.notFound");
        }
        return queryLogs(BusinessObjectType.RETURN_ORDER, returnOrderId);
    }

    // ====================== 发药（FR-32） ======================

    @Transactional
    public PrescriptionVO dispense(Long prescriptionId) {
        AuthPrincipal operator = AuthContext.requireStaff();
        LocalDateTime now = LocalDateTime.now();

        Prescription prescription = prescriptionMapper.selectByIdForUpdate(prescriptionId);
        if (prescription == null) {
            throw BusinessException.badRequest("pharmacy.prescription.notFound");
        }
        // 状态守卫：仅 WAIT_DISPENSE；未缴费、已发药、已退费等一律拒绝
        if (prescription.getStatus() != PrescriptionStatus.WAIT_DISPENSE) {
            throw BusinessException.badRequest("pharmacy.dispense.invalidStatus", prescription.getStatus());
        }
        String reviewStatus = prescriptionMapper.selectLatestReviewStatus(prescriptionId);
        if (reviewStatus != null && !"APPROVED".equals(reviewStatus)) {
            throw BusinessException.badRequest("prescription.review.notApproved");
        }
        // 已缴费校验：收费单必须为 PAID
        Settlement settlement = settlementMapper.selectBySource(SettlementSourceType.PRESCRIPTION.name(), prescriptionId);
        if (settlement == null || settlement.getStatus() != SettlementStatus.PAID) {
            throw BusinessException.badRequest("pharmacy.dispense.settlementNotPaid");
        }
        List<PrescriptionItem> items = prescriptionItemMapper.listByPrescriptionId(prescriptionId);
        if (items.isEmpty()) {
            throw BusinessException.badRequest("pharmacy.dispense.noItems");
        }

        // 先全量校验库存：汇总同一药品需求，按 drugId 升序加锁，任一不足整单拒绝（不扣减任何库存）
        Map<Long, Integer> required = new TreeMap<>();
        for (PrescriptionItem item : items) {
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw BusinessException.badRequest("pharmacy.dispense.noItems");
            }
            required.merge(item.getDrugId(), item.getQuantity(), Integer::sum);
        }
        Map<Long, Drug> locked = new HashMap<>();
        List<String> shortages = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : required.entrySet()) {
            Drug drug = drugMapper.selectByIdForUpdate(entry.getKey());
            if (drug == null || !drug.isDispensable()) {
                throw BusinessException.badRequest("pharmacy.dispense.drugDisabled", nameOf(items, entry.getKey()));
            }
            int stock = drug.getStockQuantity() == null ? 0 : drug.getStockQuantity();
            if (stock < entry.getValue()) {
                shortages.add(drug.getNameZh() + "：库存 " + stock + " " + drug.getUnit()
                        + "，需 " + entry.getValue() + " " + drug.getUnit());
            }
            locked.put(drug.getId(), drug);
        }
        if (!shortages.isEmpty()) {
            throw BusinessException.badRequest("pharmacy.dispense.stockShortage", String.join("；", shortages));
        }

        // 生成发药记录（uk_dispense_prescription 兜底防重复）
        DispenseRecord record = new DispenseRecord();
        record.setDispenseNo(noGenerator.nextDispenseNo());
        record.setPrescriptionId(prescriptionId);
        record.setPharmacistId(operator.getId());
        record.setDispensedAt(now);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        dispenseRecordMapper.insert(record);

        // 按药品 ID 升序逐项扣减并写 DISPENSE_OUT 流水（与库存变化同事务）
        List<PrescriptionItem> ordered = new ArrayList<>(items);
        ordered.sort(Comparator.comparing(PrescriptionItem::getDrugId).thenComparing(PrescriptionItem::getId));
        List<String> summary = new ArrayList<>();
        for (PrescriptionItem item : ordered) {
            Drug drug = locked.get(item.getDrugId());
            int before = drug.getStockQuantity();
            drug.deduct(item.getQuantity());
            int after = drug.getStockQuantity();
            int rows = drugMapper.compareAndSetStock(drug.getId(), after, before);
            if (rows != 1) {
                throw BusinessException.conflict("pharmacy.dispense.concurrent");
            }
            insertFlow(drug.getId(), StockFlowType.DISPENSE_OUT, -item.getQuantity(), before, after,
                    "DISPENSE_RECORD", record.getId(), operator.getId(), now,
                    "处方发药出库 " + prescription.getPrescriptionNo());
            summary.add(item.getDrugNameSnapshot() + " -" + item.getQuantity());
        }

        // 处方 WAIT_DISPENSE → DISPENSED（仅经领域方法迁移）
        prescription.markDispensed(now);
        prescriptionMapper.update(prescription);

        businessLogService.log(BusinessObjectType.PRESCRIPTION, prescriptionId, "DISPENSE",
                PrescriptionStatus.WAIT_DISPENSE.name(), PrescriptionStatus.DISPENSED.name(),
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), patientIdOf(prescription),
                prescription.getRegistrationId(), prescription.getTotalAmount(), null,
                "发药记录 " + record.getDispenseNo() + "；库存校验通过；" + String.join("；", summary)
                        + "；收费单 " + settlement.getSettlementNo());

        return buildPrescriptionVO(prescriptionId);
    }

    // ====================== 退药核收（BR-08 第一阶段） ======================

    @Transactional
    public ReturnOrderVO acceptReturn(Long prescriptionId, AcceptReturnCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        LocalDateTime now = LocalDateTime.now();

        Prescription prescription = prescriptionMapper.selectByIdForUpdate(prescriptionId);
        if (prescription == null) {
            throw BusinessException.badRequest("pharmacy.prescription.notFound");
        }
        if (prescription.getStatus() != PrescriptionStatus.DISPENSED) {
            throw BusinessException.badRequest("pharmacy.return.invalidStatus", prescription.getStatus());
        }
        ReturnOrder existing = returnOrderMapper.selectByPrescriptionId(prescriptionId);
        if (existing != null) {
            if (existing.getStatus() == ReturnOrderStatus.WAIT_REFUND) {
                throw BusinessException.conflict("pharmacy.return.pendingExists");
            }
            throw BusinessException.conflict("pharmacy.return.completedExists");
        }
        String reason = command == null ? null : trimToNull(command.reason());
        if (reason == null) {
            throw BusinessException.badRequest("pharmacy.return.reasonRequired");
        }
        if (reason.length() > MAX_REASON_LENGTH) {
            throw BusinessException.badRequest("pharmacy.return.reasonTooLong");
        }
        DispenseRecord dispenseRecord = dispenseRecordMapper.selectByPrescriptionId(prescriptionId);
        if (dispenseRecord == null) {
            throw BusinessException.badRequest("pharmacy.return.dispenseMissing");
        }
        Settlement settlement = settlementMapper.selectBySource(SettlementSourceType.PRESCRIPTION.name(), prescriptionId);
        if (settlement == null || settlement.getStatus() != SettlementStatus.PAID) {
            throw BusinessException.badRequest("pharmacy.return.settlementNotPaid");
        }
        List<PrescriptionItem> items = prescriptionItemMapper.listByPrescriptionId(prescriptionId);
        if (items.isEmpty()) {
            throw BusinessException.badRequest("pharmacy.return.noItems");
        }

        // 生成 WAIT_REFUND 退药单（uk_return_prescription 兜底防重复核收）
        ReturnOrder order = ReturnOrder.accepted(noGenerator.nextReturnOrderNo(), dispenseRecord.getId(),
                prescriptionId, settlement.getId(), operator.getId(), reason, now);
        returnOrderMapper.insert(order);

        List<PrescriptionItem> ordered = new ArrayList<>(items);
        ordered.sort(Comparator.comparing(PrescriptionItem::getDrugId).thenComparing(PrescriptionItem::getId));
        List<String> summary = new ArrayList<>();
        for (PrescriptionItem item : ordered) {
            ReturnOrderItem roi = new ReturnOrderItem();
            roi.setReturnOrderId(order.getId());
            roi.setDrugId(item.getDrugId());
            roi.setDrugNameSnapshot(item.getDrugNameSnapshot());
            roi.setQuantity(item.getQuantity());
            roi.setCreatedAt(now);
            roi.setUpdatedAt(now);
            returnOrderItemMapper.insert(roi);

            // 回补库存 + RETURN_IN 流水（按药品 ID 升序加锁）
            Drug drug = drugMapper.selectByIdForUpdate(item.getDrugId());
            if (drug == null) {
                throw BusinessException.badRequest("pharmacy.drug.notFound");
            }
            int before = drug.getStockQuantity() == null ? 0 : drug.getStockQuantity();
            drug.increase(item.getQuantity());
            int after = drug.getStockQuantity();
            int rows = drugMapper.compareAndSetStock(drug.getId(), after, before);
            if (rows != 1) {
                throw BusinessException.conflict("pharmacy.dispense.concurrent");
            }
            insertFlow(drug.getId(), StockFlowType.RETURN_IN, item.getQuantity(), before, after,
                    "RETURN_ORDER", order.getId(), operator.getId(), now,
                    "退药核收回补 " + order.getReturnNo());
            summary.add(item.getDrugNameSnapshot() + " +" + item.getQuantity());
        }

        // 注意：处方保持 DISPENSED、收费单保持 PAID；收费员第二阶段退费后由 SettlementAppService 三单联动
        Long patientId = patientIdOf(prescription);
        businessLogService.log(BusinessObjectType.RETURN_ORDER, order.getId(), "ACCEPT",
                null, ReturnOrderStatus.WAIT_REFUND.name(), OperatorType.STAFF, operator.getId(),
                operator.getDisplayName(), patientId, prescription.getRegistrationId(),
                settlement.getPaidAmount(), reason,
                "核验原发药记录 " + dispenseRecord.getDispenseNo() + "；退回药品入库回补：" + String.join("；", summary)
                        + "；生成退药单待退费；处方保持 DISPENSED；收费单 " + settlement.getSettlementNo()
                        + " 仍 PAID；待收费员退费（第二阶段事务）");
        businessLogService.log(BusinessObjectType.PRESCRIPTION, prescriptionId, "RETURN_ACCEPT",
                PrescriptionStatus.DISPENSED.name(), PrescriptionStatus.DISPENSED.name(), OperatorType.STAFF,
                operator.getId(), operator.getDisplayName(), patientId, prescription.getRegistrationId(),
                settlement.getPaidAmount(), reason,
                "退药单 " + order.getReturnNo() + " 待收费员退费；处方保持已发药");

        return buildReturnOrderVO(order.getId());
    }

    // ====================== 内部辅助 ======================

    private void insertFlow(Long drugId, StockFlowType flowType, int change, int before, int after,
                            String businessType, Long businessId, Long operatorId, LocalDateTime now, String remark) {
        StockFlow flow = new StockFlow();
        flow.setDrugId(drugId);
        flow.setFlowType(flowType);
        flow.setQuantityChange(change);
        flow.setBeforeQuantity(before);
        flow.setAfterQuantity(after);
        flow.setBusinessType(businessType);
        flow.setBusinessId(businessId);
        flow.setOperatorId(operatorId);
        flow.setOccurredAt(now);
        flow.setRemark(remark);
        stockFlowMapper.insert(flow);
    }

    private PrescriptionVO buildPrescriptionVO(Long prescriptionId) {
        PrescriptionVO vo = prescriptionMapper.findPharmacyVoById(prescriptionId);
        if (vo == null) {
            throw BusinessException.badRequest("pharmacy.prescription.notFound");
        }
        hydrate(vo);
        return vo;
    }

    private void hydrate(PrescriptionVO vo) {
        List<PrescriptionItemVO> items = prescriptionItemMapper.listVoByPrescriptionId(vo.getId());
        vo.setItems(items);
        vo.setCanDispense(PrescriptionStatus.WAIT_DISPENSE.name().equals(vo.getStatus())
                && SettlementStatus.PAID.name().equals(vo.getSettlementStatus()));
        vo.setCanReturn(PrescriptionStatus.DISPENSED.name().equals(vo.getStatus()) && vo.getReturnOrderId() == null);
    }

    private ReturnOrderVO buildReturnOrderVO(Long returnOrderId) {
        ReturnOrderVO vo = returnOrderMapper.findVoById(returnOrderId);
        if (vo == null) {
            throw BusinessException.badRequest("pharmacy.returnOrder.notFound");
        }
        hydrate(vo);
        return vo;
    }

    private void hydrate(ReturnOrderVO vo) {
        List<ReturnOrderItemVO> items = returnOrderItemMapper.listVoByReturnOrderId(vo.getId());
        vo.setItems(items);
    }

    private List<BusinessLogVO> queryLogs(BusinessObjectType type, Long businessId) {
        List<BusinessLog> logs = new ArrayList<>(businessLogMapper.list(type.name(), businessId, null, null, 0, MAX_LOG_PAGE));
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

    private Long patientIdOf(Prescription prescription) {
        Registration registration = registrationMapper.selectById(prescription.getRegistrationId());
        return registration == null ? null : registration.getPatientId();
    }

    private String nameOf(List<PrescriptionItem> items, Long drugId) {
        return items.stream().filter(i -> drugId.equals(i.getDrugId())).findFirst()
                .map(PrescriptionItem::getDrugNameSnapshot).orElse("ID=" + drugId);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeKeyword(String keyword) {
        String kw = trimToNull(keyword);
        if (kw != null && kw.length() > MAX_KEYWORD_LENGTH) {
            throw BusinessException.badRequest("pharmacy.keyword.tooLong");
        }
        return kw;
    }

    private <E extends Enum<E>> String normalizeEnum(String raw, Class<E> type) {
        String value = trimToNull(raw);
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            throw BusinessException.badRequest("pharmacy.status.invalid", value);
        }
    }
}
