package com.option.refit.domain.schedule.rule;

import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.makeup.entity.MakeupApprovalStatus;
import com.option.refit.domain.makeup.repository.MakeupRepository;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.schedule.entity.ScheduleRuleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// 요일 규칙에서 회차(schedules)를 만들고 지운다.
@Component
@RequiredArgsConstructor
public class ScheduleRuleGenerator {

    static final int HORIZON_WEEKS = 8;

    private final ScheduleRepository scheduleRepository;
    private final MakeupRepository makeupRepository;
    private final AttendanceRepository attendanceRepository;

    // 오늘부터 8주 뒤까지 규칙 요일의 회차를 만든다.
    // 이미 있는 회차와 이미 시작한 시각은 건너뛰므로 여러 번 호출해도 안전하다.
    @Transactional
    public void generate(ScheduleRuleEntity rule) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate last = LocalDate.now().plusWeeks(HORIZON_WEEKS);

        for (LocalDate date = LocalDate.now(); !date.isAfter(last); date = date.plusDays(1)) {
            if (date.getDayOfWeek() != rule.getDayOfWeek()) {
                continue;
            }
            LocalDateTime start = date.atTime(rule.getStartTime());
            if (!start.isAfter(now) || scheduleRepository.existsByRuleIdAndStartTime(rule.getId(), start)) {
                continue;
            }
            scheduleRepository.save(ScheduleEntity.builder()
                    .classId(rule.getClassId())
                    .studentId(rule.getStudentId())
                    .startTime(start)
                    .endTime(date.atTime(rule.getEndTime()))
                    .ruleId(rule.getId())
                    .build());
        }
    }

    // 아직 시작 전인 회차만 지운다. 지난 회차와 출석 기록은 보존한다.
    // 대기·승인된 보강이 걸려 있거나 출석(결석) 기록이 있는 회차는 지우면 보강 출석이 불가능해지므로 남긴다.
    @Transactional
    public void deleteFuture(Long ruleId) {
        List<ScheduleEntity> future = scheduleRepository.findByRuleIdAndStartTimeGreaterThanEqual(ruleId, LocalDateTime.now());
        if (future.isEmpty()) {
            return;
        }

        List<Long> scheduleIds = future.stream().map(ScheduleEntity::getId).toList();
        Set<Long> keep = new HashSet<>(makeupRepository.findScheduleIdsWithActiveMakeups(
                scheduleIds, MakeupApprovalStatus.INACTIVE));
        attendanceRepository.findByScheduleIdIn(scheduleIds).stream()
                .map(Attendance::getScheduleId)
                .forEach(keep::add);

        scheduleRepository.deleteAll(future.stream()
                .filter(schedule -> !keep.contains(schedule.getId()))
                .toList());
    }
}
