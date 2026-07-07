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
    /** 사전 문진 요약(의료진용). 없으면 null. */
    private String chiefComplaint;
    /** 트리아지 수준: LOW / MEDIUM / HIGH */
    private String triage;
}
