package com.option.refit.domain.attendance.service.impl;

import com.option.refit.domain.attendance.dto.AttendanceResponse;
import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceMethod;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.attendance.service.AttendanceCheckInService;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.makeup.service.MakeupScheduleManager;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRepository;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.error.attendanceError.exception.AbsenceAlreadyRecordedException;
import com.option.refit.global.error.attendanceError.exception.AlreadyAttendedException;
import com.option.refit.global.error.attendanceError.exception.NfcTagScheduleMismatchException;
import com.option.refit.global.error.attendanceError.exception.OutsideAttendanceTimeException;
import com.option.refit.global.error.classError.exception.ClassAccessDeniedException;
import com.option.refit.global.error.scheduleError.exception.ScheduleNotFoundException;
import com.option.refit.global.error.securityError.exception.RoleAccessDeniedException;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AttendanceCheckInServiceImpl implements AttendanceCheckInService {

    private final AttendanceRepository attendanceRepository;
    private final ScheduleRepository scheduleRepository;
    private final MakeupScheduleManager makeupScheduleManager;
    private final ClassRoomAccessValidator accessValidator;

    // 시작 몇 분 전부터 출석할 수 있는지
    @Value("${attendance.nfc.early-minutes:30}")
    private long earlyMinutes;

    // 시작 몇 분 후까지 출석할 수 있는지
    @Value("${attendance.nfc.after-start-minutes:30}")
    private long afterStartMinutes;

    // 시작 후 몇 분까지를 정상 출석으로 보는지. 이후에는 지각
    @Value("${attendance.nfc.late-after-minutes:10}")
    private long lateAfterMinutes;

    @Override
    @Transactional
    public AttendanceResponse checkInByNfc(JwtPrincipal principal, Long classId, Long scheduleId, LocalDateTime now) {
        // 학생만 출석 가능 (403)
        if (principal.role() != Role.STUDENT) {
            throw new RoleAccessDeniedException();
        }
        Long studentId = principal.userId();

        // 수업이 있고(404) 현재 수강 중인 학생이어야 함 (403)
        accessValidator.requireMember(classId, studentId);

        // 존재하는 회차(404)여야 하고 태그에 연결된 수업의 회차(400)여야 함
        ScheduleEntity schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(ScheduleNotFoundException::new);
        if (!schedule.getClassId().equals(classId)) {
            throw new NfcTagScheduleMismatchException();
        }

        // 다른 학생에게 배정된 회차는 출석할 수 없음 (403)
        if (!schedule.getStudentId().equals(studentId)) {
            throw new ClassAccessDeniedException();
        }

        // 이미 출석·지각 처리된 회차면 중복 (409). 같은 요청을 반복해도 기존 기록이 유지되고 새 기록은 만들지 않는다.
        Attendance existing = attendanceRepository.findByScheduleIdAndStudentId(scheduleId, studentId).orElse(null);
        if (existing != null && existing.getStatus() != AttendanceStatus.ABSENT) {
            throw new AlreadyAttendedException();
        }

        // 수업 시간이 아니면 출석 불가 (400). 보강은 승인 때 만든 보강 날짜의 회차에 출석한다.
        AttendanceStatus status = judge(schedule.getStartTime(), now);
        if (status == null) {
            throw new OutsideAttendanceTimeException();
        }

        // 선생님이 먼저 결석으로 처리한 회차는 NFC로 바꿀 수 없음 (409, 선생님 처리 우선)
        if (existing != null) {
            throw new AbsenceAlreadyRecordedException();
        }

        Attendance attendance = Attendance.builder()
                .classId(classId)
                .scheduleId(scheduleId)
                .studentId(studentId)
                .attendanceDate(schedule.getStartTime().toLocalDate())
                .status(status)
                .method(AttendanceMethod.NFC)
                .checkedAt(now)
                .build();

        // 이 회차에 출석했으면 남아 있는 보강은 취소
        makeupScheduleManager.cancelUpcoming(scheduleId, now);

        try {
            return new AttendanceResponse(attendanceRepository.saveAndFlush(attendance));
        } catch (DataIntegrityViolationException e) {
            // 동시에 같은 요청이 들어오면 (schedule_id, student_id) 유니크 제약이 하나만 통과시키고 나머지는 중복(409)
            throw new AlreadyAttendedException();
        }
    }

    // 출석 가능 시간 안이면 PRESENT/LATE, 밖이면 null
    AttendanceStatus judge(LocalDateTime start, LocalDateTime now) {
        if (now.isBefore(start.minusMinutes(earlyMinutes)) || now.isAfter(start.plusMinutes(afterStartMinutes))) {
            return null;
        }
        return now.isAfter(start.plusMinutes(lateAfterMinutes)) ? AttendanceStatus.LATE : AttendanceStatus.PRESENT;
    }
}
