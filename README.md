<p align="center">
  <img src="https://raw.githubusercontent.com/DgswTeamOption/Refit_Web/main/public/refit-share.jpg" alt="Refit" width="100%">
</p>

# Refit Server

**학원 수업의 결석부터 보강까지, 한 곳에서 관리하는 서비스 — Refit**

Refit Server는 학생과 선생님이 수업·출결·결석·보강 일정을 함께 관리할 수 있도록 돕는 Spring Boot API 서버입니다.
학생은 결석과 보강을 신청하고, 선생님은 이를 승인하며 출석을 체크합니다. 모든 일정은 캘린더 하나에서 확인할 수 있습니다.

---

## 기술 스택

| 분류 | 기술 |
| --- | --- |
| Language / Framework | Java 21, Spring Boot 4 |
| Web | Spring MVC, Spring Security, Spring Validation |
| Persistence | Spring Data JPA, MySQL |
| Auth | JWT, Google 로그인 (ID 토큰 검증) |
| Cache | Redis (리프레시 토큰 · 이메일 인증 코드) |
| Mail | Spring Mail (SMTP) |
| AI | Gemini API (Refit AI 챗봇) |
| API Docs | Swagger (SpringDoc OpenAPI) |

---

## 프로젝트 구조

도메인별로 패키지를 나누고, 공통 설정과 유틸은 `global`에서 관리합니다.

```
src/main/java/com/option/refit/
├── domain/
│   ├── auth/          # 회원가입 · 로그인 · 역할 선택 (Google 로그인, 토큰 발급)
│   ├── email/         # 이메일 인증 코드 발송/검증
│   ├── user/          # 프로필 조회/등록/수정, 프로필 이미지 변경, 회원 탈퇴
│   ├── notification/  # 알림 확인, 모두 읽음
│   ├── classroom/     # 수업 생성/참여/나가기/목록, 수업 홈(캘린더 · 출결 요약)
│   ├── notice/        # 공지 작성/조회/수정/삭제
│   ├── absence/       # 결석 신청/취소/승인
│   ├── makeup/        # 보강 신청/승인, 보강 가능 시간 설정
│   ├── attendance/    # 출석 체크/조회, NFC 출석
│   ├── nfc/           # NFC 태그 생성/연결/수정, NFC 태그 출석
│   ├── schedule/      # 캘린더, 시간표/스케줄 관리 (스케줄러 포함)
│   ├── chatbot/       # Refit AI 챗봇 (Gemini 연동) 및 규칙 기반 챗봇
│   └── file/          # 파일 업로드/삭제
├── global/
│   ├── error/         # CustomException, ErrorCode, GlobalExceptionHandler, 도메인별 에러 코드
│   ├── jwt/           # JWT 발급 · 검증, 인증 필터, 리프레시 토큰 저장소(Redis)
│   ├── verification/  # 이메일 인증 코드 생성 · 저장(Redis) · 메일 발송
│   ├── google/        # Google ID 토큰 검증, 사용자 정보
│   ├── config/        # Security, Web, Swagger, Async, 정적 리소스, 요청 시간 측정 필터
│   ├── entity/        # BaseEntity
│   └── common/        # 공통 응답(ApiResponse)
└── RefitApplication
```

각 도메인은 `controller` · `service`(+`impl`) · `repository` · `entity` · `dto`(`request`/`response`) 계층으로 구성됩니다.

---

## 시작하기

### 1. 환경변수

`.env.example`을 복사해 프로젝트 루트에 `.env`를 만들고 값을 채워주세요. (`.env`는 git에 올리지 않습니다)

```bash
cp .env.example .env
```

**필수**

| 변수 | 설명 |
| --- | --- |
| `DB_URL` | MySQL 접속 URL |
| `DB_USERNAME` / `DB_PASSWORD` | DB 계정 |
| `JWT_SECRET` | JWT 서명 키. 32바이트 이상 랜덤 문자열 (`openssl rand -base64 48`) |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | 인증 메일 발송용 SMTP 계정 (Gmail은 앱 비밀번호) |
| `GOOGLE_CLIENT_IDS` | Google 로그인 클라이언트 ID (쉼표로 여러 개) |

**선택** (기본값 있음)

| 변수 | 기본값 | 설명 |
| --- | --- | --- |
| `GEMINI_API_KEY` | (없음) | Refit AI 챗봇용 키. 비우면 규칙 기반 챗봇으로 동작 |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis 접속 정보 |
| `CORS_ALLOWED_ORIGINS` | 로컬 개발 주소 | 허용할 Origin (쉼표로 여러 개) |
| `NFC_ATTENDANCE_URL` | 배포 주소 기준 | NFC 태그에 기록할 출석 주소 |
| `ATTENDANCE_NFC_EARLY_MINUTES` | `60` | 수업 시작 전 태그 가능 시간(분) |
| `ATTENDANCE_NFC_AFTER_START_MINUTES` | `60` | 수업 시작 후 태그 가능 시간(분) |
| `ATTENDANCE_NFC_LATE_AFTER_MINUTES` | `10` | 시작 후 이 시간이 지나면 지각 처리(분) |
| `FILE_UPLOAD_DIR` | `~/uploads` | 업로드 이미지 저장 경로 |
| `FILE_BASE_URL` | 배포 주소 기준 | 업로드 파일 외부 접근 주소 |

Refit AI 챗봇(`POST /api/chatbot/chat`)은 Gemini API를 사용합니다.
키가 없거나 호출에 실패하면 기존 규칙 기반 챗봇(`POST /api/chatbot/query`)으로 대신 응답합니다.

### 2. DB 스키마

테이블 변경 SQL은 `docs/db/`에 있습니다. 해당 기능을 사용하는 DB에 필요한 스크립트를 적용해주세요.

### 3. Redis 설치 및 실행

> Redis가 실행 중이지 않으면 앱 구동이 실패합니다.

**설치**

```bash
brew install redis
redis-cli --version   # 설치 확인
```

**백그라운드 실행**

```bash
brew services start redis
```

### 4. 서버 실행

```bash
./gradlew bootRun
```

### 5. 테스트

```bash
./gradlew test
```
