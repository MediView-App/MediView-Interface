package com.mediview.domain.intake.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 문진 요약기 기본 빈 등록. ai-orchestrator 연동 어댑터(IntakeSummarizer 빈)가
 * 별도로 등록되면 그쪽이 우선하고, 없으면 규칙 기반 스텁을 사용한다.
 */
@Configuration
public class IntakeConfig {

    @Bean
    @ConditionalOnMissingBean(IntakeSummarizer.class)
    public IntakeSummarizer heuristicIntakeSummarizer() {
        return new HeuristicIntakeSummarizer();
    }
}
