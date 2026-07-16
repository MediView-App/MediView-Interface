# MediView Design System

> ## ⚠️ 현재 적용 시스템: **JellySafe** (이 문서의 "Calm Care" 값은 대체됨)
>
> 앱·웹 모두 **JellySafe 디자인 시스템**(`mobile/design/`)으로 리스킨되었습니다.
> 아래 "Calm Care"(teal/coral) 색상 값은 **더 이상 코드와 일치하지 않습니다** — 히스토리 참고용입니다.
> 스케일(spacing 4px 그리드 · radius · elevation · 타입 역할)은 그대로 유효합니다.
>
> | 항목 | 현재 값 |
> |---|---|
> | Primary (brand) | **Blue `#256AF4`** (ramp 50 `#ECEFFE` → 900 `#03153A`) |
> | Neutral | JellySafe Gray (0 `#FFFFFF` · 5 `#F9FAFB` · 10 `#EEEFF1` · 50 `#67717E` · 90 `#17191C`) |
> | Status | safe `#228756` · caution `#C79F00` · critical `#DE122A` |
> | Badge 레시피 | 배경 = 상태색 **-5 틴트**, 텍스트 = 상태색 **-50** (색만 쓰지 말고 라벨 병기) |
> | Font | Pretendard · 자간 −0.025em · 역할별 굵기 |
>
> **단일 원본**: `mobile/design/references/tokens.md` (+ `typography.md`)
> **구현체**: 앱 `mobile/theme/tokens.ts` · 웹 `landing/app/globals.css` = `admin/app/globals.css`

---

## (히스토리) 이전 컨셉 — "Calm Care"

비대면 진료 플랫폼. 디자인 컨셉은 **차갑지 않은 의료**.
임상적 신뢰(blue‑teal) · 사람을 향한 따뜻함(warm coral) · 깨끗한 여백(cool neutrals).

- 웹: `landing/app/globals.css` 의 CSS 변수 + Tailwind `@theme`
- 앱: `mobile/theme/tokens.ts`

---

## 1. Color

### Primary — Care Teal (신뢰·전문)
| token | hex | 용도 |
|---|---|---|
| primary-50  | `#ECFBFA` | 배경 틴트 |
| primary-100 | `#CFF5F3` | hover 배경 |
| primary-200 | `#A2EAE7` | 보더/구분 |
| primary-300 | `#6DD9D6` | 비활성 강조 |
| primary-400 | `#38C0C0` | 다크모드 primary |
| **primary-500** | **`#12A3A8`** | **브랜드 기본 (버튼/링크)** |
| primary-600 | `#0E858A` | hover/press |
| primary-700 | `#0D6B70` | 텍스트 on light |
| primary-800 | `#10565A` | 딥 배경 |
| primary-900 | `#0E4548` | 최심도 |

### Accent — Warm Coral (케어·보조 강조)
| token | hex | 용도 |
|---|---|---|
| accent-400 | `#FF9A8B` | 배경 강조 |
| **accent-500** | **`#FB7060`** | **보조 CTA·하이라이트** |
| accent-600 | `#E85647` | hover/press |

### Neutral — Slate (cool undertone)
| token | hex |
|---|---|
| neutral-0  | `#FFFFFF` |
| neutral-50 | `#F6F8F9` (canvas) |
| neutral-100| `#EDF1F3` |
| neutral-200| `#E1E7EA` |
| neutral-300| `#C6D0D5` |
| neutral-400| `#98A5AC` |
| neutral-500| `#6A7880` |
| neutral-600| `#4C585F` |
| neutral-700| `#384249` |
| neutral-800| `#232A2F` |
| neutral-900| `#141A1D` |
| ink        | `#0F1518` (본문 텍스트) |

### Semantic
| token | hex |
|---|---|
| success | `#1FA971` |
| warning | `#E8A33D` |
| danger  | `#E5484D` |
| info    | `#3E7BC9` |

### 역할(Role) 매핑
- **bg / canvas**: neutral-50 · **surface**: neutral-0 · **surface-2**: neutral-100
- **text**: ink · **text-muted**: neutral-500 · **text-subtle**: neutral-400
- **border**: neutral-200 · **border-strong**: neutral-300
- **brand**: primary-500 · **brand-ink**: primary-700 · **accent**: accent-500

### 다크 모드
- canvas `#0F1518` · surface `#161D21` · surface-2 `#1D262B`
- text `#EAF0F1` · text-muted `#9AA7AE` · border `#273239`
- brand는 **primary-400**(`#38C0C0`), accent는 **accent-400**(`#FF9A8B`) 로 한 단계 밝힘(대비 확보).

접근성: 본문/버튼 텍스트는 최소 **WCAG AA(4.5:1)**. primary-500 위 흰 텍스트, ink 위 흰 배경 모두 통과.

---

## 2. Typography — Pretendard

한글+라틴을 한 벌로 커버하는 Pretendard를 전면 사용. 숫자(의료 수치/금액)는 **tabular-nums**.

### Web 스케일
| 역할 | size / line | weight | tracking |
|---|---|---|---|
| display | 56 / 60 | 800 | -0.02em |
| h1 | 40 / 46 | 700 | -0.02em |
| h2 | 32 / 40 | 700 | -0.01em |
| h3 | 24 / 32 | 600 | -0.01em |
| h4 | 20 / 28 | 600 | 0 |
| body-lg | 18 / 30 | 400 | 0 |
| body | 16 / 26 | 400 | 0 |
| body-sm | 14 / 22 | 400 | 0 |
| caption | 13 / 18 | 500 | 0 |
| overline | 12 / 16 | 700 | 0.08em (UPPERCASE) |

### Mobile(Expo) 스케일
display 34 · h1 28 · h2 22 · h3 18 · body 16 · small 14 · caption 12
(weight: bold 700 / semibold 600 / medium 500 / regular 400)

---

## 3. Spacing — 4px grid
`0,4,8,12,16,20,24,32,40,48,64,80,96,128` (토큰: space-1=4 … space-24=96)
섹션 세로 리듬(web): 모바일 64–80, 데스크톱 96–128.

## 4. Radius
sm 8 · **md 12(기본)** · lg 16 · xl 24 · 2xl 32 · full 9999
의료/친근함을 위해 넉넉한 라운딩. 카드=lg, 버튼=full(pill) 또는 md.

## 5. Elevation (soft, tinted)
그림자는 순수 검정 대신 slate 틴트로 부드럽게.
- e1: `0 1px 2px rgba(20,26,29,.06), 0 1px 3px rgba(20,26,29,.05)`
- e2: `0 4px 12px rgba(20,26,29,.08)`
- e3: `0 12px 32px rgba(20,26,29,.10)`
- brand glow: `0 8px 30px rgba(18,163,168,.22)` (CTA hover)

## 6. Motion
- duration: fast 120ms · base 180ms · slow 240ms
- easing: `cubic-bezier(.22,.61,.36,1)` (ease-out-quart)
- 앱: 상호작용은 스프링(가벼운 damping), 페이지 전환 fade+slide 8px.
- 접근성: `prefers-reduced-motion` 존중.

## 7. 원칙
1. **여백이 곧 신뢰** — 촘촘함보다 숨 쉬는 레이아웃.
2. **한 화면 한 액션** — 주요 CTA는 하나, 나머지는 위계를 낮춘다.
3. **데이터는 tabular** — 수치·금액·시간은 정렬되게.
4. **색은 의미로만** — 장식적 색 남발 금지. 강조는 accent 하나로.
5. **손끝 배려(앱)** — 터치 타깃 ≥ 44pt, 하단 안전영역 존중.
