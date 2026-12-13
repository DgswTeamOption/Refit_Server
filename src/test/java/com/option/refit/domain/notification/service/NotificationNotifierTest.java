package com.option.refit.domain.notification.service;

import com.option.refit.domain.absence.entity.Absence;
import com.option.refit.domain.classroom.repository.ClassRoomMemberRepository;
import com.option.refit.domain.classroom.repository.ClassRoomRepository;
import com.option.refit.domain.classroom.entity.ClassRoomEntity;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.notification.entity.NotificationType;
import com.option.refit.domain.user.entity.User;
import com.option.refit.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationNotifierTest {

    @Mock private NotificationSendService sendService;
    @Mock private UserRepository userRepository;
    @Mock private ClassRoomRepository classRoomRepository;
    @Mock private ClassRoomMemberRepository memberRepository;

    private NotificationNotifier notifier;

    @BeforeEach
    void setUp() {
        notifier = new NotificationNotifier(sendService, userRepository, classRoomRepository, memberRepository);
    }

    @Test
    void 결석을_신청하면_선생님에게_알림이_간다() {
        User teacher = mock(User.class);
        when(teacher.getId()).thenReturn(1L);
        ClassRoomEntity classRoom = mock(ClassRoomEntity.class);
        when(classRoom.getTeacher()).thenReturn(teacher);
        when(classRoomRepository.findById(10L)).thenReturn(Optional.of(classRoom));
        User student = mock(User.class);
        when(student.getName()).thenReturn("김학생");
        when(userRepository.findByIdAndDeletedAtIsNull(2L)).thenReturn(Optional.of(student));

        Absence absence = Absence.builder().studentId(2L).classId(10L)
                .absenceDate(LocalDate.of(2026, 12, 20)).reason("병원").build();
        notifier.absenceRequested(absence);

        verify(sendService).send(1L, 2L, 1L, "김학생 학생이 2026-12-20 결석을 신청했습니다",
                NotificationType.ABSENCE_REQUESTED);
    }

    @Test
    void 보강을_승인하면_학생에게_알림이_간다() {
        Makeup makeup = Makeup.builder().studentId(2L).teacherId(1L).classId(10L)
                .makeupTime(LocalDateTime.of(2026, 12, 22, 19, 0)).build();

        notifier.makeupProcessed(makeup, true);

        verify(sendService).send(1L, 2L, 2L, "2026-12-22 19:00 보강 신청이 승인되었습니다",
                NotificationType.MAKEUP_APPROVED);
    }

    @Test
    void 결석을_반려하면_학생에게_반려_알림이_간다() {
        User teacher = mock(User.class);
        when(teacher.getId()).thenReturn(1L);
        ClassRoomEntity classRoom = mock(ClassRoomEntity.class);
        when(classRoom.getTeacher()).thenReturn(teacher);
        when(classRoomRepository.findById(10L)).thenReturn(Optional.of(classRoom));

        Absence absence = Absence.builder().studentId(2L).classId(10L)
                .absenceDate(LocalDate.of(2026, 12, 20)).reason("병원").build();
        notifier.absenceProcessed(absence, false);

        verify(sendService).send(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(2L),
                org.mockito.ArgumentMatchers.eq(2L), contains("반려"), org.mockito.ArgumentMatchers.eq(NotificationType.ABSENCE_REJECTED));
    }
}
