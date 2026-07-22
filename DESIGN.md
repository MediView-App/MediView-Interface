# Design

MediView 의 시각 시스템. 원본은 JellySafe 디자인 시스템([`design/SKILL.md`](design/SKILL.md))이며,
웹(landing/admin)은 `app/globals.css` 의 `@theme` 토큰으로, 앱(mobile)은 `mobile/theme/tokens.ts` 로 미러링한다.

> **원칙: 토큰 우선.** 컴포넌트에 raw hex / 임의 색을 쓰지 않는다. 현재 admin·landing 컴포넌트의
> raw hex 는 0건이다(예외: Next.js `viewport.themeColor` 는 리터럴만 허용).

## Theme

라이트 기본 + 다크 지원. `prefers-color-scheme` 자동 + `data-theme` 수동 오버라이드(둘 다 정의됨).
색 전략은 **Restrained** — 중립 표면 위에 브랜드 블루 하나가 액션·선택·상태를 담당한다.
장식용 색을 쓰지 않는다.

## Color

### Brand (primary)

JellySafe Blue. `50 #eceffe · 100 #d8e4fd · 200 #b1cafb · 300 #86acf9 · 400 #4c85f6 ·
**500 #256af4** · 600 #0b4dd0 · 700 #083691 · 800 #052461 · 900 #03153a`

### Neutral (gray)

`0 #ffffff · 50 #f9fafb · 100 #eeeff1 · 200 #c7ccd1 · 300 #aab2bb · 400 #8b95a1 ·
500 #67717e · 600 #545d68 · 700 #444c55 · 800 #2e3338 · 900 #17191c · ink #0b0d0e`

### Semantic roles (테마별로 값이 바뀜)

| 역할 | Light | Dark |
|---|---|---|
| `canvas` | `#f9fafb` | `#0b0d0e` |
| `surface` | `#ffffff` | `#17191c` |
| `surface-2` | `#eeeff1` | `#22262b` |
| `line` | `#eeeff1` | `#2e3338` |
| `line-strong` | `#c7ccd1` | `#444c55` |
| `content` | `#17191c` | `#eeeff1` |
| `muted` | `#444c55` | `#aab2bb` |
| `subtle` | `#67717e` | `#8b95a1` |
| `brand` | `#256af4` | `#4c85f6` |
| `brand-ink` | `#083691` | `#86acf9` |

### Status — 4단계 리스크 스케일

색상 단독으로 의미를 전달하지 않는다. **항상 텍스트를 동반**한다.

| 상태 | Light bg / ink | Dark bg / ink |
|---|---|---|
| `safe` | `#eaf6f0` / `#1d7449` | `#1a342a` / `#85bda2` |
| `caution` | `#fff8db` / `#7d6300` | `#51471a` / `#ffe57e` |
| `danger` | `#feefeb` / `#b32f09` | `#4a2218` / `#f09579` |
| `critical` | `#fdecee` / `#b30d21` | `#491720` / `#ed7d8a` |

사용: `bg-status-safe-bg text-status-safe-ink`

> **대비 검증 완료** — 라이트 5.19~6.14:1, 다크 5.54~7.40:1 로 전 조합 WCAG AA 통과.
> JellySafe 문서의 "25% mix over white + `-50` 텍스트" 레시피는 실측 2.9~3.5:1 로 AA 미달이라,
> 색상 램프(아이덴티티)는 유지하되 배경을 `-5` 단계, 잉크를 한 단계 어둡게 조정했다.

## Typography

**Pretendard Variable** 단일 패밀리. 디스플레이/본문 페어링 없이 굵기·크기 대비로 위계를 만든다
(product 레지스터 기본).

| 용도 | 크기 |
|---|---|
| Hero h1 (landing) | 40px → 56px (md) / `font-extrabold` / `tracking-[-0.02em]` |
| Section h2 | 32px → 40px (md) / `font-bold` |
| Page title (admin) | 26px / `font-bold` |
| Body large | 17–18px / `leading-8` |
| Body | 14–15px |
| Label / meta | 12–13px |

- h1–h3 에 `text-balance` 로 줄바꿈 균형.
- 숫자는 `[font-variant-numeric:tabular-nums]`(admin) / `.tnum`(landing) 로 정렬.
- landing 은 fluid 를 쓰되 admin 은 **고정 rem/px 스케일**(product 레지스터: 사이드바에서 줄어드는 헤딩은 오히려 나쁨).

## Layout

- Radius: `sm 8 · md 12 · lg 16 · xl 24 · 2xl 32` px
- Elevation: `e1`(카드) · `e2`(플로팅) · `e3`(강조 목업) — 회색 틴트의 부드러운 그림자
- landing: `Container` 로 최대 폭 제한, 섹션 간 여백을 리듬감 있게 변주
- admin: 사이드 내비 + 콘텐츠, 목록은 `divide-y` 로 조밀하게
- 반응형 그리드는 breakpoint 대신 `repeat(auto-fit, minmax(...))` 를 우선

## Components

공용 어휘. 같은 동작은 같은 모양으로.

| 컴포넌트 | 위치 | 비고 |
|---|---|---|
| `Button` | 양쪽 | primary / secondary / ghost / danger / success, sm·md |
| `Badge` | admin | brand / safe / caution / critical / neutral — 상태 토큰 사용 |
| `Card` | 양쪽 | `rounded-2xl border-line bg-surface` |
| `SkeletonRows` / `SkeletonStats` | admin | **콘텐츠 자리에 스피너 금지.** 실제 형태와 동일해 레이아웃 점프 없음 |
| `EmptyState` | admin | 제목 + 다음 행동 힌트. "없습니다"로 끝내지 않는다 |
| `ErrorBox` | admin | 내부 주소·스택 노출 금지 |
| `Eyebrow` | landing | **히어로 1곳에서만** 사용(브랜드 선언). 섹션 라벨로 반복 금지 |

## Motion

- 이징 `--ease-out-quart: cubic-bezier(0.22, 0.61, 0.36, 1)` — 바운스/일래스틱 없음
- 전환 150–250ms(product). landing 은 조금 더 여유를 허용
- 모션은 **상태를 전달할 때만**. 장식용 스크롤 애니메이션 금지
- `prefers-reduced-motion` 필수 대응 — 스켈레톤 펄스는 `motion-safe:` 로 감싼다

## Bans

되돌리지 말 것(이미 제거됨):

- 섹션마다 반복되는 소형 대문자 eyebrow
- 그라디언트 텍스트(`background-clip: text`)
- 사이드 스트라이프 보더(1px 초과 컬러 `border-left`)
- 콘텐츠 자리의 스피너
- 컴포넌트 내 raw hex
- 장식용 글래스모피즘
