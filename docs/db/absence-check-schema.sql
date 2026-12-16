-- 무단결석 확인 시각. 배포 전에 한 번만 실행한다.
ALTER TABLE schedules ADD COLUMN absence_checked_at DATETIME(6) NULL;
