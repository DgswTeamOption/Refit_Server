package com.option.refit.domain.schedule.service.impl;

import com.option.refit.domain.absence.entity.Absence;
import com.option.refit.domain.absence.entity.AbsenceStatus;
import com.option.refit.domain.absence.repository.AbsenceRepository;
import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.makeup.entity.MakeupApprovalStatus;
import com.option.refit.domain.makeup.repository.MakeupRepository;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.schedule.dto.ScheduleResponse;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRepository;
import com.option.refit.domain.schedule.service.ScheduleGetService;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.error.scheduleError.exception.InvalidDateFormatException;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ScheduleGetServiceImpl implements ScheduleGetService {

    private final ScheduleRepository scheduleRepository;
    private final ClassRoomAccessValidator accessValidator;
    private final AttendanceRepository attendanceRepository;
    private final AbsenceRepository absenceRepository;
    private final MakeupRepository makeupRepository;

    @Override
    public List<ScheduleResponse> getSchedulesByClass(JwtPrincipal principal, Long classId) {
        accessValidator.requireTeacherOrMember(classId, principal.userId());

        // 학생은 본인 일정만, 담당 교사는 수업 전체 일정 조회
        List<ScheduleEntity> schedules = principal.role() == Role.STUDENT
                ? scheduleRepository.findByClassIdAndStudentIdOrderByStartTimeAsc(classId, principal.userId())
                : scheduleRepository.findByClassIdOrderByStartTimeAsc(classId);

        return schedules.stream()
                .map(ScheduleResponse::new)
                .collect(Collectors.toList());
    }

    @Override
    public List<ScheduleResponse> getMonthlyCalendar(JwtPrincipal principal, Long classId, int year, int month) {
        accessValidator.requireTeacherOrMember(classId, principal.userId());

        if (year < 1 || year > 9999 || month < 1 || month > 12) {
            throw new InvalidDateFormatException();
        }

        YearMonth yearMonth = YearMonth.of(year, month);
        LocalDateTime start = yearMonth.atDay(1).atStartOfDay();
        LocalDateTime end = yearMonth.atEndOfMonth().atTime(LocalTime.MAX);

        Long studentId = visibleStudentId(principal);
        List<ScheduleEntity> schedules = scheduleRepository.findMonthlySchedules(classId, studentId, start, end);
        if (schedules.isEmpty()) {
            return List.of();
        }

        // 캘린더에 색을 입히려고 출석·결석 신청·보강 상태를 한 번씩만 조회해서 붙인다
        Map<Long, AttendanceStatus> attendances = attendanceRepository
                .findByScheduleIdIn(schedules.stream().map(ScheduleEntity::getId).toList())
                .stream().collect(Collectors.toMap(Attendance::getScheduleId, Attendance::getStatus, (a, b) -> a));

        Map<String, AbsenceStatus> absences = new HashMap<>();
        for (Absence absence : absenceRepository.search(classId, null, yearMonth.atDay(1), yearMonth.atEndOfMonth())) {
            if ((studentId == null || absence.getStudentId().equals(studentId))
                    && (absence.getStatus() == AbsenceStatus.PENDING || absence.getStatus() == AbsenceStatus.APPROVED)) {
                absences.put(absence.getStudentId() + "_" + absence.getAbsenceDate(), absence.getStatus());
            }
        }

        Map<Long, MakeupApprovalStatus> makeupsByOriginal = new HashMap<>();
        Set<Long> makeupScheduleIds = new HashSet<>();
        for (Makeup makeup : makeupRepository.findList(classId, null, studentId)) {
            if (MakeupApprovalStatus.INACTIVE.contains(makeup.getApprovalStatus())) {
                continue;
            }
            if (makeup.getScheduleId() != null) {
                makeupsByOriginal.merge(makeup.getScheduleId(), makeup.getApprovalStatus(),
                        (x, y) -> x == MakeupApprovalStatus.APPROVED ? x : y);
            }
            if (makeup.getMakeupScheduleId() != null) {
                makeupScheduleIds.add(makeup.getMakeupScheduleId());
            }
        }

        return schedules.stream()
                .map(schedule -> new ScheduleResponse(
                        schedule,
                        attendances.get(schedule.getId()),
                        absences.get(schedule.getStudentId() + "_" + schedule.getStartTime().toLocalDate()),
                        makeupsByOriginal.get(schedule.getId()),
                        makeupScheduleIds.contains(schedule.getId())))
                .collect(Collectors.toList());
    }

    // 학생은 본인 일정만, 담당 교사는 전체(null = 필터 없음)
    private Long visibleStudentId(JwtPrincipal principal) {
        return principal.role() == Role.STUDENT ? principal.userId() : null;
    }
}
