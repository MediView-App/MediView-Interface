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
    @Mock private org.springframework.context.ApplicationEventPublisher eventPublisher;

    private AppointmentServiceImpl service;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new AppointmentServiceImpl(appointmentRepository, userRepository, userProfileRepository,
                organizationRepository, doctorProfileRepository, intakeFormRepository, eventPublisher,
                new AccessGuard());

        User patient = user(1L, UserRole.PATIENT);
        User doctor = user(2L, UserRole.DOCTOR);
        lenient().when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(patient));
        lenient().when(userRepository.findById(2L)).thenReturn(Optional.of(doctor));
        lenient().when(appointmentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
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
}
