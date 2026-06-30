package com.mediview.domain.auditlog;

import com.mediview.domain.auditlog.service.AuditLogService;
import com.mediview.global.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

/**
 * {@link Audited} 가 붙은 컨트롤러 핸들러 호출을 감사 로그로 남기는 인터셉터.
 *
 * AOP(@Aspect) 대신 spring-webmvc 의 HandlerInterceptor 로 구현해 별도 의존성을 추가하지 않는다.
 * 의료정보 접근 이력 보관은 법적 의무이므로 성공/실패 모두 기록한다.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class AuditInterceptor implements HandlerInterceptor {

    private final AuditLogService auditLogService;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return;
        }
        Audited audited = handlerMethod.getMethodAnnotation(Audited.class);
        if (audited == null) {
            return;
        }

        try {
            Long actorId = resolveActorId();
            Long targetId = resolveTargetId(request);
            String ip = resolveIp(request);
            String userAgent = request.getHeader("User-Agent");
            String result = (ex == null && response.getStatus() < 400)
                    ? "SUCCESS"
                    : "FAILURE(status=" + response.getStatus() + ")";

            auditLogService.log(actorId, audited.action(), audited.targetType(), targetId, ip, userAgent, result);
        } catch (Exception e) {
            // 감사 로그 적재 실패가 응답을 깨뜨리지 않도록 한다.
            log.error("Failed to write audit log for action={}: {}", audited.action(), e.getMessage());
        }
    }

    private Long resolveActorId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Long resolveTargetId(HttpServletRequest request) {
        Object attr = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (attr instanceof Map<?, ?> vars) {
            Object id = ((Map<String, String>) vars).get("id");
            if (id != null) {
                try {
                    return Long.parseLong(id.toString());
                } catch (NumberFormatException ignored) {
                    // path 변수가 숫자가 아니면 targetId 없이 기록
                }
            }
        }
        return null;
    }

    private String resolveIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
