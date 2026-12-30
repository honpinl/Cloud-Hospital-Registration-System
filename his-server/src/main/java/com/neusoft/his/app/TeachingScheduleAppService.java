package com.neusoft.his.app;

import com.neusoft.his.mapper.ScheduleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 教学模拟号源滚动维护：为已关联龙泉驿区真实医院的启用教学科室医生，
 * 补齐“今天起 14 天内”尚无人排班的日期（每天一个时段，按 2026-12-29 起单双日交替上午/下午，每场 20 个号源）。
 * 仅补缺失日期，不修改已有排班的余号、价格、停诊状态或管理员手工调整；新排班挂号费沿用该医生最近一条排班的价格。
 * 医生、排班与号源均为教学模拟数据，不代表医院真实出诊。
 */
@Service
public class TeachingScheduleAppService {

    public static final int ROLLING_DAYS = 14;

    private final ScheduleMapper scheduleMapper;

    public TeachingScheduleAppService(ScheduleMapper scheduleMapper) {
        this.scheduleMapper = scheduleMapper;
    }

    @Transactional
    public int ensureRollingSchedules() {
        int inserted = 0;
        for (int offset = 0; offset < ROLLING_DAYS; offset++) {
            inserted += scheduleMapper.ensureRollingScheduleForOffset(offset);
        }
        return inserted;
    }
}
