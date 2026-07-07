package com.mediview.domain.intake.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.intake.dto.IntakeFormRequest;
import com.mediview.domain.intake.dto.IntakeFormResponse;
import com.mediview.domain.intake.entity.IntakeForm;
import com.mediview.domain.intake.repository.IntakeFormRepository;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IntakeServiceImpl implements IntakeService {

    private final IntakeFormRepository intakeFormRepository;
    private final AppointmentRepository appointmentRepository;
    private final AccessGuard accessGuard;
    private final IntakeSummarizer intakeSummarizer;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public IntakeFormResponse createIntakeForm(Long appointmentId, IntakeFormRequest request) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));

        accessGuard.assertAppointmentParticipant(appointment);

        // 요약기(AI/휴리스틱)로 의료진용 요약·트리아지 생성.
        String duration = extractString(request.getStructuredJson(), "duration");
        List<String> conditions = extractList(request.getStructuredJson(), "conditions");
        IntakeSummarizer.Summary summary =
                intakeSummarizer.summarize(request.getRawText(), duration, conditions);

        IntakeForm form = IntakeForm.builder()
                .appointment(appointment)
                .rawText(request.getRawText())
                .structuredJson(request.getStructuredJson())
                .aiSummary(summary.summary())
                .triage(summary.triage())
                .submittedAt(LocalDateTime.now())
                .build();
        intakeFormRepository.save(form);

        return toResponse(form);
    }

    private String extractString(String json, String key) {
        Object v = parse(json).get(key);
        return v != null ? String.valueOf(v) : null;
    }

    @SuppressWarnings("unchecked")
    private List<String> extractList(String json, String key) {
        Object v = parse(json).get(key);
        return v instanceof List<?> list ? (List<String>) list : List.of();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parse(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.debug("문진 structuredJson 파싱 실패: {}", e.getMessage());
            return Map.of();
        }
    }

    @Override
    public List<IntakeFormResponse> getIntakeForms(Long appointmentId) {
        // 문진(증상·PII) 열람은 진료 참여자만 가능하다.
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));
        accessGuard.assertAppointmentParticipant(appointment);

        return intakeFormRepository.findByAppointmentId(appointmentId).stream()
                .map(this::toResponse)
                .toList();
    }

    private IntakeFormResponse toResponse(IntakeForm form) {
        return IntakeFormResponse.builder()
                .id(form.getId())
                .appointmentId(form.getAppointment().getId())
                .rawText(form.getRawText())
                .structuredJson(form.getStructuredJson())
                .aiSummary(form.getAiSummary())
                .triage(form.getTriage())
                .submittedAt(form.getSubmittedAt())
                .build();
    }
}
