package com.neusoft.his.mapper;

import com.neusoft.his.domain.TechReport;
import com.neusoft.his.domain.TechReportAlert;
import com.neusoft.his.domain.TechReportEvent;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TechReportMapper {
    int insert(TechReport report);
    TechReport selectById(@Param("id") Long id);
    TechReport selectByIdForUpdate(@Param("id") Long id);
    List<TechReport> listByOrderId(@Param("orderId") Long orderId);
    Integer selectMaxVersion(@Param("orderId") Long orderId);
    TechReport selectPublishedByOrderId(@Param("orderId") Long orderId);
    int updateDraft(TechReport report);
    int submit(TechReport report);
    int returnForRevision(TechReport report);
    int publish(TechReport report);
    int supersedePublished(@Param("orderId") Long orderId, @Param("exceptId") Long exceptId);

    int insertEvent(TechReportEvent event);
    List<TechReportEvent> listEvents(@Param("reportId") Long reportId);

    int insertAlert(TechReportAlert alert);
    TechReportAlert selectAlertByIdForUpdate(@Param("id") Long id);
    TechReportAlert selectPendingAlertByOrderId(@Param("orderId") Long orderId);
    List<TechReportAlert> listAlertsByDoctor(@Param("doctorId") Long doctorId, @Param("status") String status);
    int acknowledgeAlert(@Param("id") Long id, @Param("doctorId") Long doctorId,
                         @Param("disposition") String disposition, @Param("now") LocalDateTime now);
}
