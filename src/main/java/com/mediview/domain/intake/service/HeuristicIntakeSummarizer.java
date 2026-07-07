package com.mediview.domain.intake.service;

import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 규칙 기반 문진 요약기(스텁). 외부 AI 없이 동작하며, 응급 키워드로 트리아지를 추정한다.
 * 실제 서비스에서는 ai-orchestrator 연동 어댑터로 대체한다(빈 등록 시 자동 우선).
 */
public class HeuristicIntakeSummarizer implements IntakeSummarizer {

    private static final List<String> HIGH_RISK = List.of(
            "흉통", "가슴 통증", "호흡곤란", "숨이", "실신", "의식", "마비", "말이 어눌",
            "심한 출혈", "피를 토", "경련", "발작");
    private static final List<String> MEDIUM_RISK = List.of(
            "고열", "39도", "40도", "심한 통증", "지속", "악화", "탈수");

    @Override
    public Summary summarize(String symptoms, String duration, List<String> conditions) {
        String s = symptoms == null ? "" : symptoms;
        String lower = s.toLowerCase();

        String triage;
        if (HIGH_RISK.stream().anyMatch(lower::contains)) {
            triage = "HIGH";
        } else if (MEDIUM_RISK.stream().anyMatch(lower::contains)
                || (conditions != null && (conditions.contains("임신 중") || conditions.contains("임신")))) {
            triage = "MEDIUM";
        } else {
            triage = "LOW";
        }

        String chief = firstSentence(s);
        StringBuilder summary = new StringBuilder();
        if (StringUtils.hasText(duration)) {
            summary.append(duration).append(" 지속 · ");
        }
        summary.append(StringUtils.hasText(chief) ? chief : "증상 서술 없음");
        if (conditions != null && !conditions.isEmpty()) {
            summary.append(" · 기저: ").append(String.join(", ", conditions));
        }

        return new Summary(summary.toString(), triage);
    }

    private String firstSentence(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String trimmed = text.strip();
        int end = trimmed.length();
        for (String delim : List.of(". ", ".\n", "。", "\n")) {
            int i = trimmed.indexOf(delim);
            if (i > 0) {
                end = Math.min(end, i);
            }
        }
        String first = trimmed.substring(0, end).strip();
        return first.length() > 60 ? first.substring(0, 60) + "…" : first;
    }
}
