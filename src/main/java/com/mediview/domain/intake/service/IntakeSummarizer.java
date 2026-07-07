package com.mediview.domain.intake.service;

import java.util.List;

/**
 * 문진 요약/트리아지 경계. 서비스 계층은 이 인터페이스에만 의존한다.
 *
 * 기본 구현은 규칙 기반 스텁({@link HeuristicIntakeSummarizer})이며,
 * ai-orchestrator(RAG) 연동 어댑터를 빈으로 등록하면 자동으로 대체된다
 * (IntakeConfig 의 @ConditionalOnMissingBean).
 */
public interface IntakeSummarizer {

    /**
     * @param symptoms   증상 자유 서술
     * @param duration   증상 지속 기간
     * @param conditions 기저질환/특이사항 태그
     * @return 요약 + 트리아지
     */
    Summary summarize(String symptoms, String duration, List<String> conditions);

    /**
     * @param summary 의료진 표시용 한 줄 요약
     * @param triage  LOW / MEDIUM / HIGH
     */
    record Summary(String summary, String triage) {
    }
}
