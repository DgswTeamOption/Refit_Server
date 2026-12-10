package com.option.refit.domain.absence.entity;

// DB에는 이름(문자열)으로 저장되므로 이름 변경 금지 (대기, 승인, 반려, 취소)
public enum AbsenceStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELED
}
