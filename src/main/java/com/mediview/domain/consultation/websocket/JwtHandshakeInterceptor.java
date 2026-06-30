package com.mediview.domain.consultation.websocket;

import com.mediview.global.security.JwtService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocket 핸드셰이크 단계에서 JWT 를 검증한다.
 *
 * 토큰은 {@code Authorization: Bearer ...} 헤더 또는 {@code ?token=...} 쿼리 파라미터로 받는다.
 * (브라우저 WebSocket API 는 커스텀 헤더를 못 보내므로 쿼리 파라미터도 허용한다.)
 *
 * 검증에 성공하면 userId/role/email 을 세션 attributes 에 심어 핸들러가 사용할 수 있게 한다.
 * 실패하면 핸드셰이크 자체를 거부(401)한다.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_ROLE = "role";
    public static final String ATTR_EMAIL = "email";

    private final JwtService jwtService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = resolveToken(request);
        if (token == null) {
            log.debug("WS handshake rejected: missing token");
            response.setStatusCode(org.springframework.http.HttpStatus.UNAUTHORIZED);
            return false;
        }
        try {
            Claims claims = jwtService.parseClaims(token);
            if (!jwtService.isAccessToken(claims)) {
                response.setStatusCode(org.springframework.http.HttpStatus.UNAUTHORIZED);
                return false;
            }
            attributes.put(ATTR_USER_ID, jwtService.getUserId(claims));
            attributes.put(ATTR_ROLE, jwtService.getRole(claims) != null ? jwtService.getRole(claims).name() : null);
            attributes.put(ATTR_EMAIL, jwtService.getEmail(claims));
            return true;
        } catch (Exception e) {
            log.debug("WS handshake rejected: {}", e.getMessage());
            response.setStatusCode(org.springframework.http.HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }

    private String resolveToken(ServerHttpRequest request) {
        // 1) Authorization 헤더
        var authHeaders = request.getHeaders().get("Authorization");
        if (authHeaders != null) {
            for (String h : authHeaders) {
                if (h != null && h.startsWith("Bearer ")) {
                    return h.substring(7);
                }
            }
        }
        // 2) 쿼리 파라미터 token
        if (request instanceof ServletServerHttpRequest servletRequest) {
            String q = servletRequest.getServletRequest().getParameter("token");
            if (q != null && !q.isBlank()) {
                return q;
            }
        }
        return null;
    }
}
