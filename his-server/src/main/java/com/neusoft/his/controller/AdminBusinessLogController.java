package com.neusoft.his.controller;

import com.neusoft.his.app.BusinessLogQueryAppService;
import com.neusoft.his.auth.RequireRole;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.support.MessageService;
import com.neusoft.his.support.PageResult;
import com.neusoft.his.vo.BusinessLogVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** ROOT 只读审计日志（NFR-04）。 */
@RestController
@RequestMapping("/api/staff/admin/business-logs")
@RequireRole(RoleCode.ROOT)
public class AdminBusinessLogController {

    private final BusinessLogQueryAppService businessLogQueryAppService;
    private final MessageService messageService;

    public AdminBusinessLogController(BusinessLogQueryAppService businessLogQueryAppService, MessageService messageService) {
        this.businessLogQueryAppService = businessLogQueryAppService;
        this.messageService = messageService;
    }

    @GetMapping
    public RestBean<BusinessLogVO> page(@RequestParam(required = false) String businessType,
                                        @RequestParam(required = false) Long businessId,
                                        @RequestParam(required = false) Long registrationId,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        PageResult<BusinessLogVO> result = businessLogQueryAppService.page(businessType, businessId, registrationId,
                keyword, page, size);
        return RestBean.okPage(result.list(), result.totalCount(), messageService.resolve("common.success"));
    }
}
