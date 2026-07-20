package com.mediview.domain.appointment.service;

import com.mediview.domain.appointment.dto.AppointmentCreateRequest;
import com.mediview.domain.appointment.dto.AppointmentResponse;
import com.mediview.domain.appointment.dto.DoctorQueueItem;
import com.mediview.domain.appointment.dto.QueueStatusResponse;
import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.AppointmentStatus;
import com.mediview.domain.enums.AppointmentType;
import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.organization.entity.DoctorProfile;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.domain.user.repository.UserRepository;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@lombok.extern.slf4j.Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentServiceImpl implements AppointmentService {

    private static final Set<AppointmentStatus> ACTIVE_QUEUE = EnumSet.of(
            AppointmentStatus.SCHEDULED, AppointmentStatus.WAITING, AppointmentStatus.IN_PROGRESS);

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final OrganizationRepository organizationRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final com.mediview.domain.intake.repository.IntakeFormRepository intakeFormRepository;
    private final com.mediview.domain.consultation.repository.ConsultSessionRepository consultSessionRepository;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public AppointmentResponse createAppointment(String patientEmail, AppointmentCreateRequest request) {
        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() -> new NotFoundException("Patient not found"));

        User doctor = userRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new NotFoundException("Doctor not found"));

        Organization org = organizationRepository.findById(request.getOrganizationId())
                .orElseThrow(() -> new NotFoundException("Organization not found"));

        // 진료 안전 관문: 승인된 기관 + 검증된 담당의만 예약을 받을 수 있다(무자격 진료 차단).
        if (org.getStatus() != OrganizationStatus.APPROVED) {
            throw new BadRequestException("승인되지 않은 기관입니다.");
        }
        DoctorProfile doctorProfile = doctorProfileRepository.findByUserId(doctor.getId())
                .orElseThrow(() -> new BadRequestException("의사 프로필이 없어 예약할 수 없습니다."));
        if (doctorProfile.getVerificationStatus() != DoctorVerificationStatus.VERIFIED) {
            throw new BadRequestException("면허 검증이 완료되지 않은 의사입니다.");
        }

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

        // 대기열이 바뀌었으니 해당 의료인의 대기 화면들에 실시간 반영.
        eventPublisher.publishEvent(
                new com.mediview.domain.appointment.event.QueueChangedEvent(doctor.getId()));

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

        // 담당의 이름은 배치 조회(N+1 방지)
        List<Long> doctorIds = appointments.stream()
                .map(a -> a.getDoctor().getId()).distinct().toList();
        Map<Long, String> nameByDoctorId = doctorIds.isEmpty() ? Map.of()
                : userProfileRepository.findByUserIdIn(doctorIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (x, y) -> x));

        return appointments.stream()
                .map(a -> toResponse(a, nameByDoctorId.get(a.getDoctor().getId())))
                .toList();
    }

    @Override
    public List<DoctorQueueItem> getDoctorQueue(String doctorEmail) {
        User doctor = userRepository.findByEmail(doctorEmail)
                .orElseThrow(() -> new NotFoundException("User not found"));

        List<Appointment> queue = appointmentRepository.findByDoctorId(doctor.getId()).stream()
                .filter(a -> ACTIVE_QUEUE.contains(a.getStatus()))
                .sorted(Comparator.comparing(Appointment::getQueueOrder,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        List<Long> patientIds = queue.stream().map(a -> a.getPatient().getId()).distinct().toList();
        Map<Long, String> nameByUserId = patientIds.isEmpty() ? Map.of()
                : userProfileRepository.findByUserIdIn(patientIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (a, b) -> a));

        // 예약별 최신 문진 요약(있으면). 진료 참여자인 담당의만 이 목록을 받으므로 노출 가능하다.
        List<Long> apptIds = queue.stream().map(Appointment::getId).toList();
        Map<Long, com.mediview.domain.intake.entity.IntakeForm> intakeByAppt = apptIds.isEmpty() ? Map.of()
                : intakeFormRepository.findByAppointmentIdIn(apptIds).stream()
                .collect(Collectors.toMap(f -> f.getAppointment().getId(), f -> f,
                        (a, b) -> a.getId() >= b.getId() ? a : b));

        return queue.stream()
                .map(a -> {
                    var intake = intakeByAppt.get(a.getId());
                    return DoctorQueueItem.builder()
                            .appointmentId(a.getId())
                            .patientName(mask(nameByUserId.get(a.getPatient().getId())))
                            .status(a.getStatus())
                            .scheduledAt(a.getScheduledAt())
                            .queueOrder(a.getQueueOrder())
                            .chiefComplaint(intake != null ? intake.getAiSummary() : null)
                            .triage(intake != null ? intake.getTriage() : null)
                            .build();
                })
                .toList();
    }

    @Override
    public QueueStatusResponse getQueueStatus(Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));
        accessGuard.assertAppointmentParticipant(appointment);
        return toQueueStatus(appointment);
    }

    @Override
    @Transactional(readOnly = true)
    public QueueStatusResponse queuePosition(Long appointmentId) {
        // WebSocket 핸들러 전용: 핸드셰이크에서 참여자 검증이 끝난 뒤 호출된다(별도 SecurityContext 없음).
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));
        return toQueueStatus(appointment);
    }

    private QueueStatusResponse toQueueStatus(Appointment appointment) {
        AppointmentStatus status = appointment.getStatus();
        int position;
        if (status == AppointmentStatus.IN_PROGRESS) {
            position = 0;
        } else if (!ACTIVE_QUEUE.contains(status)) {
            position = -1; // 종료/취소
        } else {
            Integer myOrder = appointment.getQueueOrder();
            position = (int) appointmentRepository.findByDoctorId(appointment.getDoctor().getId()).stream()
                    .filter(a -> !a.getId().equals(appointment.getId()))
                    .filter(a -> ACTIVE_QUEUE.contains(a.getStatus()))
                    .filter(a -> {
                        if (a.getStatus() == AppointmentStatus.IN_PROGRESS) {
                            return true; // 진행 중인 진료는 항상 내 앞
                        }
                        Integer o = a.getQueueOrder();
                        return myOrder != null && o != null && o < myOrder;
                    })
                    .count();
        }

        return QueueStatusResponse.builder()
                .appointmentId(appointment.getId())
                .status(status)
                .position(position)
                .build();
    }

    private String mask(String name) {
        if (name == null || name.isBlank()) {
            return "환자";
        }
        if (name.length() <= 2) {
            return name.charAt(0) + "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }

    @Override
    public AppointmentResponse getAppointment(Long id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + id));

        // IDOR 방지: 예약의 환자/담당의(또는 관리자)만 조회할 수 있다.
        accessGuard.assertAppointmentParticipant(appointment);
        return toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse cancelAppointment(Long appointmentId, String reason) {
        Appointment appointment = loadCancellable(appointmentId);

        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointmentRepository.save(appointment);

        // 대기열이 당겨지므로 같은 의료인의 대기 화면들에 즉시 반영.
        eventPublisher.publishEvent(
                new com.mediview.domain.appointment.event.QueueChangedEvent(appointment.getDoctor().getId()));

        log.info("Appointment cancelled: id={}, reason={}", appointmentId, reason);
        return toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse rescheduleAppointment(Long appointmentId, LocalDateTime scheduledAt) {
        if (scheduledAt == null) {
            throw new BadRequestException("변경할 일시를 지정해 주세요.");
        }
        if (scheduledAt.isBefore(LocalDateTime.now())) {
            throw new BadRequestException("과거 시각으로는 변경할 수 없습니다.");
        }

        Appointment appointment = loadCancellable(appointmentId);
        appointment.setScheduledAt(scheduledAt);
        // 대기(QUEUE)였더라도 시간을 지정하면 예약 진료로 전환한다.
        appointment.setStatus(AppointmentStatus.SCHEDULED);
        appointment.setQueueOrder(null);
        appointmentRepository.save(appointment);

        eventPublisher.publishEvent(
                new com.mediview.domain.appointment.event.QueueChangedEvent(appointment.getDoctor().getId()));

        return toResponse(appointment);
    }

    /** 취소/변경 공통 검증 — 참여자 여부 + 아직 진행되지 않았는지. */
    private Appointment loadCancellable(Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));

        accessGuard.assertAppointmentParticipant(appointment);

        AppointmentStatus status = appointment.getStatus();
        if (status == AppointmentStatus.CANCELLED) {
            throw new BadRequestException("이미 취소된 예약입니다.");
        }
        if (status == AppointmentStatus.COMPLETED) {
            throw new BadRequestException("이미 완료된 진료는 변경할 수 없습니다.");
        }
        if (status == AppointmentStatus.IN_PROGRESS) {
            throw new BadRequestException("진행 중인 진료는 변경할 수 없습니다.");
        }
        // 진료가 이미 시작되어 세션이 만들어졌다면 되돌리지 않는다.
        if (consultSessionRepository.findByAppointmentId(appointmentId).isPresent()) {
            throw new BadRequestException("이미 시작된 진료입니다.");
        }
        return appointment;
    }

    private AppointmentResponse toResponse(Appointment a) {
        String doctorName = userProfileRepository.findByUserId(a.getDoctor().getId())
                .map(UserProfile::getName).orElse(null);
        return toResponse(a, doctorName);
    }

    /** 목록용 — 이름을 미리 조회해 넘겨 N+1 을 피한다. */
    private AppointmentResponse toResponse(Appointment a, String doctorName) {
        String specialty = doctorProfileRepository.findByUserId(a.getDoctor().getId())
                .map(DoctorProfile::getSpecialty).orElse(null);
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
                .doctorName(doctorName)
                .specialty(specialty)
                .organizationName(a.getOrganization().getName())
                .build();
    }
}
