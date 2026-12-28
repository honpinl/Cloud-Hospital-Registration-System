package com.neusoft.his.ai.ratelimit;

import com.neusoft.his.ai.config.AiProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单实例内存滑动窗口限流：默认每客户端每分钟最多 10 次。
 * 仅用于教学演示的轻量接口级限流，不引入 Redis/MQ；多实例部署需另行设计。
 */
@Component
public class AiRateLimiter {

    private static final long DEFAULT_WINDOW_MILLIS = 60_000L;

    private final int limitPerWindow;
    private final long windowMillis;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    @Autowired
    public AiRateLimiter(AiProperties properties) {
        this(properties.getRateLimitPerMinute(), DEFAULT_WINDOW_MILLIS);
    }

    public AiRateLimiter(int limitPerWindow, long windowMillis) {
        this.limitPerWindow = limitPerWindow;
        this.windowMillis = windowMillis;
    }

    /**
     * 尝试获取一次配额。limitPerWindow <= 0 视为关闭限流（仅测试/特殊演示）。
     */
    public boolean tryAcquire(String clientKey) {
        if (limitPerWindow <= 0) {
            return true;
        }
        String key = (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey;
        Deque<Long> bucket = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        synchronized (bucket) {
            while (!bucket.isEmpty() && now - bucket.peekFirst() >= windowMillis) {
                bucket.pollFirst();
            }
            if (bucket.size() >= limitPerWindow) {
                return false;
            }
            bucket.addLast(now);
            return true;
        }
    }

    public int getLimitPerWindow() {
        return limitPerWindow;
    }

    /** 仅供自动化测试清理状态。 */
    public void reset() {
        buckets.clear();
    }
}
