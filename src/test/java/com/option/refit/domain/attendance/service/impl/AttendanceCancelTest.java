package com.option.refit.domain.attendance.service.impl;

import com.option.refit.domain.absence.service.TeacherAbsenceRecorder;
import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.makeup.service.MakeupScheduleManager;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRepository;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.error.attendanceError.exception.AbsenceAlreadyRecordedException;
import com.option.refit.global.error.classError.exception.ClassAccessDeniedException;
import com.option.refit.global.jwt.JwtPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttendanceCancelTest {
    @Mock AttendanceRepository attendance;
    @Mock ScheduleRepository schedules;
    @Mock ClassRoomAccessValidator access;
    @Mock MakeupScheduleManager makeup;
    @Mock TeacherAbsenceRecorder absence;
    @InjectMocks AttendanceMarkServiceImpl service;

    @Test void studentCanCancelOwnAttendance() {
        when(schedules.findByIdAndClassId(3L, 1L)).thenReturn(Optional.of(ScheduleEntity.builder().studentId(2L).build()));
        when(attendance.deleteAttendanceByScheduleAndStatus(1L, 3L, List.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE))).thenReturn(1);
        service.cancelAttendance(new JwtPrincipal(2L, Role.STUDENT), 1L, 3L);
        verify(access).requireMember(1L, 2L);
        verifyNoInteractions(makeup, absence);
    }

    @Test void studentCannotCancelAnotherStudentsAttendance() {
        when(schedules.findByIdAndClassId(3L, 1L)).thenReturn(Optional.of(ScheduleEntity.builder().studentId(4L).build()));
        assertThrows(ClassAccessDeniedException.class, () -> service.cancelAttendance(new JwtPrincipal(2L, Role.STUDENT), 1L, 3L));
        verifyNoInteractions(attendance);
    }

    @Test void teacherCanCancelButAbsenceCannotBeRemoved() {
        when(schedules.findByIdAndClassId(3L, 1L)).thenReturn(Optional.of(ScheduleEntity.builder().studentId(2L).build()));
        when(attendance.findByScheduleId(3L)).thenReturn(Optional.of(Attendance.builder().status(AttendanceStatus.ABSENT).build()));
        assertThrows(AbsenceAlreadyRecordedException.class, () -> service.cancelAttendance(new JwtPrincipal(5L, Role.TEACHER), 1L, 3L));
        verify(access).requireTeacher(1L, 5L);
    }
}
