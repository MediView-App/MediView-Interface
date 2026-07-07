package com.mediview.domain.appointment.service;

import com.mediview.domain.appointment.dto.AppointmentCreateRequest;
import com.mediview.domain.appointment.dto.AppointmentResponse;
import com.mediview.domain.appointment.dto.DoctorQueueItem;
import com.mediview.domain.enums.AppointmentStatus;

import java.util.List;

public interface AppointmentService {

    AppointmentResponse createAppointment(String patientEmail, AppointmentCreateRequest request);

    List<AppointmentResponse> getAppointments(String email, AppointmentStatus status);

    AppointmentResponse getAppointment(Long id);

    /** 담당 의료인의 오늘 진료 대기열(완료·취소 제외, 환자명 마스킹). */
    List<DoctorQueueItem> getDoctorQueue(String doctorEmail);
}
