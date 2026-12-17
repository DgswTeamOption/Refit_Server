package com.option.refit.domain.attendance.controller;

import com.option.refit.domain.attendance.dto.AttendanceMarkRequest;
import com.option.refit.domain.attendance.dto.AttendanceResponse;
import com.option.refit.domain.attendance.dto.AttendanceStatusResponse;
import com.option.refit.domain.attendance.dto.AttendanceSummaryResponse;
import com.option.refit.domain.attendance.dto.AttendanceUncheckedResponse;
import com.option.refit.domain.attendance.service.AttendanceMarkService;
import com.option.refit.domain.attendance.service.AttendanceQueryService;
import com.option.refit.global.common.ApiResponse;
import com.option.refit.global.jwt.JwtPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Attendance", description = "출결 관리·조회 API")
@RestController
@RequestMapping("/api/class/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceMarkService attendanceMarkService;
    private final AttendanceQueryService attendanceQueryService;

    // 출결 상태 변경 (담당 선생님) - 명세: PATCH api/class/attendance/{classId}/{attendanceId}
    // 기록이 아직 없는 일정도 처리해야 하므로 경로 값은 attendanceId가 아닌 scheduleId를 사용
    // 200 성공 / 400 status 누락·오류 / 403 선생님 아님·담당 수업 아님 / 404 없는 수업·일정
    @Operation(summary = "출결 상태 변경",
            description = "담당 선생님이 일정별 출결 상태를 기록합니다. 기록이 없는 일정도 처리해야 해서 경로 값은 attendanceId가 아니라 scheduleId입니다. status 누락·오류는 400, 선생님이 아니거나 담당 수업이 아니면 403, 없는 수업·일정이면 404입니다.")
    @PatchMapping("/{classId}/{scheduleId}")
    public ApiResponse<AttendanceResponse> markAttendance(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @PathVariable Long scheduleId,
            @Valid @RequestBody AttendanceMarkRequest request) {
        return ApiResponse.ok(
                attendanceMarkService.markAttendance(principal, classId, scheduleId, request.getStatus()));
    }

    @Operation(summary = "출석 취소", description = "담당 선생님 또는 해당 회차의 학생이 출석·지각 기록을 미체크로 되돌립니다. 결석 기록은 취소하지 않습니다.")
    @DeleteMapping("/{classId}/{scheduleId}")
    public ApiResponse<Void> cancelAttendance(@AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId, @PathVariable Long scheduleId) {
        attendanceMarkService.cancelAttendance(principal, classId, scheduleId);
        return ApiResponse.ok();
    }

    // 내 월별 출석 내역 (학생)
    // 200 성공 / 400 잘못된 year·month / 403 학생 아님·수업 미참여 / 404 없는 수업
    @Operation(summary = "내 월별 출석 내역",
            description = "학생 본인의 해당 월 출석 내역을 반환합니다. 잘못된 year·month는 400, 학생이 아니거나 수업에 참여하지 않았으면 403, 없는 수업이면 404입니다.")
    @GetMapping("/{classId}/me")
    public ApiResponse<List<AttendanceResponse>> getMyAttendances(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @RequestParam int year,
            @RequestParam int month) {
        return ApiResponse.ok(attendanceQueryService.getMyAttendances(principal, classId, year, month));
    }

    // 날짜별 학생 출석 현황 (담당 선생님) - date 형식 yyyy-MM-dd
    // 200 성공 / 400 잘못된 날짜 형식 / 403 선생님 아님·담당 수업 아님 / 404 없는 수업
    @Operation(summary = "날짜별 학생 출석 현황",
            description = "담당 선생님이 특정 날짜의 학생별 출석 현황을 조회합니다. date 형식은 yyyy-MM-dd이며 형식 오류는 400, 담당 수업이 아니면 403, 없는 수업이면 404입니다.")
    @GetMapping("/{classId}")
    public ApiResponse<List<AttendanceStatusResponse>> getClassAttendances(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(attendanceQueryService.getClassAttendances(principal, classId, date));
    }

    // 미출석 학생 (담당 선생님) - 수강생 명단(left_at IS NULL)에서 그 날짜에 출석·지각 기록이 없는 학생. date 형식 yyyy-MM-dd
    // 200 성공 / 400 잘못된 날짜 형식 / 403 선생님 아님·담당 수업 아님 / 404 없는 수업
    @Operation(summary = "미출석 학생 조회",
            description = "수강 중인 학생 중 해당 날짜에 출석·지각 기록이 없는 학생을 반환합니다. date 형식은 yyyy-MM-dd이며 형식 오류는 400, 담당 수업이 아니면 403, 없는 수업이면 404입니다.")
    @GetMapping("/{classId}/unchecked")
    public ApiResponse<List<AttendanceUncheckedResponse>> getUncheckedStudents(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(attendanceQueryService.getUncheckedStudents(principal, classId, date));
    }

    // 월별 출결 통계 - 선생님은 수업 전체 학생, 학생은 본인만
    // 200 성공 / 400 잘못된 year·month / 403 담당 수업 아님·수업 미참여 / 404 없는 수업
    @Operation(summary = "월별 출결 통계",
            description = "선생님은 수업 전체 학생, 학생은 본인의 월별 출결 통계를 반환합니다. 잘못된 year·month는 400, 담당 수업이 아니거나 참여하지 않은 수업이면 403, 없는 수업이면 404입니다.")
    @GetMapping("/stats/{classId}")
    public ApiResponse<List<AttendanceSummaryResponse>> getMonthlySummary(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @RequestParam int year,
            @RequestParam int month) {
        return ApiResponse.ok(attendanceQueryService.getMonthlySummary(principal, classId, year, month));
    }
}
