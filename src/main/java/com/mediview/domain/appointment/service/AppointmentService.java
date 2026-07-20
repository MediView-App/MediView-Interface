package com.mediview.domain.appointment.service;

import com.mediview.domain.appointment.dto.AppointmentCreateRequest;
import com.mediview.domain.appointment.dto.AppointmentResponse;
import com.mediview.domain.appointment.dto.DoctorQueueItem;
import com.mediview.domain.appointment.dto.QueueStatusResponse;
import com.mediview.domain.enums.AppointmentStatus;

import java.util.List;

public interface AppointmentService {

    AppointmentResponse createAppointment(String patientEmail, AppointmentCreateRequest request);

    List<AppointmentResponse> getAppointments(String email, AppointmentStatus status);

    AppointmentResponse getAppointment(Long id);

    /** 담당 의료인의 오늘 진료 대기열(완료·취소 제외, 환자명 마스킹). */
    List<DoctorQueueItem> getDoctorQueue(String doctorEmail);

    /** 특정 예약의 대기열 상태(내 순번). 진료 참여자만 조회 가능. */
    QueueStatusResponse getQueueStatus(Long appointmentId);

    /** 내부용(WebSocket): 접근 제어 없이 순번만 계산. 핸드셰이크에서 참여자 검증 후 사용. */
    QueueStatusResponse queuePosition(Long appointmentId);

    /** 예약 취소. 진료 참여자만, 아직 시작되지 않은 예약만 가능. */
    AppointmentResponse cancelAppointment(Long appointmentId, String reason);

    /** 예약 일시 변경. 진료 참여자만, 아직 시작되지 않은 예약만 가능. */
    AppointmentResponse rescheduleAppointment(Long appointmentId, java.time.LocalDateTime scheduledAt);
}
