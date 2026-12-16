package com.option.refit.domain.notification.reminder;

import com.option.refit.domain.absence.entity.AbsenceStatus;
import com.option.refit.domain.absence.repository.AbsenceRepository;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.notification.service.NotificationNotifier;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class AbsenceAlertSender {

    private final ScheduleRepository scheduleRepository;
    private final AttendanceRepository attendanceRepository;
    private final AbsenceRepository absenceRepository;
    private final ClassRoomAccessValidator accessValidator;
    private final NotificationNotifier notifier;

    @Transactional
    public void send(Long scheduleId, LocalDateTime now) {
        if (scheduleRepository.claimAbsenceCheck(scheduleId, now) == 0) {
            return;
        }
        ScheduleEntity schedule = scheduleRepository.findById(scheduleId).orElseThrow();
        boolean recorded = attendanceRepository
                .findByScheduleIdAndStudentId(scheduleId, schedule.getStudentId())
                .isPresent();
        boolean excused = absenceRepository.existsByStudentIdAndClassIdAndAbsenceDateAndStatus(
                schedule.getStudentId(), schedule.getClassId(),
                schedule.getStartTime().toLocalDate(), AbsenceStatus.APPROVED);

        if (!recorded && !excused
                && accessValidator.isActiveMember(schedule.getClassId(), schedule.getStudentId())) {
            notifier.attendanceMissing(schedule);
        }
    }
}
