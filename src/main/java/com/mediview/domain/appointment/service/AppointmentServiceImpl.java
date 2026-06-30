package com.mediview.domain.appointment.service;

import com.mediview.domain.appointment.dto.AppointmentCreateRequest;
import com.mediview.domain.appointment.dto.AppointmentResponse;
import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.AppointmentStatus;
import com.mediview.domain.enums.AppointmentType;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.UserRepository;
import com.mediview.global.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentServiceImpl implements AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;

    @Override
    @Transactional
    public AppointmentResponse createAppointment(String patientEmail, AppointmentCreateRequest request) {
        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() -> new NotFoundException("Patient not found"));

        User doctor = userRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new NotFoundException("Doctor not found"));

        Organization org = organizationRepository.findById(request.getOrganizationId())
                .orElseThrow(() -> new NotFoundException("Organization not found"));

        Integer queueOrder = null;
        if (request.getType() == AppointmentType.QUEUE) {
            // 같은 의사에 대한 동시 대기예약이 같은 순번을 받지 않도록, 의사 행을 잠가 채번을 직렬화한다.
            userRepository.findByIdForUpdate(doctor.getId());
            List<Appointment> waiting = appointmentRepository.findByDoctorIdAndStatus(
                    doctor.getId(), AppointmentStatus.WAITING);
            queueOrder = waiting.size() + 1;
        }

        Appointment appointment = Appointment.builder()
                .patient(patient)
                .doctor(doctor)
                .organization(org)
                .type(request.getType())
                .status(request.getType() == AppointmentType.QUEUE
                        ? AppointmentStatus.WAITING : AppointmentStatus.SCHEDULED)
                .scheduledAt(request.getScheduledAt())
                .queueOrder(queueOrder)
                .build();
        appointmentRepository.save(appointment);

        return toResponse(appointment);
    }

    @Override
    public List<AppointmentResponse> getAppointments(String email, AppointmentStatus status) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        List<Appointment> appointments;
        if (status != null) {
            appointments = appointmentRepository.findByPatientIdAndStatus(user.getId(), status);
        } else {
            appointments = appointmentRepository.findByPatientId(user.getId());
        }

        return appointments.stream().map(this::toResponse).toList();
    }

    @Override
    public AppointmentResponse getAppointment(Long id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + id));

        // IDOR 방지: 예약의 환자/담당의(또는 관리자)만 조회할 수 있다.
        if (!SecurityUtils.isAdmin()) {
            Long userId = SecurityUtils.getCurrentUserId();
            boolean participant = appointment.getPatient().getId().equals(userId)
                    || appointment.getDoctor().getId().equals(userId);
            if (!participant) {
                throw new AccessDeniedException("해당 예약의 참여자가 아닙니다.");
            }
        }
        return toResponse(appointment);
    }

    private AppointmentResponse toResponse(Appointment a) {
        return AppointmentResponse.builder()
                .id(a.getId())
                .patientId(a.getPatient().getId())
                .doctorId(a.getDoctor().getId())
                .organizationId(a.getOrganization().getId())
                .type(a.getType())
                .status(a.getStatus())
                .scheduledAt(a.getScheduledAt())
                .queueOrder(a.getQueueOrder())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
