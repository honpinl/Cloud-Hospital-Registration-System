package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Department;
import com.neusoft.his.domain.Schedule;
import com.neusoft.his.mapper.DepartmentMapper;
import com.neusoft.his.mapper.ScheduleMapper;
import com.neusoft.his.mapper.SpecialtyCategoryMapper;
import com.neusoft.his.vo.DepartmentVO;
import com.neusoft.his.vo.ScheduleVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleAppServiceTest {

    @Mock private ScheduleMapper scheduleMapper;
    @Mock private DepartmentMapper departmentMapper;
    @Mock private SpecialtyCategoryMapper specialtyCategoryMapper;
    @InjectMocks private ScheduleAppService service;

    @Test
    void listAvailablePassesRealHospitalFilterAndMapsHospitalFields() {
        Schedule s = new Schedule();
        s.setId(1001L);
        s.setDoctorId(101L);
        s.setDoctorNameZh("教学医生001");
        s.setDoctorNameEn("Teaching Doctor 001");
        s.setDepartmentId(101L);
        s.setDepartmentNameZh("心血管内科");
        s.setDepartmentNameEn("Cardiology");
        s.setWorkDate(LocalDate.of(2026, 12, 30));
        s.setPeriod("AM");
        s.setTotalSlots(20);
        s.setRemainingSlots(18);
        s.setRegistrationFee(new BigDecimal("15.00"));
        s.setEnabled(true);
        s.setRealHospitalId(1L);
        s.setRealDepartmentId(3L);
        s.setRealHospitalNameZh("成都市龙泉驿区第一人民医院");
        s.setRealHospitalNameEn("Chengdu Longquanyi District First People's Hospital");
        when(scheduleMapper.listAvailable(null, null, LocalDate.of(2026, 12, 30), "AM", 1L)).thenReturn(List.of(s));

        List<ScheduleVO> result = service.listAvailable(null, null, "2026-12-30", "am", 1L);

        verify(scheduleMapper).listAvailable(null, null, LocalDate.of(2026, 12, 30), "AM", 1L);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).realHospitalId()).isEqualTo(1L);
        assertThat(result.get(0).realDepartmentId()).isEqualTo(3L);
        assertThat(result.get(0).realHospitalNameZh()).isEqualTo("成都市龙泉驿区第一人民医院");
        assertThat(result.get(0).realHospitalNameEn()).contains("Longquanyi");
        assertThat(result.get(0).remainingSlots()).isEqualTo(18);
    }

    @Test
    void listAvailableRejectsInvalidPeriodAndDate() {
        assertThatThrownBy(() -> service.listAvailable(null, null, null, "NIGHT", null))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("generic.badRequest");
        assertThatThrownBy(() -> service.listAvailable(null, null, "2026/12/30", null, null))
                .isInstanceOf(BusinessException.class)
                .extracting("messageKey").isEqualTo("generic.badRequest");
    }

    @Test
    void listDepartmentsFiltersByRealHospitalAndMapsCategory() {
        Department d = new Department();
        d.setId(101L);
        d.setDeptCode("LQ1-01");
        d.setDeptType("CLINICAL");
        d.setNameZh("神经内科");
        d.setNameEn("Neurology");
        d.setRealHospitalId(1L);
        d.setRealDepartmentId(1L);
        d.setCategoryZh("内科");
        d.setCategoryEn("Internal Medicine");
        when(departmentMapper.listEnabledBooking(1L)).thenReturn(List.of(d));

        List<DepartmentVO> result = service.listDepartments(1L);

        verify(departmentMapper).listEnabledBooking(1L);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).realHospitalId()).isEqualTo(1L);
        assertThat(result.get(0).realDepartmentId()).isEqualTo(1L);
        assertThat(result.get(0).categoryZh()).isEqualTo("内科");
        assertThat(result.get(0).categoryEn()).isEqualTo("Internal Medicine");
        assertThat(result.get(0).deptCode()).isEqualTo("LQ1-01");
    }
}
