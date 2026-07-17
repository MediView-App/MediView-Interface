# MediView 상용화 잔여 과제 (코드 외 · 외부 의존)

이 문서는 **코드만으로는 완료할 수 없는** 항목을 정리한다. 각 기능은 이미 **연동 지점(seam)** 이
코드에 준비되어 있으며, 외부 계약·키·인프라가 확보되면 해당 지점만 교체/설정하면 된다.

> 상태 표기: 🟢 코드 준비 완료(설정/키만 필요) · 🟡 일부 구현(외부 연동 필요) · 🔴 신규 구축 필요
> 우선순위: **P0** 법적/서비스 게이트 · **P1** 핵심 완성도 · **P2** 운영·확장

---

## P0 — 서비스 게이트 (없으면 상용 불가)

### 1. 실명확인 (CI/DI) — 본인확인기관 연동 🟡
- **현재**: 이메일 OTP 인증만 동작(`KycServiceImpl`). 실명·CI/DI 없음.
- **필요**: 본인확인기관(NICE아이핀·KCB·PASS 등)과 **계약**, 연동 키, 콜백 URL.
- **코드 seam**:
  - 인터페이스 `src/main/java/com/mediview/domain/user/service/KycProvider.java`
  - 개발 스텁 `MockKycProvider`(`@Profile("!prod")`) → 운영용 `NiceKycProvider`(`@Profile("prod")`) 추가
- **작업량**: 기관 SDK/REST 연동 어댑터 1개 + 콜백 컨트롤러.

### 2. 결제 실거래 — PG 가맹 + 앱 SDK 🟡
- **현재**: 서버측 PortOne 어댑터(`PortOnePaymentGateway`, `@Profile("prod")`)와 승인/취소 검증 로직 완성. 데모는 시뮬레이션.
- **필요**:
  - PortOne(포트원) **가맹 계약** + `PORTONE_API_SECRET`(운영 환경변수)
  - **앱에 PortOne 결제 SDK** 통합해 실제 결제 후 `pgTxId` 획득 → `POST /api/payments/confirm`
- **코드 seam**:
  - 백엔드: `src/main/java/com/mediview/domain/payment/service/PortOnePaymentGateway.java`, `application-prod.properties`(`payment.portone.*`)
  - 앱: `mobile/api/payments.ts`(현재 `pgTxId`를 데모 생성) → SDK 결과로 대체
- **작업량**: 앱 PG SDK 연동(네이티브 빌드 필요).

### 3. 약국 연결 · 약 배송 — 사업자 제휴 🔴
- **현재**: 앱 내 mock 약국 선택/전송 흐름(`mobile/app/pharmacy/[id].tsx`). 백엔드 없음.
- **필요**: 약국 체인/전자처방 전달 **사업자 제휴**, 위치기반 약국검색 API, 배송 규제 조건 확인.
- **코드 seam**: 신규 백엔드 도메인(`pharmacy`) + 전자처방 전송 어댑터. 앱은 mock 데이터만 실 API로 교체.
- **작업량**: 신규 도메인 + 제휴 API 연동.

### 4. 규제 문구 · 처방 제한 목록 — 법무/규제 검토 🟡
- **현재**: 예시 문구(약관·개인정보·민감정보·비대면 고지, "법무검토 필요" 배너 표기), 처방 제한 성분은 **예시 키워드**.
- **필요**:
  - 약관/개인정보/민감정보/비대면 고지 **확정본**(법무 검토)
  - 비대면 처방 제한 의약품 목록을 **식약처·복지부 고시** 기준으로 관리
  - 비대면진료 **대상 질환/초·재진 범위**를 현행 고시에 맞춰 예약 흐름에 반영
- **코드 seam**:
  - 문구: `mobile/app/legal/[type].tsx`
  - 처방 제한: `mobile/app/prescribe/[id].tsx`(`RESTRICTED_KEYWORDS`)
  - 자격 판별: `mobile/app/eligibility/[id].tsx`
- **작업량**: 콘텐츠 교체 + 제한 목록을 서버 관리(테이블/설정)로 승격 권장.

---

## P1 — 핵심 완성도

### 5. 이메일 · SMS 실발송 🟢/🔴
- **이메일** 🟢: `SmtpEmailSender`(`@Profile("prod")`) 완성. `MAIL_HOST/USERNAME/PASSWORD`만 주입(Gmail은 앱 비밀번호).
  - seam: `src/main/java/com/mediview/domain/user/service/SmtpEmailSender.java`, `application-prod.properties`(`spring.mail.*`)
- **SMS** 🔴: 미구현. 한국은 **발신번호 사전등록제**(사업자·통신가입 증빙) + SMS 게이트웨이(CoolSMS/알리고/NHN/SENS) 계약 필요.
  - seam: `EmailSender` 패턴을 복제해 `SmsSender` 인터페이스 + prod 어댑터 추가.

### 6. 푸시 알림 실발송 🟢
- **현재**: `ExpoPushSender` + 토큰 등록/발송 로직 완성. Expo Go/웹/시뮬레이터에선 자동 skip.
- **필요**: **EAS 프로젝트** 생성 + **개발/프로덕션 빌드**(실기기). Expo Push 자체는 별도 키 불필요.
  - seam: `mobile/lib/push.ts`(`getExpoPushTokenAsync`에 `projectId` 필요), `app.json` EAS 설정.

### 7. 실시간 대기열 — WebSocket push 🟢 (완료)
- **현재**: `QueueWebSocketHandler`(`/ws/queue/{appointmentId}`)가 접속 즉시 + 대기열 변경 시 순번을 **push**한다. 대기실은 WS 구독, 실패 시 폴링으로 폴백.
- **동작**: 예약 생성·진료 시작(createSession)·종료(endSession) 시 `QueueChangedEvent` 발행 → 핸들러가 해당 의료인의 대기 방들에 재전송(`@TransactionalEventListener` AFTER_COMMIT).
- **비고**: 현재 in-process 이벤트라 **단일 인스턴스** 기준. 다중 인스턴스 확장 시 Redis Pub/Sub 등 외부 브로커로 이벤트를 분산해야 한다(인프라).

### 8. AI 사전문진 · 트리아지 🟡 (seam 구축 완료)
- **현재**: **문진 → 요약/트리아지 → 의사 대기열 노출**까지 코드로 완성. 기본 요약기는 규칙 기반 스텁(`HeuristicIntakeSummarizer`)이 동작한다. `ai-orchestrator`(Python RAG)는 아직 미연동.
- **필요**: AI 오케스트레이터 **배포**(서비스 URL) + API 계약. 그 HTTP 어댑터를 `IntakeSummarizer` 빈으로 등록하면 `@ConditionalOnMissingBean` 규칙에 의해 스텁을 자동 대체.
- **코드 seam**:
  - 인터페이스 `src/main/java/com/mediview/domain/intake/service/IntakeSummarizer.java`
  - 기본 스텁 `HeuristicIntakeSummarizer` + 등록 `IntakeConfig`(`@ConditionalOnMissingBean`) → `AiIntakeSummarizer`(HTTP) 추가 시 우선
  - 저장/노출: `IntakeServiceImpl`(요약 생성), `IntakeForm.aiSummary/triage`, `DoctorQueueItem.chiefComplaint/triage`
  - 앱: `mobile/api/intake.ts`(제출), `mobile/app/intake/[id].tsx`, `mobile/components/DoctorHome.tsx`(트리아지 배지)
- **작업량**: 소. AI 서비스 배포 후 HTTP 어댑터 1개.

---

### 8-1. 가족 / 보호자(대리) 계정 🔴 — **의도적으로 미구현 (규제 선행)**
- **왜 코드로 먼저 만들지 않았나**: 이 기능의 본질은 UI가 아니라 **"A가 B의 진료기록을 볼 수 있게 하는 접근제어 완화"** 다.
  지금 시스템은 `AccessGuard`(진료 참여자만) + 민감정보 암호화 + 감사로그로 **본인만 열람**을 강제하고 있고,
  이걸 푸는 것은 **법적 근거(대리 동의) 없이는 개인정보 사고**가 된다. 그래서 규제 검토 없이 구현하지 않았다.
- **선행 필요(코드 밖)**:
  - 대리인 동의의 법적 근거 — 미성년 자녀 법정대리인 / 성인 가족 위임의 **범위·증빙·철회** 절차
  - 민감정보 **제3자 열람 동의**를 별도로 받는 방식(개인정보 보호법 제23조)
  - 대리 진료가 비대면진료 고시상 허용되는 범위
- **확정 시 구현 스케치**(설계는 준비됨):
  1. `Guardianship` 엔티티(guardian_user_id, dependent_user_id, relation, status, verified_at, revoked_at) + 마이그레이션
  2. 초대·수락 플로우(피보호자 동의 기록) — 일방적 연결 금지, **감사로그 필수**
  3. `AccessGuard` 확장: `assertAppointmentParticipant` 에 "유효한 보호자" 경로 추가 (⚠️ 이 한 줄이 전체 접근제어의 핵심 — 반드시 테스트 동반)
  4. 앱: 프로필에 "가족 관리", 예약/문진/문서 화면에 **누구를 대신해 보는 중인지 상시 표시**(오조작 방지)
  5. 전환 시 감사로그에 `onBehalfOf` 기록
- **판단**: 규제 확정 전까지는 **미구현이 안전한 기본값**. 화면만 먼저 만들면 접근제어를 푸는 압력이 생긴다.

---

## P2 — 운영 · 배포 설정

### 9. 운영 환경 시크릿 주입 🟢
운영에서 반드시 환경변수로 주입(하드코딩 금지). 미주입 시 부팅 실패하도록 설계됨.
- `JWT_SECRET`, `APP_ENCRYPTION_KEY`(AES-256), `DOCUMENT_VERIFY_SECRET`
- `MAIL_USERNAME`/`MAIL_PASSWORD`, `PORTONE_API_SECRET`
- `PUBLIC_BASE_URL`(문서 진위확인 QR가 가리키는 도메인), `cors.allowed-origin-patterns`(운영 도메인)
- 참조: `src/main/resources/application-prod.properties`

### 10. 프런트 배포 설정 🟢
- 랜딩/관리자(Next.js): `NEXT_PUBLIC_API_URL`을 실 백엔드로. 진위확인 페이지는 `landing/app/verify`.
- 앱(Expo): `app.json`의 `extra.apiUrl`/`extra.demoMode=false`, EAS 빌드.

### 11. 관측성 · CS 운영 🔴
- **현재**: actuator + 감사로그(`tbl_access_log`)만. 관리자 리뷰 모더레이션 존재.
- **필요**: 에러 추적(Sentry 등), 결제/진료 실패 알람, 핵심 퍼널 지표, 관리자 CS 도구 확장(환불·분쟁·문의 처리).
- **작업량**: 인프라 선택·계정 필요.

---

## 요약: "지금 코드로 가능 vs 외부 필요"

| 항목 | 상태 | 다음 액션(코드 밖) |
|---|---|---|
| 실명확인 | 🟡 | 본인확인기관 계약 |
| 결제 실거래 | 🟡 | PG 가맹 + 앱 SDK |
| 약국/배송 | 🔴 | 사업자 제휴 |
| 규제 문구·처방제한 | 🟡 | 법무·규제 검토, 고시 반영 |
| 이메일 발송 | 🟢 | SMTP 계정만 |
| SMS 발송 | 🔴 | 발신번호 등록 + 게이트웨이 |
| 푸시 발송 | 🟢 | EAS 빌드 |
| 실시간 큐 push | 🟢 | (완료) 다중 인스턴스 시 Redis Pub/Sub |
| AI 사전문진 | 🟡 | (seam 완료) AI 서비스 배포 후 HTTP 어댑터 1개 |
| 가족/보호자 계정 | 🔴 | **규제 선행** — 대리 동의 근거 확정 전 미구현(의도적) |
| 관측성·CS | 🔴 | 인프라·계정 |

**원칙**: 보안·규제·PG·인증은 모두 어댑터(interface + `@Profile`) 뒤에 있어, 운영 전환은 *구현 교체와 환경변수 주입*으로 끝나도록 설계되어 있다.
