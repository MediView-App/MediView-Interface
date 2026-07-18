# 🏥 MediView

> 🩺 **비대면 진료 중계 플랫폼** — 환자와 의료기관(의사)을 안전하게 연결하는 텔레헬스 서비스

집에서도, 이동 중에도 📱 간편하게 진료를 예약하고, 💬 채팅과 📹 화상으로 의사를 만나고, 📄 진단서·처방전을 발급받을 수 있어요. 그리고 그 모든 과정을 🤖 AI가 거들되, **의료 판단은 오직 의료인이** 하도록 설계했습니다.

---

## ✨ 이런 걸 할 수 있어요

- 🔐 **안전한 회원가입 & 본인확인(KYC)** — JWT 인증 + CI/DI 해시 기반
- 📅 **예약 & 즉시 접수** — 원하는 시간에, 혹은 지금 바로
- 📝 **문진(증상 입력)** — AI가 깔끔하게 정리해서 의사에게 전달
- 💬📹 **실시간 진료** — WebSocket 채팅 + WebRTC 화상
- 📄 **문서 발급 & 진위확인** — 진단서·처방전 발급, QR 공개 검증
- 💳 **결제 & 환불** — PortOne PG 실연동, 영수증 PDF
- 🔔 **푸시 알림** — Expo 기반 실시간 알림
- 🤖 **AI 오케스트레이터** — 문진 정리 · 진료 요약 · 정책 CS 답변

---

## 🛠️ Tech Stack

| 구분 | 기술 |
|------|------|
| 🌱 Backend | Spring Boot 4.0.2, Java 21 |
| 🗄️ Database | MariaDB, JPA/Hibernate |
| 🔒 Security | Spring Security, JWT (HS256) |
| ⚡ Realtime | WebSocket (채팅), WebRTC Signaling (화상) |
| 🤖 AI Orchestrator | Python, FastAPI, LangGraph, LangChain |
| 📚 RAG | ChromaDB, OpenAI Embeddings |
| 📱 Mobile | React Native (Expo) |
| 🌐 Landing | Next.js |
| 🔨 Build | Gradle 9.3 |

---

## 🧭 설계 원칙

MediView는 "AI가 의료를 대신하지 않는다"는 원칙 위에서 만들어졌어요.

1. 🚫 **의료행위 비개입** — 진단·처방 추천·의사결정 대체를 하지 않아요
2. 📝 **AI 출력 = DRAFT** — AI 생성물은 초안일 뿐, 의료인 승인 후에만 발행
3. ⚖️ **추천/유도 금지** — 특정 병원·약국 추천, 금전적 유인을 시스템으로 차단
4. 🔎 **감사 추적** — 모든 주요 변경을 불변 로그로 기록
5. 🛡️ **안전 필터** — PII 마스킹, 금지표현 필터, "의료판단 아님" 고지 자동삽입

---

## 📂 구성

```
MediView/
├── 🌱 src/              # Spring Boot 백엔드 (진료·결제·문서·정책·감사)
├── 🤖 ai-orchestrator/  # Python AI 서비스 (LangGraph + RAG)
├── 📱 mobile/           # React Native (Expo) 앱
└── 🌐 landing/          # Next.js 랜딩 / 문서 진위확인 웹
```

---

<div align="center">

**MediView** — 🏥 안전한 비대면 진료, 그리고 그 곁의 🤖 AI

</div>
