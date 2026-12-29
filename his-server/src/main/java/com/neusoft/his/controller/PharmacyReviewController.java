package com.neusoft.his.controller;

import com.neusoft.his.app.PrescriptionReviewAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.dto.ReviewPrescriptionCommand;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.vo.PrescriptionReviewVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** A2药师审方工作台：只有PHARMACIST可查看/决定；新处方未通过不能收费发药。 */
@RestController
@RequestMapping("/api/staff/pharmacy/reviews")
@RequireRole(RoleCode.PHARMACIST)
public class PharmacyReviewController {
    private final PrescriptionReviewAppService service;
    private final MessageService messages;
    public PharmacyReviewController(PrescriptionReviewAppService service, MessageService messages) {
        this.service = service; this.messages = messages;
    }
    @GetMapping
    public RestBean<PrescriptionReviewVO> list(@RequestParam(required = false) String status) {
        return RestBean.ok(service.list(status), messages.resolve("common.success"));
    }
    @GetMapping("/{id}")
    public RestBean<PrescriptionReviewVO> get(@PathVariable Long id) {
        return RestBean.ok(service.get(id), messages.resolve("common.success"));
    }
    @PostMapping("/{id}/decision")
    public RestBean<PrescriptionReviewVO> decide(@PathVariable Long id, @RequestBody(required = false) ReviewPrescriptionCommand command) {
        return RestBean.ok(service.decide(id, command), messages.resolve("review.decided"));
    }
}
