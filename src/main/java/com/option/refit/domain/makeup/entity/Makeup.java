package com.option.refit.domain.makeup.entity;

import com.option.refit.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 학생의 보강 신청
@Entity
@Getter
@Table(name = "makeups")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Makeup extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    @Column(name = "class_id", nullable = false)
    private Long classId;

    // 학생이 직접 제안한 보강은 대상 회차가 없어 null
    @Column(name = "schedule_id")
    private Long scheduleId;

    // 승인할 때 보강 날짜에 만든 회차. 원래 회차(schedule_id)는 결석으로 남고, 보강 출석은 이 회차에 기록된다.
    @Column(name = "makeup_schedule_id")
    private Long makeupScheduleId;

    @Column(name = "makeup_time", nullable = false)
    private LocalDateTime makeupTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 20)
    private MakeupApprovalStatus approvalStatus;

    // 시작 전 리마인더를 보낸 시각. null이면 아직 보내지 않았다
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Builder
    public Makeup(Long studentId, Long teacherId, Long classId, Long scheduleId, LocalDateTime makeupTime) {
        this.studentId = studentId;
        this.teacherId = teacherId;
        this.classId = classId;
        this.scheduleId = scheduleId;
        this.makeupTime = makeupTime;
        this.approvalStatus = MakeupApprovalStatus.PENDING;
    }

    public boolean isPending() {
        return this.approvalStatus == MakeupApprovalStatus.PENDING;
    }

    public void approve() {
        this.approvalStatus = MakeupApprovalStatus.APPROVED;
    }

    public void reject() {
        this.approvalStatus = MakeupApprovalStatus.REJECTED;
    }

    // 직접 제안한 보강(회차 없음)이 어느 결석 회차를 대신하는지 연결한다.
    public void linkSchedule(Long scheduleId) {
        this.scheduleId = scheduleId;
    }

    public void assignMakeupSchedule(Long makeupScheduleId) {
        this.makeupScheduleId = makeupScheduleId;
    }

    // 원래 회차에 출석해 보강이 필요 없어졌으면 취소한다. 이미 시작 시각이 지난 보강은 이력으로 남긴다.
    public boolean cancelIfUpcoming(LocalDateTime now) {
        if (!this.makeupTime.isAfter(now) || MakeupApprovalStatus.INACTIVE.contains(this.approvalStatus)) {
            return false;
        }
        cancel();
        return true;
    }

    // 학생이 대기 중인 신청을 취소한다. 행은 삭제하지 않고 상태만 바꿔 이력(생성일시 등)을 유지한다.
    public void cancel() {
        this.approvalStatus = MakeupApprovalStatus.CANCELLED;
    }
}
