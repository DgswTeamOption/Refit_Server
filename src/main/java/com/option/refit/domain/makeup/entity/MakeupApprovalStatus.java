package com.option.refit.domain.makeup.entity;

import java.util.List;

// DB에는 이름(문자열)으로 저장된다. API의 approval_status 숫자(0: 대기, 1: 승인, 2: 거절, 3: 취소)는
// 순서(ordinal) 기준이므로 순서 변경 금지, 이름 변경도 금지(기존 DB 값과 어긋남)
public enum MakeupApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED;

    // 정원·중복·변경 가능 여부 판정에서 자리를 차지하지 않는 상태 (거절·취소)
    public static final List<MakeupApprovalStatus> INACTIVE = List.of(REJECTED, CANCELLED);
}
