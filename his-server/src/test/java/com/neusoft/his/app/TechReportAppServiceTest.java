package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.ReportStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.common.enums.TechOrderStatus;
import com.neusoft.his.common.enums.TechOrderType;
import com.neusoft.his.domain.TechOrder;
import com.neusoft.his.domain.TechReport;
import com.neusoft.his.domain.TechReportAlert;
import com.neusoft.his.domain.TechReportEvent;
import com.neusoft.his.dto.CreateTechReportCommand;
import com.neusoft.his.dto.ReviewTechReportCommand;
import com.neusoft.his.mapper.TechOrderMapper;
import com.neusoft.his.mapper.TechReportMapper;
import com.neusoft.his.vo.TechReportVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TechReportAppServiceTest {
    @Mock private TechReportMapper reportMapper;
    @Mock private TechOrderMapper orderMapper;
    private final ObjectMapper json = JsonMapper.builder().build();
    private TechReportAppService service;

    private void service() { service = new TechReportAppService(reportMapper, orderMapper, json); }
    private AuthPrincipal principal(long id, RoleCode role, long dept) {
        return new AuthPrincipal(id, "u" + id, "测试员工", AuthPrincipal.CHANNEL_STAFF, role, dept, List.of());
    }
    private TechOrder order(long doctor, TechOrderType type, long department) {
        TechOrder o = new TechOrder(); o.setId(51L); o.setOrderNo("TO-UNIT"); o.setPrescribingDoctorId(doctor);
        o.setStatus(TechOrderStatus.COMPLETED); o.setTechType(type); o.setExecutingDepartmentId(department);
        return o;
    }
    private TechReport submitted(ReportStatus status) {
        TechReport r = new TechReport(); r.setId(71L); r.setTechOrderId(51L); r.setVersionNo(1); r.setStatus(status);
        r.setReportTitle("血常规报告"); r.setFindings("白细胞升高"); r.setConclusion("请结合临床");
        r.setStructuredJson(json.writeValueAsString(List.of(
                new com.neusoft.his.dto.ReportRowCommand("白细胞", "12.0", "10^9/L", "3.5-9.5", "CRITICAL"))));
        return r;
    }

    @AfterEach void clear() { AuthContext.clear(); }

    @Test
    void technicianCannotCreateReportForOtherDomainOrder() {
        service();
        AuthContext.set(principal(6, RoleCode.CHECK_DOCTOR, 4));
        when(orderMapper.selectByIdForUpdate(51L)).thenReturn(order(3, TechOrderType.LAB, 5));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.createDraft(
                new CreateTechReportCommand(51L, "标题", "所见", "结论",
                        List.of(new com.neusoft.his.dto.ReportRowCommand("项目", "结果", null, null, "NORMAL")))));
        assertEquals(403, ex.getStatus()); assertEquals("report.scope.forbidden", ex.getMessageKey());
        verify(reportMapper, never()).insert(any());
    }

    @Test
    void technicianCannotSelfApprove() {
        service();
        AuthContext.set(principal(7, RoleCode.LAB_DOCTOR, 5));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.review(71L, new ReviewTechReportCommand("APPROVE", "ok")));
        assertEquals("report.doctorOnly", ex.getMessageKey());
        verify(reportMapper, never()).publish(any());
    }

    @Test
    void approvingCriticalReportPublishesAndCreatesPendingAlertAndAudit() {
        service();
        AuthContext.set(principal(3, RoleCode.OUTPATIENT_DOCTOR, 1));
        TechReport report = submitted(ReportStatus.SUBMITTED);
        when(reportMapper.selectByIdForUpdate(71L)).thenReturn(report);
        when(orderMapper.selectById(51L)).thenReturn(order(3, TechOrderType.LAB, 5));
        when(reportMapper.selectPublishedByOrderId(51L)).thenReturn(null);
        when(reportMapper.publish(any())).thenReturn(1);
        TechReportVO vo = service.review(71L, new ReviewTechReportCommand("APPROVE", "同意发布"));
        assertEquals("PUBLISHED", vo.status()); assertTrue(vo.critical()); assertNotNull(report.getPublishedAt());
        ArgumentCaptor<TechReportAlert> alert = ArgumentCaptor.forClass(TechReportAlert.class);
        verify(reportMapper).insertAlert(alert.capture());
        assertEquals(71L, alert.getValue().getReportId()); assertEquals(51L, alert.getValue().getTechOrderId());
        assertEquals(3L, alert.getValue().getOrderedDoctorId());
        ArgumentCaptor<TechReportEvent> events = ArgumentCaptor.forClass(TechReportEvent.class);
        verify(reportMapper, times(2)).insertEvent(events.capture());
        assertEquals(List.of("PUBLISH", "ALERT_CREATED"), events.getAllValues().stream().map(TechReportEvent::getAction).toList());
        verify(reportMapper, never()).returnForRevision(any());
    }

    @Test
    void returningRequiresCommentAndKeepsVersionImmutable() {
        service();
        AuthContext.set(principal(3, RoleCode.OUTPATIENT_DOCTOR, 1));
        TechReport report = submitted(ReportStatus.SUBMITTED);
        when(reportMapper.selectByIdForUpdate(71L)).thenReturn(report);
        when(orderMapper.selectById(51L)).thenReturn(order(3, TechOrderType.LAB, 5));
        BusinessException missing = assertThrows(BusinessException.class,
                () -> service.review(71L, new ReviewTechReportCommand("RETURN", " ")));
        assertEquals("report.return.commentRequired", missing.getMessageKey());
        when(reportMapper.returnForRevision(any())).thenReturn(1);
        TechReportVO vo = service.review(71L, new ReviewTechReportCommand("RETURN", "补充分类"));
        assertEquals("RETURNED", vo.status()); assertEquals("补充分类", vo.reviewComment());
        verify(reportMapper).returnForRevision(report); verify(reportMapper, never()).publish(any());
        verify(reportMapper, never()).insertAlert(any());
    }
}
