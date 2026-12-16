package com.option.refit.domain.schedule.entity;

import com.option.refit.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "schedules")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SQLRestriction("deleted_at IS NULL")
@SQLDelete(sql = "UPDATE schedules SET deleted_at = NOW() WHERE id = ?")
public class ScheduleEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "class_id", nullable = false)
    private Long classId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    // 요일 반복 규칙에서 만들어진 회차면 규칙 ID, 직접 만든 날짜형 일정이면 null
    @Column(name = "rule_id")
    private Long ruleId;

    @Column(name = "absence_checked_at")
    private LocalDateTime absenceCheckedAt;

    @Builder
    public ScheduleEntity(Long classId, Long studentId, LocalDateTime startTime, LocalDateTime endTime, Long ruleId) {
        this.classId = classId;
        this.studentId = studentId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.ruleId = ruleId;
    }

    public void updateTime(LocalDateTime startTime, LocalDateTime endTime) {
        this.startTime = startTime;
        this.endTime = endTime;
        // 시간이 바뀌면 다시 확인한다
        this.absenceCheckedAt = null;
    }
}
