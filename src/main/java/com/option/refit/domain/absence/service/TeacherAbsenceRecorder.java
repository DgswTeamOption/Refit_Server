package com.option.refit.domain.absence.service;

import com.option.refit.domain.absence.entity.Absence;
import com.option.refit.domain.absence.entity.AbsenceStatus;
import com.option.refit.domain.absence.repository.AbsenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

// 선생님이 출석 메뉴에서 처리한 결석·출석을 결석 기록(absences)에 맞춘다.
// 결석정보 탭, 최근 결석일, 챗봇 집계가 모두 absences의 승인된 건 기준이라 여기에 기록이 있어야 반영된다
@Component
@RequiredArgsConstructor
public class TeacherAbsenceRecorder {

    static final String TEACHER_MARKED_REASON = "선생님이 결석 처리";

    private final AbsenceRepository absenceRepository;

    // 결석 처리: 승인된 결석이 있으면 그대로 두고, 대기·반려 건은 승인으로 바꾸고, 없으면 승인된 결석을 새로 만든다
    @Transactional
    public void markAbsent(Long studentId, Long classId, LocalDate date) {
        List<Absence> existing = absenceRepository
                .findByStudentIdAndClassIdAndAbsenceDateAndStatusNot(studentId, classId, date, AbsenceStatus.CANCELED);
        if (existing.isEmpty()) {
            Absence absence = Absence.builder()
                    .studentId(studentId).classId(classId).absenceDate(date)
                    .reason(TEACHER_MARKED_REASON)
                    .build();
            absence.approve();
            absenceRepository.save(absence);
            return;
        }
        existing.stream().filter(a -> a.getStatus() != AbsenceStatus.APPROVED).forEach(Absence::approve);
    }

    // 출석·지각으로 바꾸면 그 날의 승인된 결석은 취소한다 (실제로 출석했으므로 결석 집계에서 빠져야 한다)
    @Transactional
    public void cancelApproved(Long studentId, Long classId, LocalDate date) {
        absenceRepository.findByStudentIdAndClassIdAndAbsenceDateAndStatusNot(studentId, classId, date, AbsenceStatus.CANCELED)
                .stream().filter(a -> a.getStatus() == AbsenceStatus.APPROVED).forEach(Absence::cancel);
    }
}
