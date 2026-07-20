package com.mediview.domain.appointment.dto;

import com.mediview.domain.enums.AppointmentStatus;
import com.mediview.domain.enums.AppointmentType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AppointmentResponse {

    private Long id;
    private Long patientId;
    private Long doctorId;
    private Long organizationId;
    private AppointmentType type;
    private AppointmentStatus status;
    private LocalDateTime scheduledAt;
    private Integer queueOrder;
    private LocalDateTime createdAt;

    /** 표시용 — 클라이언트가 ID 로 다시 조회하지 않도록 함께 내려준다. */
    private String doctorName;
    private String specialty;
    private String organizationName;
}
