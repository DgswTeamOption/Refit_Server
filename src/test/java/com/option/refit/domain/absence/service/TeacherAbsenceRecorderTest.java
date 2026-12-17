package com.option.refit.domain.absence.service;

import com.option.refit.domain.absence.entity.Absence;
import com.option.refit.domain.absence.entity.AbsenceStatus;
import com.option.refit.domain.absence.repository.AbsenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeacherAbsenceRecorderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 16);

    @Mock AbsenceRepository absenceRepository;
    @InjectMocks TeacherAbsenceRecorder recorder;

    private Absence absence(AbsenceStatus target) {
        Absence absence = Absence.builder().studentId(2L).classId(1L).absenceDate(DATE).reason("감기").build();
        if (target == AbsenceStatus.APPROVED) absence.approve();
        if (target == AbsenceStatus.REJECTED) absence.reject();
        return absence;
    }

    private void existing(Absence... absences) {
        when(absenceRepository.findByStudentIdAndClassIdAndAbsenceDateAndStatusNot(2L, 1L, DATE, AbsenceStatus.CANCELED))
                .thenReturn(List.of(absences));
    }

    @Test
    void createsApprovedAbsenceWhenNoneExists() {
        existing();

        recorder.markAbsent(2L, 1L, DATE);

        ArgumentCaptor<Absence> captor = ArgumentCaptor.forClass(Absence.class);
        verify(absenceRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(AbsenceStatus.APPROVED);
        assertThat(captor.getValue().getAbsenceDate()).isEqualTo(DATE);
        assertThat(captor.getValue().getStudentId()).isEqualTo(2L);
    }

    @Test
    void approvesPendingAbsenceInsteadOfDuplicating() {
        Absence pending = absence(AbsenceStatus.PENDING);
        existing(pending);

        recorder.markAbsent(2L, 1L, DATE);

        assertThat(pending.getStatus()).isEqualTo(AbsenceStatus.APPROVED);
        verify(absenceRepository, never()).save(any());
    }

    @Test
    void keepsAlreadyApprovedAbsence() {
        Absence approved = absence(AbsenceStatus.APPROVED);
        existing(approved);

        recorder.markAbsent(2L, 1L, DATE);

        assertThat(approved.getStatus()).isEqualTo(AbsenceStatus.APPROVED);
        verify(absenceRepository, never()).save(any());
    }

    @Test
    void cancelsApprovedAbsenceWhenMarkedPresent() {
        Absence approved = absence(AbsenceStatus.APPROVED);
        Absence rejected = absence(AbsenceStatus.REJECTED);
        existing(approved, rejected);

        recorder.cancelApproved(2L, 1L, DATE);

        assertThat(approved.getStatus()).isEqualTo(AbsenceStatus.CANCELED);
        assertThat(rejected.getStatus()).isEqualTo(AbsenceStatus.REJECTED);
    }
}
