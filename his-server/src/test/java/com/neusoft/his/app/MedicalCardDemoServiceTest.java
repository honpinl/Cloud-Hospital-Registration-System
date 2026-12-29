package com.neusoft.his.app;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.vo.MedicalCardReadVO;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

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
}
