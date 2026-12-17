package com.option.refit.domain.attendance.service.impl;

import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceMethod;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:attendance-cancel-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AttendanceCancelRepositoryTest {
    @Autowired AttendanceRepository repository;

    @Test void cancelledAttendanceCanBeRecordedAgain() {
        Attendance record = Attendance.builder().classId(1L).scheduleId(2L).studentId(3L)
                .attendanceDate(LocalDate.now()).status(AttendanceStatus.PRESENT).method(AttendanceMethod.NFC).build();
        repository.saveAndFlush(record);
        assertEquals(1, repository.deleteAttendanceByScheduleAndStatus(1L, 2L, List.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE)));
        repository.flush();
        assertTrue(repository.findByScheduleIdAndStudentId(2L, 3L).isEmpty());
        repository.saveAndFlush(Attendance.builder().classId(1L).scheduleId(2L).studentId(3L)
                .attendanceDate(LocalDate.now()).status(AttendanceStatus.PRESENT).method(AttendanceMethod.NFC).build());
        assertTrue(repository.findByScheduleIdAndStudentId(2L, 3L).isPresent());
    }
}
