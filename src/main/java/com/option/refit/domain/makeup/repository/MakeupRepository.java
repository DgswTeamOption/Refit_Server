package com.option.refit.domain.makeup.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.makeup.entity.MakeupApprovalStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface MakeupRepository extends JpaRepository<Makeup, Long> {

    // 수업·시간별 유효 신청 수 (일정과 무관). 가능 시간은 수업 단위로 열려 있어 일정이 다른 학생의 신청도 같은 정원을 쓴다
    long countByClassIdAndMakeupTimeAndApprovalStatusNotIn(
            Long classId, LocalDateTime makeupTime, Collection<MakeupApprovalStatus> statuses);

    // 같은 학생이 같은 수업 일정에 유효한(거절·취소 제외) 보강 신청을 이미 했는지 (중복 신청 방지)
    boolean existsByStudentIdAndClassIdAndScheduleIdAndApprovalStatusNotIn(
            Long studentId, Long classId, Long scheduleId, Collection<MakeupApprovalStatus> statuses);

    // 학생이 직접 제안한 보강(회차 없음)의 같은 시간 중복 확인 (거절·취소 제외)
    boolean existsByStudentIdAndClassIdAndScheduleIdIsNullAndMakeupTimeAndApprovalStatusNotIn(
            Long studentId, Long classId, LocalDateTime makeupTime, Collection<MakeupApprovalStatus> statuses);

    // 회차 중 유효한(거절·취소 제외) 보강이 걸린 회차 ID (반복 일정 수정·삭제 시 보존 대상)
    @Query("SELECT DISTINCT m.scheduleId FROM Makeup m " +
            "WHERE m.scheduleId IN :scheduleIds AND m.approvalStatus NOT IN :excluded")
    List<Long> findScheduleIdsWithActiveMakeups(
            @Param("scheduleIds") Collection<Long> scheduleIds,
            @Param("excluded") Collection<MakeupApprovalStatus> excluded
    );

    // 해당 회차에 걸린 보강 전체
    List<Makeup> findByScheduleId(Long scheduleId);

    // 보강 목록 조회: 승인 상태(선택), 학생(선택, 학생 본인 조회용)으로 필터링
    @Query("SELECT m FROM Makeup m WHERE m.classId = :classId " +
            "AND (:status IS NULL OR m.approvalStatus = :status) " +
            "AND (:studentId IS NULL OR m.studentId = :studentId) " +
            "ORDER BY m.createdAt DESC")
    List<Makeup> findList(
            @Param("classId") Long classId,
            @Param("status") MakeupApprovalStatus status,
            @Param("studentId") Long studentId
    );

    // 보강 일정 조회: student_id / schedule_id / makeup_time(모두 선택)으로 필터링
    @Query("SELECT m FROM Makeup m WHERE m.classId = :classId " +
            "AND (:studentId IS NULL OR m.studentId = :studentId) " +
            "AND (:scheduleId IS NULL OR m.scheduleId = :scheduleId) " +
            "AND (:makeupTime IS NULL OR m.makeupTime = :makeupTime) " +
            "ORDER BY m.makeupTime ASC")
    List<Makeup> findSchedules(
            @Param("classId") Long classId,
            @Param("studentId") Long studentId,
            @Param("scheduleId") Long scheduleId,
            @Param("makeupTime") LocalDateTime makeupTime
    );

    // 수업 내 학생별 보강 횟수 집계 (상태 필터, 학생 목록 한 번에 조회)
    @Query("SELECT m.studentId AS studentId, COUNT(m) AS makeupCount " +
            "FROM Makeup m " +
            "WHERE m.classId = :classId AND m.approvalStatus = :status AND m.studentId IN :studentIds " +
            "GROUP BY m.studentId")
    List<StudentMakeupSummary> summarizeByStudent(
            @Param("classId") Long classId,
            @Param("status") MakeupApprovalStatus status,
            @Param("studentIds") Collection<Long> studentIds
    );

    // 학생별 보강 집계 결과 프로젝션
    interface StudentMakeupSummary {
        Long getStudentId();

        long getMakeupCount();
    }

    // 보강 가능 시간별 신청 인원 집계 (상태별). 가능 시간 목록의 신청 인원·변경 가능 여부 계산용
    @Query("SELECT m.classId AS classId, m.scheduleId AS scheduleId, m.makeupTime AS makeupTime, " +
            "m.approvalStatus AS approvalStatus, COUNT(m) AS applyCount " +
            "FROM Makeup m " +
            "WHERE m.classId IN :classIds AND m.approvalStatus IN :statuses " +
            "GROUP BY m.classId, m.scheduleId, m.makeupTime, m.approvalStatus")
    List<AvailabilityApplyCount> countByAvailability(
            @Param("classIds") Collection<Long> classIds,
            @Param("statuses") Collection<MakeupApprovalStatus> statuses
    );

    // 가능 시간별 신청 인원 집계 프로젝션
    interface AvailabilityApplyCount {
        Long getClassId();

        Long getScheduleId();

        LocalDateTime getMakeupTime();

        MakeupApprovalStatus getApprovalStatus();

        long getApplyCount();
    }

    // 선생님의 기간 내 보강 신청을 상태별로 집계 (챗봇 월말 현황용). 보강 시각이 [start, end)에 속하는 건
    @Query("SELECT m.approvalStatus AS approvalStatus, COUNT(m) AS count " +
            "FROM Makeup m " +
            "WHERE m.teacherId = :teacherId AND m.makeupTime >= :start AND m.makeupTime < :end " +
            "GROUP BY m.approvalStatus")
    List<TeacherStatusCount> countByTeacherAndStatus(
            @Param("teacherId") Long teacherId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    // 상태별 건수 프로젝션
    interface TeacherStatusCount {
        MakeupApprovalStatus getApprovalStatus();

        long getCount();
    }

    // 신청한 학생 수 기준 인기 보강 시간대 (챗봇 시간 추천용). 거절·취소와 지난 시간은 제외, classId가 null이면 선생님의 전체 수업
    @Query("SELECT m.makeupTime AS makeupTime, COUNT(DISTINCT m.studentId) AS applicantCount " +
            "FROM Makeup m " +
            "WHERE m.teacherId = :teacherId AND (:classId IS NULL OR m.classId = :classId) " +
            "AND m.approvalStatus NOT IN :excluded AND m.makeupTime >= :now " +
            "GROUP BY m.makeupTime " +
            "ORDER BY COUNT(DISTINCT m.studentId) DESC, m.makeupTime ASC")
    List<SlotApplicantCount> findPopularSlots(
            @Param("teacherId") Long teacherId,
            @Param("classId") Long classId,
            @Param("excluded") Collection<MakeupApprovalStatus> excluded,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    // 시간대별 신청자 수 프로젝션
    interface SlotApplicantCount {
        LocalDateTime getMakeupTime();

        long getApplicantCount();
    }

    // 리마인더 대상: 시작 시각이 (now, until]이고 아직 보내지 않은 보강
    @Query("SELECT m.id FROM Makeup m WHERE m.approvalStatus = :status AND m.reminderSentAt IS NULL " +
            "AND m.makeupTime > :now AND m.makeupTime <= :until")
    List<Long> findReminderTargetIds(
            @Param("status") MakeupApprovalStatus status,
            @Param("now") LocalDateTime now,
            @Param("until") LocalDateTime until
    );

    // 리마인더 발송 선점. 이미 보냈거나 승인 상태가 아니면 0을 반환해 중복 발송을 막는다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Makeup m SET m.reminderSentAt = :now " +
            "WHERE m.id = :id AND m.reminderSentAt IS NULL AND m.approvalStatus = :status")
    int claimReminder(
            @Param("id") Long id,
            @Param("status") MakeupApprovalStatus status,
            @Param("now") LocalDateTime now
    );

    // 수업 삭제 시 해당 수업의 보강 신청을 모두 삭제
    @Modifying
    @Query("DELETE FROM Makeup m WHERE m.classId = :classId")
    void deleteAllByClassId(@Param("classId") Long classId);
}
