package com.option.refit.domain.absence.controller;

import com.option.refit.domain.absence.dto.AbsenceRequest;
import com.option.refit.domain.absence.dto.AbsenceListResponse;
import com.option.refit.domain.absence.dto.AbsenceResponse;
import com.option.refit.domain.absence.entity.AbsenceStatus;
import com.option.refit.domain.absence.service.AbsenceListService;
import com.option.refit.domain.absence.service.AbsenceApproveService;
import com.option.refit.domain.absence.service.AbsenceCancelService;
import com.option.refit.domain.absence.service.AbsenceRequestService;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.common.ApiResponse;
import com.option.refit.global.error.securityError.exception.RoleAccessDeniedException;
import com.option.refit.global.jwt.JwtPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Absence", description = "결석 신청·승인 API")
@RestController
@RequestMapping("/api/class/absences")
@RequiredArgsConstructor
public class AbsenceController {

    private final AbsenceRequestService absenceRequestService;
    private final AbsenceCancelService absenceCancelService;
    private final AbsenceApproveService absenceApproveService;
    private final AbsenceListService absenceListService;

    // 결석 신청 (학생) - 명세: POST api/class/absences/{classId}
    // 201 성공 / 400 지난 날짜·입력값 오류 / 403 학생 아님·수업 미참여 / 404 없는 수업 / 409 같은 날짜 중복 신청
    @Operation(summary = "결석 신청",
            description = "학생이 수업에 결석을 신청합니다. 지난 날짜·입력값 오류는 400, 학생이 아니거나 참여하지 않은 수업이면 403, 없는 수업이면 404, 같은 날짜에 이미 신청했으면 409입니다.")
    @PostMapping("/{classId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AbsenceResponse> requestAbsence(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @Valid @RequestBody AbsenceRequest request) {
        if (principal.role() != Role.STUDENT) {
            throw new RoleAccessDeniedException();
        }
        return ApiResponse.ok(absenceRequestService.requestAbsence(principal.userId(), classId, request));
    }

    // 내 결석 신청 목록 (학생, 본인 것만, 취소 건 포함)
    // 200 성공 / 403 학생 아님 / 404 없는 수업
    @Operation(summary = "내 결석 신청 목록",
            description = "학생 본인의 결석 신청을 취소 건까지 포함해 반환합니다. 학생이 아니면 403, 없는 수업이면 404입니다.")
    @GetMapping("/{classId}/me")
    public ApiResponse<List<AbsenceListResponse>> getMyAbsences(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId) {
        return ApiResponse.ok(absenceListService.getMyAbsences(principal, classId));
    }

    // 수업 결석 신청 목록 (담당 선생님만, status/year/month 선택 필터)
    // 응답에 student_name 포함, status는 PENDING/APPROVED/REJECTED/CANCELED (필터 없으면 전체)
    // 200 성공 / 400 잘못된 status·month / 403 담당 선생님 아님 / 404 없는 수업
    @Operation(summary = "수업 결석 신청 목록",
            description = "담당 선생님이 수업의 결석 신청을 조회합니다. status(PENDING/APPROVED/REJECTED/CANCELED)와 year·month는 선택 필터이며 없으면 전체입니다. 잘못된 status·month는 400, 담당 선생님이 아니면 403, 없는 수업이면 404입니다.")
    @GetMapping("/{classId}")
    public ApiResponse<List<AbsenceListResponse>> getClassAbsences(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @RequestParam(required = false) AbsenceStatus status,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return ApiResponse.ok(absenceListService.getClassAbsences(principal, classId, status, year, month));
    }

    // 결석 신청 취소 (신청자 본인, 승인 전만)
    // 200 성공 / 403 본인 신청 아님 / 404 없는 신청 / 409 이미 처리(승인·반려·취소)된 신청
    @Operation(summary = "결석 신청 취소",
            description = "신청한 본인이 승인 전 신청을 취소합니다. 본인 신청이 아니면 403, 없는 신청이면 404, 이미 승인·반려·취소된 신청이면 409입니다.")
    @DeleteMapping("/{absenceId}")
    public ApiResponse<Void> cancelAbsence(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long absenceId) {
        absenceCancelService.cancelAbsence(principal.userId(), absenceId);
        return ApiResponse.ok();
    }

    // 결석 승인 (해당 수업 담당 선생님)
    // 200 성공 / 403 선생님 아님·담당 수업 아님 / 404 없는 신청 / 409 이미 처리된 신청
    @Operation(summary = "결석 승인",
            description = "담당 선생님이 결석 신청을 승인합니다. 선생님이 아니거나 담당 수업이 아니면 403, 없는 신청이면 404, 이미 처리된 신청이면 409입니다.")
    @PatchMapping("/{absenceId}/approve")
    public ApiResponse<AbsenceResponse> approveAbsence(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long absenceId) {
        return ApiResponse.ok(absenceApproveService.approve(principal, absenceId));
    }

    // 결석 반려 (해당 수업 담당 선생님) - 상태 코드는 승인과 동일
    @Operation(summary = "결석 반려",
            description = "담당 선생님이 결석 신청을 반려합니다. 응답 조건은 승인과 같습니다.")
    @PatchMapping("/{absenceId}/reject")
    public ApiResponse<AbsenceResponse> rejectAbsence(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long absenceId) {
        return ApiResponse.ok(absenceApproveService.reject(principal, absenceId));
    }
}
