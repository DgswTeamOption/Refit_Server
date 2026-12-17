package com.option.refit.domain.attendance.service.impl;

import com.option.refit.domain.absence.service.TeacherAbsenceRecorder;
import com.option.refit.domain.attendance.dto.AttendanceResponse;
import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceMethod;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.attendance.service.AttendanceMarkService;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.makeup.service.MakeupScheduleManager;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRepository;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.error.attendanceError.exception.AbsenceAlreadyRecordedException;
import com.option.refit.global.error.classError.exception.ClassAccessDeniedException;
import com.option.refit.global.error.securityError.exception.RoleAccessDeniedException;
import com.option.refit.global.error.scheduleError.exception.ScheduleNotFoundException;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AttendanceMarkServiceImpl implements AttendanceMarkService {

    private final AttendanceRepository attendanceRepository;
    private final ScheduleRepository scheduleRepository;
    private final ClassRoomAccessValidator accessValidator;
    private final MakeupScheduleManager makeupScheduleManager;
    private final TeacherAbsenceRecorder absenceRecorder;

    @Override
    @Transactional
    public void cancelAttendance(JwtPrincipal principal, Long classId, Long scheduleId) {
        if (principal.role() == Role.TEACHER) {
            accessValidator.requireTeacher(classId, principal.userId());
        } else if (principal.role() == Role.STUDENT) {
            accessValidator.requireMember(classId, principal.userId());
        } else {
            throw new RoleAccessDeniedException();
        }
        ScheduleEntity schedule = scheduleRepository.findByIdAndClassId(scheduleId, classId)
                .orElseThrow(ScheduleNotFoundException::new);
        if (principal.role() == Role.STUDENT && !schedule.getStudentId().equals(principal.userId())) {
            throw new ClassAccessDeniedException();
        }
        int deleted = attendanceRepository.deleteAttendanceByScheduleAndStatus(classId, scheduleId,
                List.of(AttendanceStatus.PRESENT, AttendanceStatus.LATE));
        if (deleted == 0 && attendanceRepository.findByScheduleId(scheduleId)
                .filter(item -> item.getStatus() == AttendanceStatus.ABSENT).isPresent()) {
            throw new AbsenceAlreadyRecordedException();
        }
    }

    @Override
    @Transactional
    public AttendanceResponse markAttendance(
            JwtPrincipal principal, Long classId, Long scheduleId, AttendanceStatus status) {
        // 담당 교사만 처리 가능 (수업이 없으면 404, 담당이 아니면 403)
        accessValidator.requireTeacher(classId, principal.userId());

        // 해당 수업의 일정이어야 함 (404)
        ScheduleEntity schedule = scheduleRepository.findByIdAndClassId(scheduleId, classId)
                .orElseThrow(ScheduleNotFoundException::new);

        // 이미 기록이 있으면 상태 변경, 없으면 새로 기록
        Attendance attendance = attendanceRepository.findByScheduleId(scheduleId)
                .map(existing -> {
                    existing.markByTeacher(status);
                    return existing;
                })
                .orElseGet(() -> attendanceRepository.save(Attendance.builder()
                        .classId(classId)
                        .scheduleId(scheduleId)
                        .studentId(schedule.getStudentId())
                        .attendanceDate(schedule.getStartTime().toLocalDate())
                        .status(status)
                        .method(AttendanceMethod.MANUAL)
                        .build()));

        // 결석정보·챗봇 집계는 결석 기록(absences) 기준이라 출석 처리와 함께 맞춘다
        if (status == AttendanceStatus.ABSENT) {
            absenceRecorder.markAbsent(attendance.getStudentId(), classId, attendance.getAttendanceDate());
        } else {
            // 원래 회차에 출석(지각 포함) 처리했으면 남아 있는 보강과 승인된 결석은 취소
            makeupScheduleManager.cancelUpcoming(scheduleId, LocalDateTime.now());
            absenceRecorder.cancelApproved(attendance.getStudentId(), classId, attendance.getAttendanceDate());
        }

        return new AttendanceResponse(attendance);
    }
}
