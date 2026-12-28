package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Schedule;
import com.neusoft.his.mapper.DepartmentMapper;
import com.neusoft.his.mapper.ScheduleMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.DepartmentVO;
import com.neusoft.his.vo.ScheduleVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/** 排班号源查询（FR-01）：窗口端与公众端共享同一号源池，只返回启用排班。 */
@Service
public class ScheduleAppService {

    private final ScheduleMapper scheduleMapper;
    private final DepartmentMapper departmentMapper;

    public ScheduleAppService(ScheduleMapper scheduleMapper, DepartmentMapper departmentMapper) {
        this.scheduleMapper = scheduleMapper;
        this.departmentMapper = departmentMapper;
    }

    public List<ScheduleVO> listAvailable(Long departmentId, Long doctorId, String workDate, String period) {
        LocalDate date = null;
        if (workDate != null && !workDate.isBlank()) {
            date = DateFormats.parseDateOrNull(workDate);
            if (date == null) {
                throw BusinessException.badRequest("generic.badRequest");
            }
        }
        String normalizedPeriod = null;
        if (period != null && !period.isBlank()) {
            normalizedPeriod = period.trim().toUpperCase();
            if (!"AM".equals(normalizedPeriod) && !"PM".equals(normalizedPeriod)) {
                throw BusinessException.badRequest("generic.badRequest");
            }
        }
        return scheduleMapper.listAvailable(departmentId, doctorId, date, normalizedPeriod)
                .stream().map(ScheduleAppService::toVO).toList();
    }

    public List<DepartmentVO> listDepartments() {
        return departmentMapper.listEnabled().stream()
                .map(d -> new DepartmentVO(d.getId(), d.getDeptCode(), d.getDeptType(), d.getNameZh(), d.getNameEn()))
                .toList();
    }

    public static ScheduleVO toVO(Schedule s) {
        return new ScheduleVO(s.getId(), s.getDoctorId(), s.getDoctorNameZh(), s.getDoctorNameEn(),
                s.getDepartmentId(), s.getDepartmentNameZh(), s.getDepartmentNameEn(),
                DateFormats.format(s.getWorkDate()), s.getPeriod(), s.getTotalSlots(), s.getRemainingSlots(),
                s.getRegistrationFee(), Boolean.TRUE.equals(s.getEnabled()));
    }
}
