-- 알림 타입을 숫자 코드("0"~"9") 대신 enum 이름(문자열)으로 저장하도록 바꾼다.
-- CHAR(1)은 코드 10개가 모두 소진되어 새 타입을 추가할 수 없기 때문이다.
-- ⚠️ 이 코드를 배포하기 "직전"에 한 번만 실행한다.
-- ⚠️ MySQL의 ALTER는 바로 커밋되어 되돌릴 수 없으므로 반드시 먼저 백업한다.
--    실행 후 옛 버전 서버는 알림을 저장하지 못할 수 있으므로, 실행과 배포 사이 간격을 짧게 둔다.

-- notification.notification_type: 0 MAKEUP_PROPOSED, 1 MAKEUP_APPROVED, 2 MAKEUP_REJECTED,
-- 3 NOTICE_CREATED, 4 SCHEDULE_CHANGED, 5 MAKEUP_CANCELLED, 6 ABSENCE_REQUESTED,
-- 7 ABSENCE_APPROVED, 8 ABSENCE_REJECTED, 9 ABSENCE_CANCELLED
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

-- 확인: 아래 결과에 숫자 값이 남아 있으면 안 된다
SELECT notification_type, COUNT(*) FROM notification GROUP BY notification_type;
