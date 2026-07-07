package com.mediview.domain.intake.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HeuristicIntakeSummarizerTest {

    private final HeuristicIntakeSummarizer sut = new HeuristicIntakeSummarizer();

    @Test
    void highTriage_whenEmergencyKeyword() {
        var r = sut.summarize("갑자기 심한 흉통과 호흡곤란이 있어요.", "오늘", List.of());
        assertThat(r.triage()).isEqualTo("HIGH");
    }

    @Test
    void mediumTriage_whenPregnant() {
        var r = sut.summarize("콧물과 기침이 있어요.", "2~3일", List.of("임신 중"));
        assertThat(r.triage()).isEqualTo("MEDIUM");
    }

    @Test
    void lowTriage_forMildSymptoms_andSummaryIncludesDuration() {
        var r = sut.summarize("어제부터 가벼운 콧물이 있어요.", "오늘", List.of("알레르기"));
        assertThat(r.triage()).isEqualTo("LOW");
        assertThat(r.summary()).contains("오늘").contains("기저: 알레르기");
    }

    @Test
    void handlesNullSymptoms() {
        var r = sut.summarize(null, null, null);
        assertThat(r.triage()).isEqualTo("LOW");
        assertThat(r.summary()).isNotBlank();
    }
}
