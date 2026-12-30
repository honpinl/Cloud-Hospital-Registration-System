package com.neusoft.his.auth;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 不透明令牌会话（仅存令牌 -> 通道+账号Id+过期时间；单实例内存，多实例部署需共享会话存储）。
 * 每次请求重新加载账号状态与角色，确保停用/角色变更立即生效（NFR-02）。
 * 令牌默认 24 小时过期，并周期性清理过期条目，避免长期运行无界增长。
 */
@Service
public class AuthSessionService {

    /** 单次登录会话有效期（毫秒）：24 小时。 */
    static final long TOKEN_TTL_MILLIS = 24L * 60 * 60 * 1000;

    public record TokenRef(Long accountId, String channel, long expiresAt) {
    }

    private final Map<String, TokenRef> tokens = new ConcurrentHashMap<>();
    private final AtomicLong issuedCount = new AtomicLong();

    public String issue(Long accountId, String channel) {
        long now = System.currentTimeMillis();
        String token = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, new TokenRef(accountId, channel, now + TOKEN_TTL_MILLIS));
        // 每 256 次签发或会话表超过 5000 条时清理过期令牌，避免内存长期累积。
        if ((issuedCount.incrementAndGet() & 0xFF) == 0 || tokens.size() > 5000) {
            purgeExpired(now);
        }
        return token;
    }

    public TokenRef resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        TokenRef ref = tokens.get(token);
        if (ref == null) {
            return null;
        }
        if (ref.expiresAt() <= System.currentTimeMillis()) {
            tokens.remove(token, ref);
            return null;
        }
        return ref;
    }

    public void revoke(String token) {
        if (token != null) {
            tokens.remove(token);
        }
    }

    /** 使某个账号在指定通道下的全部令牌失效（如忘记密码重置成功后）。 */
    public void revokeAccountSessions(Long accountId, String channel) {
        if (accountId == null || channel == null) {
            return;
        }
        tokens.entrySet().removeIf(entry -> {
            TokenRef ref = entry.getValue();
            return ref != null && accountId.equals(ref.accountId()) && channel.equals(ref.channel());
        });
    }

    private void purgeExpired(long now) {
        tokens.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
    }
}
