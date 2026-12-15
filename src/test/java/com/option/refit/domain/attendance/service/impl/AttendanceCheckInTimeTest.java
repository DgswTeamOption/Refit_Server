package com.option.refit.domain.attendance.service.impl;

import com.option.refit.domain.attendance.entity.AttendanceStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AttendanceCheckInTimeTest {
    @Test
    void acceptsThirtyMinutesOnEitherSideOfStart() {
        AttendanceCheckInServiceImpl service = new AttendanceCheckInServiceImpl(null, null, null, null);
        ReflectionTestUtils.setField(service, "earlyMinutes", 30L);
        ReflectionTestUtils.setField(service, "afterStartMinutes", 30L);
        ReflectionTestUtils.setField(service, "lateAfterMinutes", 10L);
        LocalDateTime start = LocalDateTime.of(2026, 12, 15, 17, 0);

        assertNull(service.judge(start, start.minusMinutes(30).minusNanos(1)));
        assertEquals(AttendanceStatus.PRESENT, service.judge(start, start.minusMinutes(30)));
        assertEquals(AttendanceStatus.PRESENT, service.judge(start, start.plusMinutes(10)));
        assertEquals(AttendanceStatus.LATE, service.judge(start, start.plusMinutes(10).plusNanos(1)));
        assertEquals(AttendanceStatus.LATE, service.judge(start, start.plusMinutes(30)));
        assertNull(service.judge(start, start.plusMinutes(30).plusNanos(1)));
    }
}
