package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.RegistrationChannel;
import com.neusoft.his.common.enums.RegistrationStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationTest {

    private Registration reg(RegistrationChannel channel, BigDecimal fee, LocalDateTime createdAt) {
        Registration r = new Registration();
        r.setChannel(channel);
        r.setRegistrationFee(fee);
        r.setStatus(Registration.initialStatus(channel, fee));
        r.setCreatedAt(createdAt);
        return r;
    }

    @Test
    void initialStatusFollowsChannelAndFee() {
        assertEquals(RegistrationStatus.RESERVED,
                Registration.initialStatus(RegistrationChannel.PUBLIC_SELF_SERVICE, new BigDecimal("15.00")));
        assertEquals(RegistrationStatus.WAIT_PAY,
                Registration.initialStatus(RegistrationChannel.WINDOW, new BigDecimal("10.00")));
        assertEquals(RegistrationStatus.WAIT_CONSULTATION,
                Registration.initialStatus(RegistrationChannel.WINDOW, BigDecimal.ZERO));
    }

    @Test
    void markPaidMovesWaitPayAndReservedToWaitConsultation() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 27, 10, 0);
        Registration window = reg(RegistrationChannel.WINDOW, new BigDecimal("10.00"), now);
        window.markPaid(now);
        assertEquals(RegistrationStatus.WAIT_CONSULTATION, window.getStatus());
        assertNotNull(window.getPaidAt());

        Registration online = reg(RegistrationChannel.PUBLIC_SELF_SERVICE, new BigDecimal("15.00"), now);
        online.markPaid(now);
        assertEquals(RegistrationStatus.WAIT_CONSULTATION, online.getStatus());

        Registration free = reg(RegistrationChannel.WINDOW, BigDecimal.ZERO, now);
        assertThrows(BusinessException.class, () -> free.markPaid(now));
    }

    @Test
    void cancelWindowBeforeAppointmentDateOrWithinFiveMinutes() {
        LocalDate workDate = LocalDate.of(2026, 12, 28);
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 27, 10, 0);

        // 预约日前任意时间可退
        Registration beforeDate = reg(RegistrationChannel.PUBLIC_SELF_SERVICE, new BigDecimal("15.00"), createdAt);
        beforeDate.cancel(workDate, LocalDateTime.of(2026, 12, 27, 23, 59, 59));
        assertEquals(RegistrationStatus.CANCELLED, beforeDate.getStatus());
        assertTrue(beforeDate.isQueueVoided());

        // 预约当天：挂号成功后 5 分钟内（含 5 分钟）可退，超过 5 分钟不可退
        LocalDate sameDay = LocalDate.of(2026, 12, 27);
        Registration within = reg(RegistrationChannel.WINDOW, BigDecimal.ZERO, createdAt);
        assertTrue(within.canCancel(sameDay, createdAt.plusMinutes(5)));
        within.cancel(sameDay, createdAt.plusMinutes(5));
        assertEquals(RegistrationStatus.CANCELLED, within.getStatus());

        Registration expired = reg(RegistrationChannel.WINDOW, BigDecimal.ZERO, createdAt);
        assertFalse(expired.canCancel(sameDay, createdAt.plusMinutes(5).plusSeconds(1)));
        assertThrows(BusinessException.class, () -> expired.cancel(sameDay, createdAt.plusMinutes(5).plusSeconds(1)));
        assertEquals(RegistrationStatus.WAIT_CONSULTATION, expired.getStatus());
    }

    @Test
    void pendingPayRegistrationCannotBeCancelled() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 27, 10, 0);
        Registration pending = reg(RegistrationChannel.WINDOW, new BigDecimal("10.00"), createdAt);
        assertEquals(RegistrationStatus.WAIT_PAY, pending.getStatus());
        assertFalse(pending.canCancel(LocalDate.of(2026, 12, 28), createdAt.plusSeconds(30)));
        assertThrows(BusinessException.class, () -> pending.cancel(LocalDate.of(2026, 12, 28), createdAt.plusSeconds(30)));
    }

    @Test
    void acceptAndCompleteRequireScheduledDoctor() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 27, 10, 0);
        Registration r = reg(RegistrationChannel.WINDOW, BigDecimal.ZERO, now);
        r.setId(1L);
        r.setDoctorId(3L);
        assertThrows(BusinessException.class, () -> r.accept(4L, now));
        r.accept(3L, now);
        assertEquals(RegistrationStatus.IN_CONSULTATION, r.getStatus());
        assertThrows(BusinessException.class, () -> r.cancel(LocalDate.of(2026, 12, 28), now));
        assertThrows(BusinessException.class, () -> r.complete(4L, now));
        r.complete(3L, now);
        assertEquals(RegistrationStatus.COMPLETED, r.getStatus());
    }
}
