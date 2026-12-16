-- 보강 리마인더 중복 발송을 막기 위한 발송 시각 컬럼.
-- ⚠️ 이 코드를 배포하기 "전"에 한 번만 실행한다. 컬럼이 없으면 보강 조회가 실패한다.
ALTER TABLE makeups ADD COLUMN reminder_sent_at DATETIME(6) NULL;
