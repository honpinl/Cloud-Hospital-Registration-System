package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Schedule;
import com.neusoft.his.mapper.DepartmentMapper;
import com.neusoft.his.mapper.ScheduleMapper;
import com.neusoft.his.mapper.SpecialtyCategoryMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.DepartmentVO;
import com.neusoft.his.vo.ScheduleVO;
import com.neusoft.his.vo.SpecialtyCategoryVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/** 排班号源查询（FR-01）：窗口端与公众端共享同一号源池，只返回启用排班。 */
@Service
public class ScheduleAppService {

    private final ScheduleMapper scheduleMapper;
    private final DepartmentMapper departmentMapper;
    private final SpecialtyCategoryMapper specialtyCategoryMapper;

    public ScheduleAppService(ScheduleMapper scheduleMapper, DepartmentMapper departmentMapper,
                              SpecialtyCategoryMapper specialtyCategoryMapper) {
        this.scheduleMapper = scheduleMapper;
        this.departmentMapper = departmentMapper;
        this.specialtyCategoryMapper = specialtyCategoryMapper;
    }

    public List<ScheduleVO> listAvailable(Long departmentId, Long doctorId, String workDate, String period) {
        return listAvailable(departmentId, doctorId, workDate, period, null);
    }

    public List<ScheduleVO> listAvailable(Long departmentId, Long doctorId, String workDate, String period,
                                          Long hospitalId) {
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
        return scheduleMapper.listAvailable(departmentId, doctorId, date, normalizedPeriod, hospitalId)
                .stream().map(ScheduleAppService::toVO).toList();
    }

    public List<DepartmentVO> listDepartments() {
        return listDepartments(null);
    }

    /** 公众端按院区筛选科室；不传 hospitalId 时保持旧行为返回全部启用科室（窗口端/管理端复用）。 */
    public List<DepartmentVO> listDepartments(Long hospitalId) {
        List<com.neusoft.his.domain.Department> departments = hospitalId == null
                ? departmentMapper.listEnabled()
                : departmentMapper.listEnabledByHospital(hospitalId);
        return departments.stream()
                .map(d -> new DepartmentVO(d.getId(), d.getDeptCode(), d.getDeptType(), d.getNameZh(), d.getNameEn(), d.getSpecialtyId()))
                .toList();
    }

    /** 公众分科导航目录：平面返回启用节点，前端按parentId组树并按实际科室/排班计算有号汇总。 */
    public List<SpecialtyCategoryVO> listSpecialtyCategories() {
        return specialtyCategoryMapper.listEnabled().stream()
                .map(c -> new SpecialtyCategoryVO(c.getId(), c.getParentId(), c.getCategoryCode(),
                        c.getNameZh(), c.getNameEn(), c.getLevelNo(), c.getSortNo()))
                .toList();
    }

    public static ScheduleVO toVO(Schedule s) {
        return new ScheduleVO(s.getId(), s.getDoctorId(), s.getDoctorNameZh(), s.getDoctorNameEn(),
                s.getDepartmentId(), s.getDepartmentNameZh(), s.getDepartmentNameEn(),
                DateFormats.format(s.getWorkDate()), s.getPeriod(), s.getTotalSlots(), s.getRemainingSlots(),
                s.getRegistrationFee(), Boolean.TRUE.equals(s.getEnabled()));
    }
}
