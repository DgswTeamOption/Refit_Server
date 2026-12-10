-- 숫자(ORDINAL)로 저장하던 enum 컬럼을 이름(문자열)로 바꾼다.
-- enum 순서를 바꿔도 기존 데이터의 의미가 바뀌지 않게 하기 위함.
-- ⚠️ 이 코드를 배포하기 "직전"에 한 번만 실행한다.
-- ⚠️ MySQL의 ALTER는 바로 커밋되어 되돌릴 수 없으므로 반드시 먼저 백업한다.
--    실행 후 옛 버전 서버는 이 컬럼을 읽지 못하므로, 실행과 배포 사이 간격을 짧게 둔다.

-- users.role: 0 STUDENT, 1 TEACHER
ALTER TABLE users MODIFY role VARCHAR(20) NULL;
UPDATE users SET role = CASE role
    WHEN '0' THEN 'STUDENT'
    WHEN '1' THEN 'TEACHER'
    ELSE role END;

-- makeups.approval_status: 0 PENDING, 1 APPROVED, 2 REJECTED, 3 CANCELLED
ALTER TABLE makeups MODIFY approval_status VARCHAR(20) NOT NULL;
UPDATE makeups SET approval_status = CASE approval_status
    WHEN '0' THEN 'PENDING'
    WHEN '1' THEN 'APPROVED'
    WHEN '2' THEN 'REJECTED'
    WHEN '3' THEN 'CANCELLED'
    ELSE approval_status END;

-- absences.status: 0 PENDING, 1 APPROVED, 2 REJECTED, 3 CANCELED
ALTER TABLE absences MODIFY status VARCHAR(20) NOT NULL;
UPDATE absences SET status = CASE status
    WHEN '0' THEN 'PENDING'
    WHEN '1' THEN 'APPROVED'
    WHEN '2' THEN 'REJECTED'
    WHEN '3' THEN 'CANCELED'
    ELSE status END;

-- 확인: 아래 결과에 숫자 값이 남아 있으면 안 된다
SELECT role, COUNT(*) FROM users GROUP BY role;
SELECT approval_status, COUNT(*) FROM makeups GROUP BY approval_status;
SELECT status, COUNT(*) FROM absences GROUP BY status;
