package com.mediview.domain.consultation.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.consultation.dto.ConsultMessageResponse;
import com.mediview.domain.consultation.dto.ConsultSessionCreateRequest;
import com.mediview.domain.consultation.dto.ConsultSessionResponse;
import com.mediview.domain.consultation.entity.ConsultMessage;
import com.mediview.domain.consultation.entity.ConsultSession;
import com.mediview.domain.consultation.repository.ConsultMessageRepository;
import com.mediview.domain.consultation.repository.ConsultSessionRepository;
import com.mediview.domain.enums.AppointmentStatus;
import com.mediview.domain.enums.ConsultChannel;
import com.mediview.domain.enums.ConsultStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsultSessionServiceImpl implements ConsultSessionService {

    private final ConsultSessionRepository consultSessionRepository;
    private final ConsultMessageRepository consultMessageRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserProfileRepository userProfileRepository;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;
    private final AccessGuard accessGuard;

    private void publishQueueChanged(Appointment appointment) {
        eventPublisher.publishEvent(
                new com.mediview.domain.appointment.event.QueueChangedEvent(appointment.getDoctor().getId()));
    }

    @Override
    @Transactional
    public ConsultSessionResponse createSession(ConsultSessionCreateRequest request) {
        Appointment appointment = appointmentRepository.findById(request.getAppointmentId())
                .orElseThrow(() -> new NotFoundException("Appointment not found"));

        accessGuard.assertAppointmentParticipant(appointment);

        if (consultSessionRepository.findByAppointmentId(appointment.getId()).isPresent()) {
            throw new BadRequestException("Session already exists for this appointment");
        }

        appointment.setStatus(AppointmentStatus.IN_PROGRESS);
        appointmentRepository.save(appointment);

        ConsultSession session = ConsultSession.builder()
                .appointment(appointment)
                .channel(request.getChannel())
                .status(ConsultStatus.IN_PROGRESS)
                .startedAt(LocalDateTime.now())
                .webrtcRoomId(UUID.randomUUID().toString())
                .build();
        consultSessionRepository.save(session);

        publishQueueChanged(appointment);
        return toResponse(session);
    }

    @Override
    public ConsultSessionResponse getSession(Long id) {
        ConsultSession session = consultSessionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Session not found: " + id));
        accessGuard.assertAppointmentParticipant(session.getAppointment());
        return toResponse(session);
    }

    @Override
    @Transactional
    public ConsultSessionResponse endSession(Long id) {
        ConsultSession session = consultSessionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Session not found: " + id));

        accessGuard.assertAppointmentParticipant(session.getAppointment());

        if (session.getStatus() == ConsultStatus.COMPLETED) {
            throw new BadRequestException("Session already completed");
        }

        session.setStatus(ConsultStatus.COMPLETED);
        session.setEndedAt(LocalDateTime.now());
        consultSessionRepository.save(session);

        Appointment appointment = session.getAppointment();
        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointmentRepository.save(appointment);

        publishQueueChanged(appointment);
        return toResponse(session);
    }

    @Override
    @Transactional
    public ConsultSessionResponse getOrCreateByAppointment(Long appointmentId, ConsultChannel channel) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found"));
        accessGuard.assertAppointmentParticipant(appointment);

        ConsultSession session = consultSessionRepository.findByAppointmentId(appointmentId)
                .orElseGet(() -> {
                    ConsultSession created = ConsultSession.builder()
                            .appointment(appointment)
                            .channel(channel)
                            .status(ConsultStatus.IN_PROGRESS)
                            .startedAt(LocalDateTime.now())
                            .webrtcRoomId(UUID.randomUUID().toString())
                            .build();
                    return consultSessionRepository.save(created);
                });
        return toResponse(session);
    }

    @Override
    public List<ConsultMessageResponse> getMessages(Long sessionId) {
        ConsultSession session = consultSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("Session not found: " + sessionId));
        accessGuard.assertAppointmentParticipant(session.getAppointment());

        List<ConsultMessage> messages = consultMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);

        // 발신자 이름은 UserProfile 에서 배치 조회(N+1 방지)
        List<Long> senderIds = messages.stream()
                .map(m -> m.getSender().getId())
                .distinct()
                .toList();
        Map<Long, String> nameByUserId = senderIds.isEmpty() ? Map.of()
                : userProfileRepository.findByUserIdIn(senderIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (a, b) -> a));

        return messages.stream()
                .map(m -> ConsultMessageResponse.builder()
                        .id(m.getId())
                        .senderId(m.getSender().getId())
                        .senderName(nameByUserId.get(m.getSender().getId()))
                        .msgType(m.getMsgType())
                        .content(m.getContent())
                        .createdAt(m.getCreatedAt())
                        .build())
                .toList();
    }

    private ConsultSessionResponse toResponse(ConsultSession s) {
        return ConsultSessionResponse.builder()
                .id(s.getId())
                .appointmentId(s.getAppointment().getId())
                .channel(s.getChannel())
                .status(s.getStatus())
                .startedAt(s.getStartedAt())
                .endedAt(s.getEndedAt())
                .webrtcRoomId(s.getWebrtcRoomId())
                .build();
    }
}
