package com.mediview.global.config;

import com.mediview.domain.appointment.websocket.QueueWebSocketHandler;
import com.mediview.domain.consultation.websocket.ChatWebSocketHandler;
import com.mediview.domain.consultation.websocket.JwtHandshakeInterceptor;
import com.mediview.domain.consultation.websocket.WebRtcSignalingHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final WebRtcSignalingHandler webRtcSignalingHandler;
    private final QueueWebSocketHandler queueWebSocketHandler;
    private final JwtHandshakeInterceptor jwtHandshakeInterceptor;

    // CORS 와 동일하게 허용 출처를 설정으로 분리한다. 와일드카드(*) 는 사용하지 않는다.
    @Value("${cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}")
    private String[] allowedOriginPatterns;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler, "/ws/chat/{sessionId}")
                .addInterceptors(jwtHandshakeInterceptor)
                .setAllowedOriginPatterns(allowedOriginPatterns);

        registry.addHandler(webRtcSignalingHandler, "/ws/webrtc/{roomId}")
                .addInterceptors(jwtHandshakeInterceptor)
                .setAllowedOriginPatterns(allowedOriginPatterns);

        registry.addHandler(queueWebSocketHandler, "/ws/queue/{appointmentId}")
                .addInterceptors(jwtHandshakeInterceptor)
                .setAllowedOriginPatterns(allowedOriginPatterns);
    }
}
