package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.vo.MedicalCardReadVO;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * P1-A 医保卡模拟读卡授权。不接真实医保/读卡器，不保存或传输真实卡片数据。
 * 读卡“成功”只生成绑定当班收费员、120秒有效、仅可消费一次的随机令牌；实际收费仍须提交该令牌。
 */
@Service
public class MedicalCardDemoService {
    private static final int TOKEN_TTL_SECONDS = 120;
    private final Map<String, Grant> grants = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public MedicalCardReadVO read(Long cashierId, String scenario) {
        String normalized = scenario == null || scenario.isBlank() ? "SUCCESS" : scenario.trim().toUpperCase();
        LocalDateTime now = LocalDateTime.now();
        grants.entrySet().removeIf(entry -> !entry.getValue().expiresAt.isAfter(now));
        if ("FAILURE".equals(normalized)) {
            return new MedicalCardReadVO(true, false, normalized, null, null, null, null,
                    "demo.medicalCard.readFailed", null);
        }
        if (!"SUCCESS".equals(normalized)) {
            throw BusinessException.badRequest("demo.medicalCard.invalidScenario");
        }
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        String token = "MED-DEMO-" + HexFormat.of().formatHex(bytes);
        LocalDateTime expiresAt = now.plusSeconds(TOKEN_TTL_SECONDS);
        grants.put(token, new Grant(cashierId, expiresAt));
        return new MedicalCardReadVO(true, true, normalized, "医保电子凭证（演示）",
                "Medical insurance e-card (demo)", "**** **** **** 2026", token,
                "demo.medicalCard.readSuccess", DateFormats.format(expiresAt));
    }

    /**
     * 在收费事务写入任何业务状态之前调用。失败抛业务异常且不产生收费、处方/医技状态或库存副作用。
     * 一次性令牌消费后不可重用；绑定当前收费员且过期失效。
     */
    public synchronized void consume(Long cashierId, String token, LocalDateTime now) {
        if (token == null || token.isBlank()) {
            throw BusinessException.badRequest("settlement.medicalCard.verificationRequired");
        }
        Grant grant = grants.get(token.trim());
        if (grant == null) {
            throw BusinessException.badRequest("settlement.medicalCard.verificationRequired");
        }
        if (!grant.expiresAt.isAfter(now)) {
            grants.remove(token.trim());
            throw BusinessException.badRequest("settlement.medicalCard.expired");
        }
        if (!grant.cashierId.equals(cashierId)) {
            throw BusinessException.forbidden("settlement.medicalCard.notOwner");
        }
        grants.remove(token.trim());
    }

    private record Grant(Long cashierId, LocalDateTime expiresAt) {
    }
}
