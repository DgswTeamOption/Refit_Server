package com.option.refit.domain.schedule.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.option.refit.domain.absence.entity.AbsenceStatus;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.makeup.entity.MakeupApprovalStatus;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class ScheduleResponse {

    private final Long scheduleId;
    private final Long classId;
    private final Long studentId;

    // 요일 반복 규칙에서 만들어진 회차면 규칙 ID, 직접 만든 일정이면 null
    private final Long ruleId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private final LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private final LocalDateTime endTime;

    // 아래 값들은 월별 캘린더 조회에서만 채워지고, 해당하지 않으면 null (isMakeup은 false)
    // 출석 기록 (PRESENT / LATE / ABSENT)
    private final AttendanceStatus attendanceStatus;

    // 같은 날 결석 신청 (PENDING / APPROVED, 거절·취소는 제외)
    private final AbsenceStatus absenceStatus;

    // 이 회차에 대한 보강 신청 (PENDING / APPROVED, 거절·취소는 제외)
    private final MakeupApprovalStatus makeupStatus;

    // 승인된 보강으로 만들어진 보강 회차인지
    @Getter(onMethod_ = @com.fasterxml.jackson.annotation.JsonProperty("isMakeup"))
    private final boolean isMakeup;

    public ScheduleResponse(ScheduleEntity entity) {
        this(entity, null, null, null, false);
    }

    public ScheduleResponse(ScheduleEntity entity, AttendanceStatus attendanceStatus, AbsenceStatus absenceStatus,
                            MakeupApprovalStatus makeupStatus, boolean isMakeup) {
        this.scheduleId = entity.getId();
        this.classId = entity.getClassId();
        this.studentId = entity.getStudentId();
        this.ruleId = entity.getRuleId();
        this.startTime = entity.getStartTime();
        this.endTime = entity.getEndTime();
        this.attendanceStatus = attendanceStatus;
        this.absenceStatus = absenceStatus;
        this.makeupStatus = makeupStatus;
        this.isMakeup = isMakeup;
    }
}
