package com.option.refit.domain.schedule.repository;

import com.option.refit.domain.schedule.entity.ScheduleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ScheduleRepository extends JpaRepository<ScheduleEntity, Long> {

    List<ScheduleEntity> findByClassIdOrderByStartTimeAsc(Long classId);

    // 학생 본인의 일정만 조회
    List<ScheduleEntity> findByClassIdAndStudentIdOrderByStartTimeAsc(Long classId, Long studentId);

    Optional<ScheduleEntity> findByIdAndClassId(Long id, Long classId);

    @Query("SELECT s FROM ScheduleEntity s WHERE s.classId = :classId AND s.startTime BETWEEN :start AND :end AND (:studentId IS NULL OR s.studentId = :studentId) ORDER BY s.startTime ASC")
    List<ScheduleEntity> findMonthlySchedules(
            @Param("classId") Long classId,
            @Param("studentId") Long studentId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    // 기간 내 일정이 잡힌 학생 ID만 조회 (엔티티 전체를 읽지 않아 월별 요약 등에서 가볍다)
    @Query("SELECT DISTINCT s.studentId FROM ScheduleEntity s WHERE s.classId = :classId AND s.startTime BETWEEN :start AND :end AND (:studentId IS NULL OR s.studentId = :studentId)")
    List<Long> findScheduledStudentIds(
            @Param("classId") Long classId,
            @Param("studentId") Long studentId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    boolean existsByRuleIdAndStartTime(Long ruleId, LocalDateTime startTime);

    List<ScheduleEntity> findByRuleIdAndStartTimeGreaterThanEqual(Long ruleId, LocalDateTime from);

    // 무단결석 확인 대상 회차
    @Query("SELECT s.id FROM ScheduleEntity s WHERE s.absenceCheckedAt IS NULL " +
            "AND s.startTime >= :from AND s.startTime < :to")
    List<Long> findAbsenceCheckTargetIds(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // 0이면 이미 확인한 회차
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE ScheduleEntity s SET s.absenceCheckedAt = :now WHERE s.id = :id AND s.absenceCheckedAt IS NULL")
    int claimAbsenceCheck(@Param("id") Long id, @Param("now") LocalDateTime now);

    // 수업 삭제 시 회차를 소프트 삭제 (@SQLDelete 적용)
    void deleteAllByClassId(Long classId);
}
