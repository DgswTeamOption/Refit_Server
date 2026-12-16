-- 보강 리마인더 발송 시각. 배포 전에 한 번만 실행한다.
ALTER TABLE makeups ADD COLUMN reminder_sent_at DATETIME(6) NULL;
