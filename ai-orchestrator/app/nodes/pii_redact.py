"""PII Redaction Node - 외부 LLM 으로 텍스트를 보내기 전에 개인식별정보를 마스킹한다.

설계 원칙
- 환자 자유서술/의사 노트/상담 로그/CS 문의 등 외부 LLM(국외 이전 가능)으로 나가는 모든 텍스트는
  반드시 이 단계를 거친다. 특정 그래프 하나에만 적용하지 않는다.
- 정규식 기반 마스킹은 최후의 방어선이며 완벽하지 않다. 가능하면 입력 단계에서 식별정보를
  분리해 수집하는 것이 원칙이다(여기서는 누출 최소화를 목표로 한다).
"""

import re
from typing import Callable

# 주민등록번호: 뒷자리 첫 숫자는 1~4(내국인)/5~8(외국인). 단순 13자리 오탐을 줄인다.
RRN_PATTERN = re.compile(r'\d{6}[-\s]?[1-8]\d{6}')
# 휴대폰/전화번호
PHONE_PATTERN = re.compile(r'01[016789][-\s]?\d{3,4}[-\s]?\d{4}|0\d{1,2}[-\s]?\d{3,4}[-\s]?\d{4}')
# 이메일
EMAIL_PATTERN = re.compile(r'[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}')
# 신용카드(13~16자리, 구분자 허용)
CARD_PATTERN = re.compile(r'\b(?:\d[ -]?){13,16}\b')
# 계좌번호(숫자-숫자 형태)
ACCOUNT_PATTERN = re.compile(r'\b\d{2,6}-\d{2,6}-\d{2,7}\b')
# 라벨이 붙은 이름: "이름: 홍길동", "환자명 - 김철수"
NAMED_NAME_PATTERN = re.compile(r'(이름|성명|환자명|보호자명)\s*[:：\-]\s*[가-힣]{2,4}')
# 우편번호(5자리)
POSTAL_PATTERN = re.compile(r'\b\d{5}\b')

# 적용 순서가 중요하다(카드/주민번호를 전화번호보다 먼저 처리).
_RULES = [
    (RRN_PATTERN, "[주민번호 마스킹]"),
    (CARD_PATTERN, "[카드번호 마스킹]"),
    (ACCOUNT_PATTERN, "[계좌번호 마스킹]"),
    (PHONE_PATTERN, "[연락처 마스킹]"),
    (EMAIL_PATTERN, "[이메일 마스킹]"),
    (NAMED_NAME_PATTERN, "[이름 마스킹]"),
    (POSTAL_PATTERN, "[우편번호 마스킹]"),
]


def redact_text(text: str) -> tuple[str, bool]:
    """단일 문자열에서 PII 를 마스킹한다. (마스킹된_텍스트, 발견여부) 반환."""
    if not text:
        return text, False
    found = False
    for pattern, replacement in _RULES:
        if pattern.search(text):
            text = pattern.sub(replacement, text)
            found = True
    return text, found


def make_redact_node(fields: list[str]) -> Callable[[dict], dict]:
    """지정한 state 필드들을 마스킹하는 LangGraph 노드를 생성한다."""

    def _node(state: dict) -> dict:
        any_found = state.get("pii_found", False)
        updates = {}
        for field in fields:
            redacted, found = redact_text(state.get(field, ""))
            updates[field] = redacted
            any_found = any_found or found
        return {**state, **updates, "pii_found": any_found}

    return _node


# 하위 호환: 기존 intake 그래프가 사용하는 환자 자유서술 마스킹 노드
def redact_pii(state: dict) -> dict:
    """Redact PII from patient free text (intake)."""
    return make_redact_node(["patient_free_text"])(state)
