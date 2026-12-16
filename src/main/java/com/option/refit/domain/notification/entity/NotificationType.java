package com.option.refit.domain.notification.entity;

// DB(notification_type VARCHAR(30))에는 enum 이름을 저장한다.
public enum NotificationType {
    MAKEUP_PROPOSED,
    MAKEUP_APPROVED,
    MAKEUP_REJECTED,
    NOTICE_CREATED,
    SCHEDULE_CHANGED,
    MAKEUP_CANCELLED,
    ABSENCE_REQUESTED,
    ABSENCE_APPROVED,
    ABSENCE_REJECTED,
    ABSENCE_CANCELLED,
    CLASS_JOINED,
    CLASS_LEFT,
    MAKEUP_REMINDER,
    ATTENDANCE_MISSING
}
