package com.neusoft.his.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 启动时与运行期间定时补齐教学模拟号源（今天起 14 天内），避免相对日期种子在数日后过期导致无可预约号源。
 * 只补缺失日期，不改动既有排班/挂号/停诊；属于教学演示数据维护，不是医院真实排班同步。
 */
@Component
public class TeachingScheduleJobs implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(TeachingScheduleJobs.class);

    private final TeachingScheduleAppService teachingScheduleAppService;

    public TeachingScheduleJobs(TeachingScheduleAppService teachingScheduleAppService) {
        this.teachingScheduleAppService = teachingScheduleAppService;
    }

    @Override
    public void run(ApplicationArguments args) {
        int inserted = teachingScheduleAppService.ensureRollingSchedules();
        LOGGER.info("Teaching rolling schedules ensured at startup: {} new slot row(s)", inserted);
    }

    /** 启动后每 1 小时检查一次（启动时已立即执行）；跨天后自动补齐新的一天。 */
    @Scheduled(initialDelay = 3_600_000L, fixedDelay = 3_600_000L)
    public void rollForward() {
        int inserted = teachingScheduleAppService.ensureRollingSchedules();
        if (inserted > 0) {
            LOGGER.info("Teaching rolling schedules extended: {} new slot row(s)", inserted);
        }
    }
}
