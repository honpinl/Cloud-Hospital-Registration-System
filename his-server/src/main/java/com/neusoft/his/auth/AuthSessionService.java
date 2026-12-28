package com.neusoft.his.auth;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 不透明令牌会话（仅存令牌 -> 通道+账号Id）。
 * 每次请求重新加载账号状态与角色，确保停用/角色变更立即生效（NFR-02）。
 */
@Service
public class AuthSessionService {

    public record TokenRef(Long accountId, String channel) {
    }

    private final Map<String, TokenRef> tokens = new ConcurrentHashMap<>();

    public String issue(Long accountId, String channel) {
        String token = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, new TokenRef(accountId, channel));
        return token;
    }

    public TokenRef resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return tokens.get(token);
    }

    public void revoke(String token) {
        if (token != null) {
            tokens.remove(token);
        }
    }
}
