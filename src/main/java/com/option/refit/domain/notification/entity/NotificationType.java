package com.option.refit.domain.notification.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// DB(notification_type CHAR(1))에는 code를 저장한다.
@Getter
@RequiredArgsConstructor
public enum NotificationType {
    MAKEUP_PROPOSED("0"),
    MAKEUP_APPROVED("1"),
    MAKEUP_REJECTED("2"),
    NOTICE_CREATED("3"),
    SCHEDULE_CHANGED("4"),
    MAKEUP_CANCELLED("5"),
    ABSENCE_REQUESTED("6"),
    ABSENCE_APPROVED("7"),
    ABSENCE_REJECTED("8"),
    ABSENCE_CANCELLED("9");

    private final String code;
}
