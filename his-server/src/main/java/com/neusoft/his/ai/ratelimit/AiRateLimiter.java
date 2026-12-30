package com.neusoft.his.ai.ratelimit;

import com.neusoft.his.ai.config.AiProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 单实例内存滑动窗口限流：默认每客户端每分钟最多 10 次。
 * 仅用于教学演示的轻量接口级限流，不引入 Redis/MQ；多实例部署需另行设计。
 * 周期性清理已过期客户端桶，避免大量不同 IP 造成内存无界增长。
 */
@Component
public class AiRateLimiter {

    private static final long DEFAULT_WINDOW_MILLIS = 60_000L;

    private final int limitPerWindow;
    private final long windowMillis;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();
    private final AtomicLong acquireCount = new AtomicLong();
    private final AtomicLong lastSweepAt = new AtomicLong(System.currentTimeMillis());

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
        long now = System.currentTimeMillis();
        maybeSweep(now);
        Deque<Long> bucket = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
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

    /** 当前仍被跟踪的客户端桶数量（供测试验证清理效果）。 */
    int trackedClientCount() {
        return buckets.size();
    }

    private void maybeSweep(long now) {
        long n = acquireCount.incrementAndGet();
        long last = lastSweepAt.get();
        // 每 256 次请求或距上次清理超过一个窗口时触发一次过期桶清理。
        if ((n & 0xFF) != 0 && now - last < windowMillis) {
            return;
        }
        if (!lastSweepAt.compareAndSet(last, now)) {
            return;
        }
        for (Map.Entry<String, Deque<Long>> entry : buckets.entrySet()) {
            Deque<Long> bucket = entry.getValue();
            boolean empty;
            synchronized (bucket) {
                while (!bucket.isEmpty() && now - bucket.peekFirst() >= windowMillis) {
                    bucket.pollFirst();
                }
                empty = bucket.isEmpty();
            }
            if (empty) {
                buckets.remove(entry.getKey(), bucket);
            }
        }
    }

    /** 仅供自动化测试清理状态。 */
    public void reset() {
        buckets.clear();
        acquireCount.set(0);
        lastSweepAt.set(System.currentTimeMillis());
    }
}
