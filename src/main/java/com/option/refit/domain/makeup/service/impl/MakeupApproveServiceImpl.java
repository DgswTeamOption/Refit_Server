package com.option.refit.domain.makeup.service.impl;

import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.attendance.repository.AttendanceRepository;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.makeup.dto.MakeupApproveRequest;
import com.option.refit.domain.makeup.dto.MakeupApproveResponse;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.makeup.entity.MakeupApprovalStatus;
import com.option.refit.domain.makeup.repository.MakeupRepository;
import com.option.refit.domain.makeup.service.MakeupApproveService;
import com.option.refit.domain.makeup.service.MakeupScheduleManager;
import com.option.refit.domain.notification.service.NotificationNotifier;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.error.makeupError.exception.AlreadyProcessedMakeupException;
import com.option.refit.global.error.makeupError.exception.InvalidApprovalStatusException;
import com.option.refit.global.error.makeupError.exception.MakeupNotFoundException;
import com.option.refit.global.error.securityError.exception.RoleAccessDeniedException;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MakeupApproveServiceImpl implements MakeupApproveService {

    private final MakeupRepository makeupRepository;
    private final ClassRoomAccessValidator accessValidator;
    private final AttendanceRepository attendanceRepository;
    private final MakeupScheduleManager makeupScheduleManager;
    private final NotificationNotifier notifier;

    @Override
    @Transactional
    public MakeupApproveResponse processMakeup(JwtPrincipal principal, Long makeupId, MakeupApproveRequest request) {
        // 선생님만 처리 가능 (403)
        if (principal.role() != Role.TEACHER) {
            throw new RoleAccessDeniedException();
        }

        // 승인(1) 또는 거절(2)만 허용, 대기(0)로 되돌리기나 범위 밖 값은 불가 (400)
        MakeupApprovalStatus target = toTargetStatus(request.getApprovalStatus());

        // 존재하지 않는 보강 신청 (404)
        Makeup makeup = makeupRepository.findById(makeupId)
                .orElseThrow(MakeupNotFoundException::new);

        // 본인이 담당하는 수업의 신청 건만 처리 가능 (수업이 없으면 404, 담당이 아니면 403)
        accessValidator.requireTeacher(makeup.getClassId(), principal.userId());

        // 이미 승인/거절 처리된 신청 (409)
        if (!makeup.isPending()) {
            throw new AlreadyProcessedMakeupException();
        }

        if (target == MakeupApprovalStatus.APPROVED) {
            makeup.approve();
            if (makeup.getScheduleId() == null) {
                linkAbsentSchedule(makeup);
            }
            makeupScheduleManager.createSchedule(makeup);
        } else {
            makeup.reject();
        }
        notifier.makeupProcessed(makeup, target == MakeupApprovalStatus.APPROVED);
        return new MakeupApproveResponse(makeup);
    }

    // 직접 제안한 보강은 가장 최근의 결석 회차(다른 유효한 보강이 없는 것)를 대신한다.
    // 결석 기록이 아직 없으면 연결하지 않는다.
    private void linkAbsentSchedule(Makeup makeup) {
        List<Long> absentIds = attendanceRepository
                .findByClassIdAndStudentIdAndStatusOrderByAttendanceDateDescIdDesc(
                        makeup.getClassId(), makeup.getStudentId(), AttendanceStatus.ABSENT)
                .stream().map(Attendance::getScheduleId).toList();
        if (absentIds.isEmpty()) {
            return;
        }
        List<Long> taken = makeupRepository.findScheduleIdsWithActiveMakeups(absentIds, MakeupApprovalStatus.INACTIVE);
        absentIds.stream()
                .filter(id -> !taken.contains(id))
                .findFirst()
                .ifPresent(makeup::linkSchedule);
    }

    private MakeupApprovalStatus toTargetStatus(int approvalStatus) {
        if (approvalStatus == MakeupApprovalStatus.APPROVED.ordinal()) {
            return MakeupApprovalStatus.APPROVED;
        }
        if (approvalStatus == MakeupApprovalStatus.REJECTED.ordinal()) {
            return MakeupApprovalStatus.REJECTED;
        }
        throw new InvalidApprovalStatusException();
    }
}
