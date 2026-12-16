-- 알림 타입을 숫자에서 이름으로 변경. 백업 후 배포 직전에 한 번만 실행한다.

ALTER TABLE notification MODIFY notification_type VARCHAR(30) NOT NULL;
UPDATE notification SET notification_type = CASE notification_type
    WHEN '0' THEN 'MAKEUP_PROPOSED'
    WHEN '1' THEN 'MAKEUP_APPROVED'
    WHEN '2' THEN 'MAKEUP_REJECTED'
    WHEN '3' THEN 'NOTICE_CREATED'
    WHEN '4' THEN 'SCHEDULE_CHANGED'
    WHEN '5' THEN 'MAKEUP_CANCELLED'
    WHEN '6' THEN 'ABSENCE_REQUESTED'
    WHEN '7' THEN 'ABSENCE_APPROVED'
    WHEN '8' THEN 'ABSENCE_REJECTED'
    WHEN '9' THEN 'ABSENCE_CANCELLED'
    ELSE notification_type END;

-- 확인: 숫자 값이 남아 있으면 안 된다
SELECT notification_type, COUNT(*) FROM notification GROUP BY notification_type;
