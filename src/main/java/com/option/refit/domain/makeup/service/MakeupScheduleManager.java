package com.option.refit.domain.makeup.service;

import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.makeup.repository.MakeupRepository;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// 승인된 보강의 회차를 만들고 지운다.
@Component
@RequiredArgsConstructor
public class MakeupScheduleManager {

    // 수업 길이를 알 수 있는 회차가 하나도 없을 때 쓰는 기본 길이
    private static final Duration DEFAULT_LENGTH = Duration.ofHours(1);

    private final MakeupRepository makeupRepository;
    private final ScheduleRepository scheduleRepository;
    private final AttendanceRepository attendanceRepository;

    // 보강 날짜에 회차를 만든다. 길이는 원래 회차를 따르고, 없으면 학생의 최근 회차를 따른다.
    public void createSchedule(Makeup makeup) {
        ScheduleEntity schedule = scheduleRepository.save(ScheduleEntity.builder()
                .classId(makeup.getClassId())
                .studentId(makeup.getStudentId())
                .startTime(makeup.getMakeupTime())
                .endTime(makeup.getMakeupTime().plus(lengthOf(makeup)))
                .build());
        makeup.assignMakeupSchedule(schedule.getId());
    }

    // 원래 회차에 출석했으면 아직 시작 전인 보강을 취소하고 만들어 둔 보강 회차도 지운다.
    public void cancelUpcoming(Long scheduleId, LocalDateTime now) {
        for (Makeup makeup : makeupRepository.findByScheduleId(scheduleId)) {
            Long makeupScheduleId = makeup.getMakeupScheduleId();
            if (makeup.cancelIfUpcoming(now) && makeupScheduleId != null
                    && attendanceRepository.findByScheduleId(makeupScheduleId).isEmpty()) {
                scheduleRepository.deleteById(makeupScheduleId);
            }
        }
    }

    private Duration lengthOf(Makeup makeup) {
        Optional<ScheduleEntity> original = Optional.ofNullable(makeup.getScheduleId())
                .flatMap(scheduleRepository::findById);
        if (original.isEmpty()) {
            List<ScheduleEntity> schedules = scheduleRepository
                    .findByClassIdAndStudentIdOrderByStartTimeAsc(makeup.getClassId(), makeup.getStudentId());
            original = schedules.stream().reduce((first, second) -> second);
        }
        return original
                .map(s -> Duration.between(s.getStartTime(), s.getEndTime()))
                .orElse(DEFAULT_LENGTH);
    }
}
