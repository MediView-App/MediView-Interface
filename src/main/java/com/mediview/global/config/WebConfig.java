package com.mediview.global.config;

import com.mediview.domain.auditlog.AuditInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AuditInterceptor auditInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // @Audited 가 붙은 핸들러만 실제로 감사 로그를 남기므로 전체 경로에 등록해도 무방하다.
        registry.addInterceptor(auditInterceptor).addPathPatterns("/api/**");
    }

    @Bean
    public SpringTemplateEngine te() {
        SpringTemplateEngine te = new SpringTemplateEngine();

        ClassLoaderTemplateResolver tr = new ClassLoaderTemplateResolver();
        tr.setPrefix("templates/");
        tr.setSuffix(".html");
        tr.setCharacterEncoding("UTF-8");

        te.setTemplateResolver(tr);
        return te;
    }
}
