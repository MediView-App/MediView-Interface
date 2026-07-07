package com.mediview.domain.appointment.websocket;

import com.mediview.domain.appointment.dto.QueueStatusResponse;
import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.event.QueueChangedEvent;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.appointment.service.AppointmentService;
import com.mediview.domain.consultation.websocket.JwtHandshakeInterceptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 대기실 실시간 순번 push. /ws/queue/{appointmentId} 로 접속하면 현재 순번을 즉시 전송하고,
 * 담당의의 대기열이 바뀔 때마다(예약 생성·진료 시작/종료) 갱신된 순번을 push 한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QueueWebSocketHandler extends TextWebSocketHandler {

    private final AppointmentService appointmentService;
    private final AppointmentRepository appointmentRepository;
    private final ObjectMapper objectMapper;

    private final Map<Long, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();
    private final Map<Long, Long> doctorByAppointment = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long appointmentId = parseAppointmentId(session);
        Long userId = currentUserId(session);

        Appointment appointment = appointmentId == null ? null
                : appointmentRepository.findById(appointmentId).orElse(null);

        if (appointment == null || userId == null || !isParticipant(appointment, userId)) {
            log.warn("Queue WS access denied: appointmentId={}, userId={}", appointmentId, userId);
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Not a participant"));
            return;
        }

        rooms.computeIfAbsent(appointmentId, k -> new CopyOnWriteArraySet<>()).add(session);
        doctorByAppointment.put(appointmentId, appointment.getDoctor().getId());
        pushTo(appointmentId, session);
    }

    /** 대기열 변경 이벤트 → 해당 의료인의 모든 대기 방에 순번 재전송. (커밋 후 실행) */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onQueueChanged(QueueChangedEvent event) {
        doctorByAppointment.forEach((appointmentId, doctorId) -> {
            if (doctorId.equals(event.doctorUserId())) {
                broadcast(appointmentId);
            }
        });
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long appointmentId = parseAppointmentId(session);
        if (appointmentId == null) {
            return;
        }
        Set<WebSocketSession> room = rooms.get(appointmentId);
        if (room != null) {
            room.remove(session);
            if (room.isEmpty()) {
                rooms.remove(appointmentId);
                doctorByAppointment.remove(appointmentId);
            }
        }
    }

    private void broadcast(Long appointmentId) {
        Set<WebSocketSession> room = rooms.get(appointmentId);
        if (room == null) {
            return;
        }
        for (WebSocketSession ws : room) {
            pushTo(appointmentId, ws);
        }
    }

    private void pushTo(Long appointmentId, WebSocketSession session) {
        if (!session.isOpen()) {
            return;
        }
        try {
            QueueStatusResponse status = appointmentService.queuePosition(appointmentId);
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(status)));
        } catch (Exception e) {
            log.debug("Queue push 실패: appointmentId={}, {}", appointmentId, e.getMessage());
        }
    }

    private boolean isParticipant(Appointment appointment, Long userId) {
        return userId.equals(appointment.getPatient().getId())
                || userId.equals(appointment.getDoctor().getId());
    }

    private Long currentUserId(WebSocketSession session) {
        Object uid = session.getAttributes().get(JwtHandshakeInterceptor.ATTR_USER_ID);
        return uid instanceof Long ? (Long) uid : null;
    }

    private Long parseAppointmentId(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null) {
            return null;
        }
        String path = uri.getPath();
        try {
            return Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
