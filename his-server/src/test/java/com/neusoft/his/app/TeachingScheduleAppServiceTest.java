package com.neusoft.his.app;

import com.neusoft.his.mapper.ScheduleMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeachingScheduleAppServiceTest {

    @Mock private ScheduleMapper scheduleMapper;
    @InjectMocks private TeachingScheduleAppService service;

    @Test
    void ensureRollingSchedulesCoversTodayAndNext13DaysAndSumsInsertedRows() {
        when(scheduleMapper.ensureRollingScheduleForOffset(0)).thenReturn(4);
        when(scheduleMapper.ensureRollingScheduleForOffset(1)).thenReturn(1);
        for (int offset = 2; offset < TeachingScheduleAppService.ROLLING_DAYS; offset++) {
            when(scheduleMapper.ensureRollingScheduleForOffset(offset)).thenReturn(0);
        }

        int inserted = service.ensureRollingSchedules();

        assertThat(inserted).isEqualTo(5);
        for (int offset = 0; offset < TeachingScheduleAppService.ROLLING_DAYS; offset++) {
            verify(scheduleMapper, times(1)).ensureRollingScheduleForOffset(offset);
        }
    }
}
