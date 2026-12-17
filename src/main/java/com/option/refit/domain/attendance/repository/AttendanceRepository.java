package com.option.refit.domain.attendance.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByScheduleId(Long scheduleId);

    // 일정(회차)의 학생별 출석 기록 - (schedule_id, student_id) 유니크 제약과 같은 기준
    Optional<Attendance> findByScheduleIdAndStudentId(Long scheduleId, Long studentId);

    @Modifying
    @Query("DELETE FROM Attendance a WHERE a.classId = :classId AND a.scheduleId = :scheduleId " +
            "AND a.status IN :statuses")
    int deleteAttendanceByScheduleAndStatus(@Param("classId") Long classId,
            @Param("scheduleId") Long scheduleId, @Param("statuses") Collection<AttendanceStatus> statuses);

    // 여러 일정의 출석 기록을 한 번에 조회
    List<Attendance> findByScheduleIdIn(Collection<Long> scheduleIds);

    // 수업의 특정 날짜 출석 기록 전체
    List<Attendance> findByClassIdAndAttendanceDate(Long classId, LocalDate attendanceDate);

    // 학생의 특정 상태 출석 기록 (최근 날짜부터)
    List<Attendance> findByClassIdAndStudentIdAndStatusOrderByAttendanceDateDescIdDesc(
            Long classId, Long studentId, AttendanceStatus status);

    // 학생 본인의 기간별 출석 내역
    List<Attendance> findByClassIdAndStudentIdAndAttendanceDateBetweenOrderByAttendanceDateAscIdAsc(
            Long classId, Long studentId, LocalDate from, LocalDate to);

    // 기간 내 학생별·상태별 건수 집계 (studentId가 null이면 수업 전체 학생)
    @Query("SELECT a.studentId AS studentId, a.status AS status, COUNT(a) AS count " +
            "FROM Attendance a " +
            "WHERE a.classId = :classId AND a.attendanceDate BETWEEN :from AND :to " +
            "AND (:studentId IS NULL OR a.studentId = :studentId) " +
            "GROUP BY a.studentId, a.status")
    List<StatusCount> countByStudentAndStatus(
            @Param("classId") Long classId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("studentId") Long studentId
    );

    // 학생·상태별 집계 결과 프로젝션
    interface StatusCount {
        Long getStudentId();

        AttendanceStatus getStatus();

        long getCount();
    }

    // 수업 삭제 시 해당 수업의 출석 기록을 모두 삭제
    @Modifying
    @Query("DELETE FROM Attendance a WHERE a.classId = :classId")
    void deleteAllByClassId(@Param("classId") Long classId);
}
