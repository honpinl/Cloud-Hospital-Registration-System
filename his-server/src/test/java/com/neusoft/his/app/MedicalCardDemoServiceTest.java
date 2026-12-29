package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.vo.MedicalCardReadVO;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MedicalCardDemoServiceTest {

    private final MedicalCardDemoService service = new MedicalCardDemoService();

    @Test
    void successfulReadIssuesOpaqueOneTimeTokenThatCanBeConsumedOnce() {
        MedicalCardReadVO read = service.read(2L, "SUCCESS");
        assertTrue(read.demo());
        assertTrue(read.success());
        assertNotNull(read.authorizationToken());
        assertTrue(read.authorizationToken().startsWith("MED-DEMO-"));
        assertTrue(read.maskedCardNo().contains("****"));
        assertEquals("demo.medicalCard.readSuccess", read.messageKey());
        assertDoesNotThrow(() -> service.consume(2L, read.authorizationToken(), LocalDateTime.now()));
        BusinessException reused = assertThrows(BusinessException.class,
                () -> service.consume(2L, read.authorizationToken(), LocalDateTime.now()));
        assertEquals("settlement.medicalCard.verificationRequired", reused.getMessageKey());
    }

    @Test
    void failedReadDoesNotIssueAuthorizationAndWrongCashierCannotConsumeIt() {
        MedicalCardReadVO failed = service.read(2L, "FAILURE");
        assertFalse(failed.success());
        assertNull(failed.authorizationToken());
        assertEquals("demo.medicalCard.readFailed", failed.messageKey());
        BusinessException missing = assertThrows(BusinessException.class,
                () -> service.consume(2L, "forged-or-missing", LocalDateTime.now()));
        assertEquals("settlement.medicalCard.verificationRequired", missing.getMessageKey());

        MedicalCardReadVO good = service.read(2L, null);
        BusinessException other = assertThrows(BusinessException.class,
                () -> service.consume(999L, good.authorizationToken(), LocalDateTime.now()));
        assertEquals("settlement.medicalCard.notOwner", other.getMessageKey());
        // 其他收费员尝试消费失败后不得吞掉真正收费员的有效授权。
        assertDoesNotThrow(() -> service.consume(2L, good.authorizationToken(), LocalDateTime.now()));
    }

    @Test
    void authorizationExpiresAfterTwoMinutesAndInvalidScenarioIsRejected() {
        MedicalCardReadVO good = service.read(2L, "SUCCESS");
        BusinessException expired = assertThrows(BusinessException.class,
                () -> service.consume(2L, good.authorizationToken(), LocalDateTime.now().plusSeconds(121)));
        assertEquals("settlement.medicalCard.expired", expired.getMessageKey());
        BusinessException invalid = assertThrows(BusinessException.class, () -> service.read(2L, "MAYBE"));
        assertEquals("demo.medicalCard.invalidScenario", invalid.getMessageKey());
    }

    @Test
    void authorizationIsRestoredWhenChargeTransactionRollsBackSoItCanBeReusedAfterFailure() {
        MedicalCardDemoService scoped = new MedicalCardDemoService();
        MedicalCardReadVO read = scoped.read(2L, "SUCCESS");
        LocalDateTime now = LocalDateTime.now();
        TransactionSynchronizationManager.initSynchronization();
        try {
            scoped.consume(2L, read.authorizationToken(), now);
            // 事务进行中令牌被占用：并发第二笔收费不能重复使用同一授权。
            BusinessException inFlight = assertThrows(BusinessException.class,
                    () -> scoped.consume(2L, read.authorizationToken(), now));
            assertEquals("settlement.medicalCard.verificationRequired", inFlight.getMessageKey());
            List<TransactionSynchronization> synchronizations = TransactionSynchronizationManager.getSynchronizations();
            synchronizations.forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        // 收费失败回滚后：同一令牌在有效期内可再次使用。
        assertDoesNotThrow(() -> scoped.consume(2L, read.authorizationToken(), LocalDateTime.now()));
    }

    @Test
    void authorizationStaysConsumedOnlyAfterTransactionCommits() {
        MedicalCardDemoService scoped = new MedicalCardDemoService();
        MedicalCardReadVO read = scoped.read(2L, "SUCCESS");
        LocalDateTime now = LocalDateTime.now();
        TransactionSynchronizationManager.initSynchronization();
        try {
            scoped.consume(2L, read.authorizationToken(), now);
            List<TransactionSynchronization> synchronizations = TransactionSynchronizationManager.getSynchronizations();
            synchronizations.forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        BusinessException reused = assertThrows(BusinessException.class,
                () -> scoped.consume(2L, read.authorizationToken(), LocalDateTime.now()));
        assertEquals("settlement.medicalCard.verificationRequired", reused.getMessageKey());
    }
}
