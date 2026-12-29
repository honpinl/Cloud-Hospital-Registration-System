package com.neusoft.his.app;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * P1-B 定时任务独立Bean：通过Spring代理调用P1bAppService.settleDueNoShows()，
 * 使其@Transactional真正生效；定时和登录/查询路径都走同一个事务性服务方法。
 */
@Component
public class P1bScheduledJobs {
    private final P1bAppService p1bAppService;

    public P1bScheduledJobs(P1bAppService p1bAppService) {
        this.p1bAppService = p1bAppService;
    }

    /** 启动60秒后首次执行，此后每10分钟；登录、预约、信誉查询仍会惰性幂等结算。 */
    @Scheduled(initialDelay = 60_000L, fixedDelay = 600_000L)
    public void settleNoShows() {
        p1bAppService.settleDueNoShows();
    }
}
