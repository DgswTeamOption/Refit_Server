package com.option.refit.domain.makeup.controller;

import com.option.refit.domain.makeup.dto.*;
import com.option.refit.domain.makeup.service.MakeupApproveService;
import com.option.refit.domain.makeup.service.MakeupAvailabilityCreateService;
import com.option.refit.domain.makeup.service.MakeupAvailabilityDeleteService;
import com.option.refit.domain.makeup.service.MakeupAvailabilityGetService;
import com.option.refit.domain.makeup.service.MakeupAvailabilityUpdateService;
import com.option.refit.domain.makeup.service.MakeupCancelService;
import com.option.refit.domain.makeup.service.MakeupGetService;
import com.option.refit.domain.makeup.service.MakeupRequestService;
import com.option.refit.global.common.ApiResponse;
import com.option.refit.global.jwt.JwtPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 경로는 API 명세서(보강 관리) 기준
@Tag(name = "Makeup", description = "보강 가능 시간·보강 신청 API")
@RestController
@RequiredArgsConstructor
public class MakeupController {

    private final MakeupAvailabilityCreateService availabilityCreateService;
    private final MakeupAvailabilityGetService availabilityGetService;
    private final MakeupAvailabilityUpdateService availabilityUpdateService;
    private final MakeupAvailabilityDeleteService availabilityDeleteService;
    private final MakeupRequestService makeupRequestService;
    private final MakeupApproveService makeupApproveService;
    private final MakeupCancelService makeupCancelService;
    private final MakeupGetService makeupGetService;

    // 보강 가능 시간 등록 (선생님)
    @Operation(summary = "보강 가능 시간 등록",
            description = "선생님이 보강 가능 시간을 등록합니다. 선생님이 아니면 403, 지난 시간이면 400, 이미 등록된 시간이면 409입니다.")
    @PostMapping("/api/makeups/availability")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<List<MakeupAvailabilityResponse>> createAvailability(
            @AuthenticationPrincipal JwtPrincipal principal,
            @Valid @RequestBody MakeupAvailabilityRequest request) {
        return ApiResponse.ok(availabilityCreateService.createAvailabilities(principal, request));
    }

    // 보강 가능 시간 목록 조회 (로그인): class_id(수업별), teacher_id(선생님별) 중 하나 이상 필요, schedule_id(선택)
    // 담당 선생님 또는 참여 중인 학생만 조회 가능
    @Operation(summary = "보강 가능 시간 목록",
            description = "class_id(수업별), teacher_id(선생님별) 중 하나 이상이 필요하고 schedule_id는 선택입니다. 둘 다 없으면 400, 담당 선생님이나 참여 중인 학생이 아니면 403입니다.")
    @GetMapping("/api/makeups/availability")
    public ApiResponse<List<MakeupAvailabilityResponse>> getAvailabilities(
            @AuthenticationPrincipal JwtPrincipal principal,
            @RequestParam(name = "class_id", required = false) Long classId,
            @RequestParam(name = "teacher_id", required = false) Long teacherId,
            @RequestParam(name = "schedule_id", required = false) Long scheduleId) {
        return ApiResponse.ok(availabilityGetService.getAvailabilities(principal, classId, teacherId, scheduleId));
    }

    // 보강 가능 시간 수정 (등록한 선생님 본인)
    @Operation(summary = "보강 가능 시간 수정",
            description = "등록한 선생님 본인만 수정할 수 있습니다. 본인 등록이 아니거나 선생님이 아니면 403, 지난 시간이면 400, 중복 시간이거나 이미 신청이 있는 시간을 바꾸거나 정원을 신청 인원보다 줄이면 409입니다.")
    @PatchMapping("/api/makeups/availability/{availabilityId}")
    public ApiResponse<MakeupAvailabilityResponse> updateAvailability(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long availabilityId,
            @Valid @RequestBody MakeupAvailabilityUpdateRequest request) {
        return ApiResponse.ok(availabilityUpdateService.updateAvailability(principal, availabilityId, request));
    }

    // 보강 가능 시간 삭제 (등록한 선생님 본인)
    @Operation(summary = "보강 가능 시간 삭제",
            description = "등록한 선생님 본인만 삭제할 수 있습니다. 본인 등록이 아니거나 선생님이 아니면 403, 이미 신청이 있으면 409입니다.")
    @DeleteMapping("/api/makeups/availability/{availabilityId}")
    public ApiResponse<Void> deleteAvailability(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long availabilityId) {
        availabilityDeleteService.deleteAvailability(principal, availabilityId);
        return ApiResponse.ok();
    }

    // 보강 일정 선택 및 신청 (학생)
    @Operation(summary = "보강 신청",
            description = "학생이 보강 가능 시간을 선택해 신청합니다. 학생이 아니면 403, 지난 시간이면 400, 이미 신청한 보강이면 409, 정원이 마감됐으면 409입니다.")
    @PostMapping("/api/makeups/request")
    public ApiResponse<MakeupResponse> requestMakeup(
            @AuthenticationPrincipal JwtPrincipal principal,
            @Valid @RequestBody MakeupRequest request) {
        return ApiResponse.ok(makeupRequestService.requestMakeup(principal, request));
    }

    // 보강 신청 승인 / 거절 (선생님)
    @Operation(summary = "보강 승인·거절",
            description = "선생님이 대기 중인 보강을 처리합니다. approval_status는 1(승인) 또는 2(거절)만 가능하며 그 외는 400, 선생님이 아니면 403, 없는 신청이면 404, 이미 처리된 신청이면 409입니다.")
    @PatchMapping("/api/makeups/approve/{makeupId}")
    public ApiResponse<MakeupApproveResponse> approveMakeup(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long makeupId,
            @Valid @RequestBody MakeupApproveRequest request) {
        return ApiResponse.ok(makeupApproveService.processMakeup(principal, makeupId, request));
    }

    // 보강 신청 취소 (신청한 학생 본인, 대기 상태만)
    @Operation(summary = "보강 신청 취소",
            description = "신청한 학생 본인이 대기 상태의 보강을 취소합니다. 본인 신청이 아니면 403, 없는 신청이면 404, 이미 처리된 신청이면 409입니다.")
    @PatchMapping("/api/makeups/cancel/{makeupId}")
    public ApiResponse<MakeupApproveResponse> cancelMakeup(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long makeupId) {
        return ApiResponse.ok(makeupCancelService.cancelMakeup(principal, makeupId));
    }

    // 보강 목록 조회 (로그인)
    @Operation(summary = "보강 목록 조회",
            description = "수업의 보강 신청 목록을 반환합니다. approval_status(0 대기, 1 승인, 2 거절, 3 취소)는 선택 필터이며 범위 밖 값은 400입니다.")
    @GetMapping("/api/class/makeups/{classId}")
    public ApiResponse<List<MakeupResponse>> getMakeups(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @RequestParam(name = "approval_status", required = false) Integer approvalStatus) {
        return ApiResponse.ok(makeupGetService.getMakeups(principal, classId, approvalStatus));
    }

    // 보강 일정 조회 (로그인)
    @Operation(summary = "보강 일정 조회",
            description = "수업의 보강 일정을 student_id, schedule_id, makeup_time(예: 2026-10-25T14:00:00)으로 필터링합니다. 학생이 호출하면 student_id와 관계없이 본인 것만 반환하며, makeup_time 형식이 틀리면 400입니다.")
    @GetMapping("/api/class/makeups/schedule/{classId}")
    public ApiResponse<List<MakeupScheduleResponse>> getMakeupSchedules(
            @AuthenticationPrincipal JwtPrincipal principal,
            @PathVariable Long classId,
            @RequestParam(name = "student_id", required = false) Long studentId,
            @RequestParam(name = "schedule_id", required = false) Long scheduleId,
            @RequestParam(name = "makeup_time", required = false) String makeupTime) {
        return ApiResponse.ok(makeupGetService.getMakeupSchedules(principal, classId, studentId, scheduleId, makeupTime));
    }
}
