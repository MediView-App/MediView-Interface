package com.mediview.domain.consultation.websocket;

import tools.jackson.databind.ObjectMapper;
import com.mediview.domain.consultation.entity.ConsultMessage;
import com.mediview.domain.consultation.entity.ConsultSession;
import com.mediview.domain.consultation.repository.ConsultMessageRepository;
import com.mediview.domain.consultation.repository.ConsultSessionRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
@Slf4j
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final ConsultMessageRepository messageRepository;
    private final ConsultSessionRepository sessionRepository;
    private final UserRepository userRepository;

    private final Map<String, Set<WebSocketSession>> sessionRooms = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long sessionId = parseSessionId(session);
        Long userId = currentUserId(session);

        // 핸드셰이크에서 인증은 끝났지만, "이 상담방의 참여자(환자/담당의)인가" 는 여기서 검증한다.
        if (sessionId == null || userId == null || !sessionRepository.isParticipant(sessionId, userId)) {
            log.warn("Chat WS access denied: sessionId={}, userId={}", sessionId, userId);
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Not a participant of this session"));
            return;
        }

        sessionRooms.computeIfAbsent(String.valueOf(sessionId), k -> new CopyOnWriteArraySet<>()).add(session);
        log.info("Chat WebSocket connected: sessionId={}, userId={}", sessionId, userId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        Long sessionId = parseSessionId(session);
        Long userId = currentUserId(session);

        if (sessionId == null || userId == null || !sessionRepository.isParticipant(sessionId, userId)) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        ChatMessage chatMessage = objectMapper.readValue(message.getPayload(), ChatMessage.class);

        ConsultSession consultSession = sessionRepository.findById(sessionId).orElse(null);
        if (consultSession == null) {
            session.sendMessage(new TextMessage("{\"error\":\"Session not found\"}"));
            return;
        }

        // senderId 는 클라이언트가 보낸 값을 신뢰하지 않고, 인증된 사용자로 강제한다(사칭 방지).
        User sender = userRepository.findById(userId).orElse(null);
        if (sender == null) {
            session.close(CloseStatus.SERVER_ERROR);
            return;
        }

        ConsultMessage msg = ConsultMessage.builder()
                .session(consultSession)
                .sender(sender)
                .msgType(chatMessage.getMsgType() != null ? chatMessage.getMsgType() : "TEXT")
                .content(chatMessage.getContent())
                .build();
        messageRepository.save(msg);

        chatMessage.setSenderId(userId);
        chatMessage.setTimestamp(LocalDateTime.now().toString());
        String payload = objectMapper.writeValueAsString(chatMessage);

        Set<WebSocketSession> room = sessionRooms.get(String.valueOf(sessionId));
        if (room != null) {
            for (WebSocketSession ws : room) {
                if (ws.isOpen()) {
                    ws.sendMessage(new TextMessage(payload));
                }
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long sessionId = parseSessionId(session);
        if (sessionId == null) return;
        String key = String.valueOf(sessionId);
        Set<WebSocketSession> room = sessionRooms.get(key);
        if (room != null) {
            room.remove(session);
            if (room.isEmpty()) {
                sessionRooms.remove(key);
            }
        }
        log.info("Chat WebSocket disconnected: sessionId={}", sessionId);
    }

    private Long currentUserId(WebSocketSession session) {
        Object uid = session.getAttributes().get(JwtHandshakeInterceptor.ATTR_USER_ID);
        return uid instanceof Long ? (Long) uid : null;
    }

    private Long parseSessionId(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null) return null;
        String path = uri.getPath();
        String raw = path.substring(path.lastIndexOf('/') + 1);
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
