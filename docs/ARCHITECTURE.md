# MediView 아키텍처

비대면 진료 화상 연결 중계 플랫폼. 백엔드(Spring)·AI 오케스트레이터(Python)·프론트(모바일/관리자/랜딩)·
배포 인프라(리버스 프록시·TURN·관측·알림·백업)로 구성된다.

- 시각화용 Draw.io 다이어그램: [`mediview-architecture.drawio`](./mediview-architecture.drawio) (app.diagrams.net 에서 열기)
- 아래 Mermaid 다이어그램은 GitHub 에서 바로 렌더링된다.

---

## 1. 저장소 구성 (역할별 분리)

```mermaid
flowchart TB
  subgraph GH[GitHub · RosieOh]
    BE["MediView\n백엔드(Spring) + AI(Python)"]
    MO["MediView-mobile\nExpo/React Native"]
    AD["MediView-admin\nNext.js"]
    LA["MediView-landing\nNext.js"]
    INF["MediView-infra\n배포/관측/알림/백업"]
  end
  BE -->|이미지| GHCR[(GHCR\ncontainer registry)]
  AD --> GHCR
  LA --> GHCR
  INF -->|compose pull| GHCR
  MO -->|EAS build| APP[모바일 스토어/개발빌드]
```

각 저장소는 독립 CI 를 가지며, 커밋 트레일러 제거 훅(`.githooks`)과 `.mailmap`(작성자 신원 통일)을 공유한다.

---

## 2. 시스템 컨텍스트

```mermaid
flowchart LR
  patient[환자 · 앱]
  doctor[의료진 · 앱/웹]
  admin[관리자 · 웹]

  subgraph MV[MediView 시스템]
    api[백엔드 API/WS]
    ai[AI 오케스트레이터]
    turn[coturn TURN/STUN]
  end

  pg[PG · PortOne]
  smtp[SMTP · 이메일 OTP]
  llm[LLM · 외부]

  patient --> api
  doctor --> api
  admin --> api
  patient <-->|WebRTC 미디어| turn
  doctor <-->|WebRTC 미디어| turn
  api --> ai
  ai -->|PII 마스킹 후| llm
  api --> pg
  api --> smtp
```

---

## 3. 배포 토폴로지 (docker-compose)

```mermaid
flowchart TB
  subgraph edge[Edge]
    nginx["nginx :443\nTLS 종료 · 라우팅"]
    certbot["certbot\n인증서 자동갱신"]
  end
  subgraph app[App]
    backend["backend :8080\nSpring Boot"]
    aisvc["ai :8001\nFastAPI"]
    landing["landing :3000"]
    adminc["admin :3001"]
  end
  subgraph data[Data]
    db[("mariadb")]
    bkp["db-backup\n일1회 덤프+보존"]
    off["offsite-backup\nrclone→S3"]
  end
  rt["coturn\n(host net)"]

  client(("클라이언트")) --> nginx
  nginx -->|/api,/ws| backend
  nginx -->|/| landing
  nginx -->|admin.*| adminc
  nginx -->|grafana.*| graf["grafana"]
  backend --> aisvc
  backend --> db
  bkp --> db
  bkp --> off
  client <-->|미디어| rt
  certbot -. webroot .- nginx
```

관측 스택은 오버레이(`monitoring/compose.monitoring.yml`)로 얹는다 → §7.

---

## 4. 인증 / 보안 흐름 (JWT · 스테이트리스)

```mermaid
sequenceDiagram
  participant C as 클라이언트
  participant N as nginx
  participant B as 백엔드(AuthFilter)
  C->>N: POST /api/auth/login
  N->>B: 프록시
  B-->>C: Access(30m) + Refresh(14d) JWT
  Note over B: 시크릿은 env 주입, 32B 미만이면 기동 거부(fail-fast)
  C->>N: GET /api/appointments/{id} (Bearer Access)
  N->>B: 프록시
  B->>B: parseClaims → UserPrincipal(uid/role/perms)
  B->>B: 소유권/참여자 검증(IDOR 방지) · @PreAuthorize(RBAC)
  B-->>C: 200 (본인/참여자만) · 아니면 403
  C->>N: Access 만료 → POST /api/auth/refresh
  B-->>C: 신규 토큰(최신 권한 반영)
```

핵심 방어: 계정 열거 방지(동일 메시지), Access/Refresh 분리, WebSocket 핸드셰이크 JWT 검증,
진료기록 컬럼 AES-256-GCM 암호화, 민감 작업 감사 로그(`@Audited`), AI 전송 전 PII 마스킹.

---

## 5. 화상 진료 (WebRTC + TURN)

```mermaid
sequenceDiagram
  participant P as 환자
  participant B as 백엔드(WS 시그널링)
  participant D as 의료진
  participant T as coturn(TURN)
  P->>B: GET /api/webrtc/ice (JWT)
  B-->>P: STUN + 단기 TURN 자격증명(HMAC)
  P->>B: WS /ws/webrtc (핸드셰이크 JWT + 참여자 검증)
  D->>B: WS /ws/webrtc
  P<<->>D: SDP/ICE 교환(시그널링)
  alt P2P 성립
    P<<->>D: 미디어 직접
  else 방화벽/대칭 NAT
    P<<->>T: 미디어 릴레이
    T<<->>D: 미디어 릴레이
  end
```

---

## 6. 결제 (PG 서버 검증)

```mermaid
sequenceDiagram
  participant C as 클라이언트
  participant B as 백엔드
  participant G as PaymentGateway(PortOne)
  C->>B: POST /api/payments/confirm (pgTxId)
  B->>B: 소유권 + 멱등성(PENDING) 확인
  B->>G: verify(pgTxId, amount)
  G-->>B: 승인여부 + 실제 승인금액
  alt 승인 & 금액일치
    B->>B: status=PAID (낙관적 락)
    B-->>C: 성공
  else 불일치/미승인
    B->>B: status=FAILED
    B-->>C: 400
  end
```

클라이언트의 성공 여부는 신뢰하지 않고 PG 서버 검증. 부분환불 한도·누적 관리, PG 거래 유니크 제약.

---

## 7. CI/CD 파이프라인

```mermaid
flowchart LR
  dev[push main] --> ci{{"각 repo CI"}}
  ci -->|backend| t1[Gradle 테스트\nTestcontainers]
  ci -->|next| t2[npm build]
  t1 --> img[Docker 이미지 빌드]
  t2 --> img
  img --> ghcr[(GHCR)]
  ghcr --> dep["infra deploy.yml\n(SSH · GHCR 로그인)"]
  dep --> up["compose pull & up -d"]
  subgraph infra_ci[infra CI]
    val[compose config 검증]
    smoke[k6 스모크 · 6h cron]
  end
```

이미지 태그는 `IMAGE_TAG` 로 제어(스테이징 `develop` / 프로덕션 `latest`), 환경별 오버레이 + `--env-file` 로 분리.

---

## 8. 관측 / 알림

```mermaid
flowchart TB
  subgraph collect[수집]
    cad[cAdvisor]
    node[node-exporter]
    bb[blackbox\n외부 프로빙]
    act["backend /actuator/prometheus\n(JVM+비즈니스 게이지)"]
    pt[promtail]
  end
  prom[(Prometheus)]
  loki[(Loki)]
  cad --> prom
  node --> prom
  bb --> prom
  act --> prom
  pt --> loki
  prom --> graf[Grafana\nJVM/Containers/Business]
  loki --> graf
  prom -->|규칙 위반| am[Alertmanager]
  loki -->|에러 급증 ruler| am
  am -->|critical→| mail[이메일]
  am -->|slack| slack[Slack]
  kuma[uptime-kuma\n상태페이지]
```

알림: 타겟/백엔드 다운, 컨테이너 CPU, JVM heap, 5xx 비율, **SLO 에러버짓 번레이트(fast/slow)**, 로그 에러 급증,
프로빙 실패, TLS 만료 임박. 억제 규칙(inhibition)으로 중복 노이즈 감소.

---

## 9. 백업

```mermaid
flowchart LR
  db[(mariadb)] --> dump["db-backup\nmariadb-dump | gzip"]
  dump --> local["./backups\n보존 N일"]
  local --> rclone["offsite-backup\nrclone sync"]
  rclone --> s3[(S3 등 오프사이트)]
```

---

## 10. 주요 설계 결정 (요약)

| 영역 | 결정 |
|------|------|
| 인증 | 단일 장기토큰 → Access/Refresh 분리, 스테이트리스 클레임 인증, 시크릿 fail-fast |
| 인가 | IDOR 방지(소유권/참여자 검증), RBAC + `@PreAuthorize`, 민감작업 감사로그 |
| 데이터 보호 | 진료기록 컬럼 AES-256-GCM, AI 전송 전 PII 마스킹, SQL/PII 로깅 차단 |
| 결제 | PG 서버 검증 신뢰경계, 낙관적 락, 부분환불 한도 |
| 실시간 | WS 핸드셰이크 JWT + 참여자 검증, coturn TURN 단기 자격증명 |
| 배포 | 역할별 repo 분리, GHCR 이미지, 리버스 프록시(TLS/certbot), 환경분리 |
| 관측 | 메트릭(인프라+JVM+비즈니스)·로그·프로빙, Grafana 대시보드 자동 프로비저닝 |
| 알림 | Alertmanager(Slack/이메일), 억제·라우팅, SLO 에러버짓 번레이트 |
| 운영 | k6 부하/스모크, mariadb 정기 백업 + 오프사이트, uptime-kuma |
| 형상 | `.mailmap` 신원 통일, `.githooks` co-author 트레일러 제거 |
