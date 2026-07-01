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
 * WebSocket 핸드셰이크 단계에서 사용자를 인증한다.
 *
 * 인증 방법(우선순위)
 * 1) {@code ?ticket=...} 단명 1회성 티켓(권장). 쿼리스트링에 JWT 를 노출하지 않기 위함.
 * 2) {@code Authorization: Bearer ...} access 토큰(헤더를 실을 수 있는 클라이언트용).
 *
 * (브라우저 WebSocket 은 커스텀 헤더를 못 실으므로 티켓 방식을 쓴다. JWT 를 쿼리로 넘기던 방식은
 *  프록시/서버 로그에 토큰이 남아 제거했다.)
 *
 * 성공 시 userId 를 세션 attributes 에 심고, 실패하면 핸드셰이크를 거부(401)한다.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_ROLE = "role";
    public static final String ATTR_EMAIL = "email";

    private final JwtService jwtService;
    private final WsTicketService wsTicketService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        // 1) 단명 티켓
        String ticket = queryParam(request, "ticket");
        if (ticket != null) {
            Long userId = wsTicketService.consume(ticket);
            if (userId != null) {
                attributes.put(ATTR_USER_ID, userId);
                return true;
            }
            return reject(response);
        }

        // 2) Authorization Bearer access 토큰
        String bearer = bearerToken(request);
        if (bearer != null) {
            try {
                Claims claims = jwtService.parseClaims(bearer);
                if (jwtService.isAccessToken(claims)) {
                    attributes.put(ATTR_USER_ID, jwtService.getUserId(claims));
                    attributes.put(ATTR_ROLE,
                            jwtService.getRole(claims) != null ? jwtService.getRole(claims).name() : null);
                    attributes.put(ATTR_EMAIL, jwtService.getEmail(claims));
                    return true;
                }
            } catch (Exception e) {
                log.debug("WS handshake rejected: {}", e.getMessage());
            }
        }
        return reject(response);
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }

    private boolean reject(ServerHttpResponse response) {
        response.setStatusCode(org.springframework.http.HttpStatus.UNAUTHORIZED);
        return false;
    }

    private String bearerToken(ServerHttpRequest request) {
        var authHeaders = request.getHeaders().get("Authorization");
        if (authHeaders != null) {
            for (String h : authHeaders) {
                if (h != null && h.startsWith("Bearer ")) {
                    return h.substring(7);
                }
            }
        }
        return null;
    }

    private String queryParam(ServerHttpRequest request, String name) {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            String q = servletRequest.getServletRequest().getParameter(name);
            if (q != null && !q.isBlank()) {
                return q;
            }
        }
        return null;
    }
}
