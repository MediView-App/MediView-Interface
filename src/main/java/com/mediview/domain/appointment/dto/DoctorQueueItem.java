package com.mediview.domain.appointment.dto;

import com.mediview.domain.enums.AppointmentStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DoctorQueueItem {

    private Long appointmentId;
    private String patientName;
    private AppointmentStatus status;
    private LocalDateTime scheduledAt;
    private Integer queueOrder;
}
