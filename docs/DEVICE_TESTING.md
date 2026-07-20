# 실기기 검증 가이드 (EAS 개발 빌드)

Expo Go/웹에서는 **검증할 수 없는 기능**이 있다. 아래 3가지는 반드시 실기기 개발 빌드에서 확인해야 한다.

| 기능 | Expo Go | 웹 | 개발 빌드(실기기) |
|---|---|---|---|
| 복약 알림(로컬) | △ 제한적 | ❌ no-op | ✅ |
| 푸시 알림(원격) | ❌ 토큰 미발급 | ❌ no-op | ✅ |
| 영상 진료(WebRTC) | ❌ 네이티브 모듈 없음 | ❌ 미지원 | ✅ |

> 코드는 위 환경에서 **조용히 skip**되도록 작성되어 있다(크래시 없음). 그래서 "동작하는 것처럼 보이지만 실제로는 울린 적 없는" 상태가 될 수 있으니 아래 절차로 실제 확인이 필요하다.

---

## 1. 최초 1회 — EAS 프로젝트 연결

```bash
cd mobile
npm i -g eas-cli          # 이미 있으면 생략
eas login                 # Expo 계정 필요
eas init                  # app.json 의 extra.eas.projectId 를 자동으로 채워준다
```

> `projectId` 는 의도적으로 비워두었다. **가짜 값을 넣으면 푸시 토큰 발급이 조용히 실패**하므로
> `eas init` 이 실제 값을 넣도록 한다. (`mobile/lib/push.ts` 가 이 값을 사용)

---

## 2. 개발 빌드 만들기

프로필은 `mobile/eas.json` 에 준비되어 있다.

```bash
# A) 데모 모드 — 백엔드 없이 UI + "복약 알림(로컬)" 확인용
eas build --profile development --platform android

# B) 실서버 연동 — "푸시 알림 + 채팅/대기열 WS" 확인용
#    먼저 eas.json 의 development-live.env.EXPO_PUBLIC_API_URL 을
#    개발 PC 의 LAN IP 로 바꿀 것 (localhost 는 기기에서 안 잡힘)
eas build --profile development-live --platform android
```

빌드된 APK를 기기에 설치한 뒤:

```bash
npx expo start --dev-client
```

---

## 3. 무엇을 확인해야 하나

### 복약 알림 (프로필 A 로 충분)
1. 서류함 → 처방전 상세 → **"복약 알림 켜기"**
2. 토스트에 `N건의 복약 알림을 예약했어요` 표시되는지
3. 기기 설정에서 알림 권한이 요청되는지
4. 예약된 시각(기본 09:00/13:00/20:00)에 실제로 배너가 뜨는지
   - 빠르게 보려면 `lib/medication.ts` 의 `timesFor()` 를 임시로 가까운 시각으로 바꿔 테스트

### 푸시 알림 (프로필 B 필요)
1. 백엔드를 LAN IP 로 기동 (`--spring.profiles.active=prod` 불필요, 기본 프로파일이면 충분)
2. 앱에서 **로그인** → `lib/push.ts` 가 토큰을 서버에 등록 (`POST /api/notifications/push-token`)
3. DB `tbl_push_token` 에 행이 생겼는지 확인
4. 의료진 계정으로 **문서 발급** → 환자 기기에 `새 의료 문서가 발급되었어요` 푸시가 오는지

> 서버 로그에 `Expo push send failed` 가 보이면 토큰/네트워크 문제다.
> 토큰이 `ExponentPushToken[...]` 형식이 아니면 발송 자체를 건너뛴다(`ExpoPushSender`).

### 영상 진료 (프로필 A/B 무관, 실기기 필수)
1. 예약 상세 → 진료실 입장
2. `WEBRTC_AVAILABLE` 이 true 가 되어 미리보기 배너 대신 실제 영상 화면이 뜨는지
3. 카메라/마이크 권한 요청 → 자기 화면(PiP) 표시

---

## 4. 자주 막히는 지점

| 증상 | 원인 / 해결 |
|---|---|
| 푸시 토큰이 안 생김 | `eas init` 미실행(projectId 없음) / 시뮬레이터에서 실행 / 권한 거부 |
| 앱은 뜨는데 API가 다 실패 | `EXPO_PUBLIC_API_URL` 이 `localhost` — 기기에서는 PC의 **LAN IP** 여야 함 |
| 알림은 오는데 탭해도 이동 없음 | 딥링크 핸들링 미구현(현재 범위 밖) |
| Android 13+ 알림 안 옴 | `POST_NOTIFICATIONS` 런타임 권한 거부 — 앱 설정에서 허용 |

---

## 5. 현재 상태 (정직하게)

- 위 3개 기능은 **코드 구현 + 단위 테스트까지 완료**되었으나,
  **실기기에서 실제로 울리는 것은 아직 확인되지 않았다**(Expo 계정/빌드 필요).
- 복약 알림 스케줄 계산은 `mobile/__tests__/medication.test.ts` 에서 검증됨
  (3회×2일=6건, 지난 시각 skip, 14일 상한 등).
- 푸시 발송 경로는 백엔드 컨텍스트 부팅까지만 검증됨.
