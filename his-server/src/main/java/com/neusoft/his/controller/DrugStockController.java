package com.neusoft.his.controller;

import com.neusoft.his.app.DrugStockAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.DrugCatalogCommand;
import com.neusoft.his.dto.StockAdjustCommand;
import com.neusoft.his.dto.StockInboundCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.DrugVO;
import com.neusoft.his.vo.StockFlowVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 药库与库存控制器（张鹏飞主责，FR-33 / AP-01）：仅药房管理员（PHARMACIST）。
 * AP-01 已确认归药房管理员，目录新增/改价/启停由本控制器提供；库存只能经入库、库存调整以及药房发药/退药核收变更。
 */
@RestController
@RequestMapping("/api/staff")
@RequireRole(RoleCode.PHARMACIST)
public class DrugStockController {

    private final DrugStockAppService drugStockAppService;
    private final MessageService messageService;

    public DrugStockController(DrugStockAppService drugStockAppService, MessageService messageService) {
        this.drugStockAppService = drugStockAppService;
        this.messageService = messageService;
    }

    /** 药品目录与当前库存查询。 */
    @GetMapping("/drugs")
    public RestBean<DrugVO> listDrugs(@RequestParam(required = false) String keyword) {
        return RestBean.ok(drugStockAppService.listDrugs(keyword), messageService.resolve("common.success"));
    }

    /** 新增药品目录（AP-01 已确认归药房管理员）：初始库存 0，不写库存流水。 */
    @PostMapping("/drugs")
    public RestBean<DrugVO> createDrug(@RequestBody(required = false) DrugCatalogCommand command) {
        return RestBean.ok(drugStockAppService.createDrug(command), messageService.resolve("pharmacy.catalog.createSuccess"));
    }

    /** 修改药品目录/改价/启停（AP-01）：不动库存与历史价格快照；有库存不得停用。 */
    @PutMapping("/drugs/{drugId}")
    public RestBean<DrugVO> updateDrug(@PathVariable Long drugId,
                                       @RequestBody(required = false) DrugCatalogCommand command) {
        return RestBean.ok(drugStockAppService.updateDrug(drugId, command),
                messageService.resolve("pharmacy.catalog.updateSuccess"));
    }

    /** 入库（FR-33）：数量为正整数、原因必填。 */
    @PostMapping("/drugs/{drugId}/inbound")
    public RestBean<DrugVO> inbound(@PathVariable Long drugId, @RequestBody(required = false) StockInboundCommand command) {
        return RestBean.ok(drugStockAppService.inbound(drugId, command), messageService.resolve("pharmacy.stock.inboundSuccess"));
    }

    /** 库存调整（FR-33）：signedQuantityChange 非零整数，调整后库存不得为负。 */
    @PostMapping("/drugs/{drugId}/adjust")
    public RestBean<DrugVO> adjust(@PathVariable Long drugId, @RequestBody(required = false) StockAdjustCommand command) {
        return RestBean.ok(drugStockAppService.adjust(drugId, command), messageService.resolve("pharmacy.stock.adjustSuccess"));
    }

    /** 库存流水（只追加）：可按药品、类型、关键字过滤。 */
    @GetMapping("/stock-flows")
    public RestBean<StockFlowVO> listFlows(@RequestParam(required = false) Long drugId,
                                           @RequestParam(required = false) String flowType,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) Integer limit) {
        return RestBean.ok(drugStockAppService.listFlows(drugId, flowType, keyword, limit),
                messageService.resolve("common.success"));
    }
}
