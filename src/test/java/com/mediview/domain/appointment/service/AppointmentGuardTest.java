package com.mediview.domain.appointment.service;

import com.mediview.domain.appointment.dto.AppointmentCreateRequest;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.AppointmentType;
import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.organization.entity.DoctorProfile;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.UserRepository;
import com.mediview.global.security.access.AccessGuard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * 예약 생성 관문: 승인된 기관 + 검증된 의사만 예약을 받을 수 있음을 검증한다.
 */
class AppointmentGuardTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private com.mediview.domain.user.repository.UserProfileRepository userProfileRepository;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private com.mediview.domain.intake.repository.IntakeFormRepository intakeFormRepository;
    @Mock private com.mediview.domain.consultation.repository.ConsultSessionRepository consultSessionRepository;
    @Mock private org.springframework.context.ApplicationEventPublisher eventPublisher;

    private AppointmentServiceImpl service;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new AppointmentServiceImpl(appointmentRepository, userRepository, userProfileRepository,
                organizationRepository, doctorProfileRepository, intakeFormRepository, consultSessionRepository,
                eventPublisher, new AccessGuard());

        User patient = user(1L, UserRole.PATIENT);
        User doctor = user(2L, UserRole.DOCTOR);
        lenient().when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(patient));
        lenient().when(userRepository.findById(2L)).thenReturn(Optional.of(doctor));
        lenient().when(appointmentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void tearDown() throws Exception {
        // 테스트 간 인증 상태가 새지 않도록 반드시 비운다.
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        mocks.close();
    }

    /** 취소/변경은 AccessGuard 가 SecurityContext 의 사용자를 본다. */
    private void authenticateAs(Long userId, UserRole role) {
        var principal = new com.mediview.global.security.UserPrincipal(userId, "user@test.com", role);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities()));
    }

    private User user(Long id, UserRole role) {
        User u = User.builder().email("x@test.com").role(role).build();
        u.setId(id);
        return u;
    }

    private Organization org(OrganizationStatus status) {
        Organization o = Organization.builder().name("의원").status(status).build();
        o.setId(3L);
        return o;
    }

    private void stubOrg(OrganizationStatus status) {
        when(organizationRepository.findById(3L)).thenReturn(Optional.of(org(status)));
    }

    private void stubDoctorProfile(DoctorVerificationStatus status) {
        DoctorProfile dp = DoctorProfile.builder()
                .user(user(2L, UserRole.DOCTOR)).organization(org(OrganizationStatus.APPROVED))
                .verificationStatus(status).build();
        when(doctorProfileRepository.findByUserId(2L)).thenReturn(Optional.of(dp));
    }

    private AppointmentCreateRequest request() {
        AppointmentCreateRequest r = new AppointmentCreateRequest();
        r.setDoctorId(2L);
        r.setOrganizationId(3L);
        r.setType(AppointmentType.RESERVED);
        return r;
    }

    @Test
    void rejects_whenOrganizationNotApproved() {
        stubOrg(OrganizationStatus.PENDING);
        assertThatThrownBy(() -> service.createAppointment("p@test.com", request()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejects_whenDoctorProfileMissing() {
        stubOrg(OrganizationStatus.APPROVED);
        when(doctorProfileRepository.findByUserId(2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createAppointment("p@test.com", request()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejects_whenDoctorNotVerified() {
        stubOrg(OrganizationStatus.APPROVED);
        stubDoctorProfile(DoctorVerificationStatus.PENDING);
        assertThatThrownBy(() -> service.createAppointment("p@test.com", request()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void succeeds_whenOrgApprovedAndDoctorVerified() {
        stubOrg(OrganizationStatus.APPROVED);
        stubDoctorProfile(DoctorVerificationStatus.VERIFIED);
        var res = service.createAppointment("p@test.com", request());
        assertThat(res.getDoctorId()).isEqualTo(2L);
    }

    // ---- 취소 / 일정 변경 관문 -------------------------------------------------

    /** 취소·변경 검증을 위한 예약 스텁(환자=1L 소유, 세션 없음). */
    private com.mediview.domain.appointment.entity.Appointment stubAppointment(
            com.mediview.domain.enums.AppointmentStatus status) {
        var appt = com.mediview.domain.appointment.entity.Appointment.builder()
                .patient(user(1L, UserRole.PATIENT))
                .doctor(user(2L, UserRole.DOCTOR))
                .organization(org(OrganizationStatus.APPROVED))
                .type(AppointmentType.RESERVED)
                .status(status)
                .build();
        appt.setId(10L);
        when(appointmentRepository.findById(10L)).thenReturn(Optional.of(appt));
        lenient().when(consultSessionRepository.findByAppointmentId(10L)).thenReturn(Optional.empty());
        return appt;
    }

    @Test
    void cancel_marksCancelled_whenNotStarted() {
        authenticateAs(1L, UserRole.PATIENT);
        var appt = stubAppointment(com.mediview.domain.enums.AppointmentStatus.SCHEDULED);
        var res = service.cancelAppointment(10L, "일정이 생겼어요");
        assertThat(res.getStatus()).isEqualTo(com.mediview.domain.enums.AppointmentStatus.CANCELLED);
        assertThat(appt.getStatus()).isEqualTo(com.mediview.domain.enums.AppointmentStatus.CANCELLED);
    }

    @Test
    void cancel_rejects_whenAlreadyCompleted() {
        authenticateAs(1L, UserRole.PATIENT);
        stubAppointment(com.mediview.domain.enums.AppointmentStatus.COMPLETED);
        assertThatThrownBy(() -> service.cancelAppointment(10L, null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cancel_rejects_whenConsultAlreadyStarted() {
        authenticateAs(1L, UserRole.PATIENT);
        stubAppointment(com.mediview.domain.enums.AppointmentStatus.SCHEDULED);
        // 세션이 이미 만들어졌다면(진료 시작) 되돌리지 않는다.
        when(consultSessionRepository.findByAppointmentId(10L))
                .thenReturn(Optional.of(com.mediview.domain.consultation.entity.ConsultSession.builder().build()));
        assertThatThrownBy(() -> service.cancelAppointment(10L, null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cancel_rejects_whenNotParticipant() {
        authenticateAs(99L, UserRole.PATIENT); // 제3자
        stubAppointment(com.mediview.domain.enums.AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> service.cancelAppointment(10L, null))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void reschedule_setsNewTime_andClearsQueueOrder() {
        authenticateAs(1L, UserRole.PATIENT);
        var appt = stubAppointment(com.mediview.domain.enums.AppointmentStatus.WAITING);
        appt.setQueueOrder(3);
        var future = java.time.LocalDateTime.now().plusDays(1);

        var res = service.rescheduleAppointment(10L, future);

        assertThat(res.getScheduledAt()).isEqualTo(future);
        assertThat(appt.getQueueOrder()).isNull();
        assertThat(appt.getStatus()).isEqualTo(com.mediview.domain.enums.AppointmentStatus.SCHEDULED);
    }

    @Test
    void reschedule_rejects_pastTime() {
        authenticateAs(1L, UserRole.PATIENT);
        assertThatThrownBy(() ->
                service.rescheduleAppointment(10L, java.time.LocalDateTime.now().minusHours(1)))
                .isInstanceOf(BadRequestException.class);
    }
}
