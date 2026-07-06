package com.mediview.domain.organization.service;

import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.organization.entity.DoctorProfile;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class OrganizationServiceImplTest {

    @Mock private OrganizationRepository organizationRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;

    private OrganizationServiceImpl service;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new OrganizationServiceImpl(
                organizationRepository, doctorProfileRepository, userRepository, userProfileRepository);
        when(organizationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(doctorProfileRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private Organization org() {
        Organization o = Organization.builder().name("의원").status(OrganizationStatus.PENDING).build();
        o.setId(1L);
        return o;
    }

    private DoctorProfile profile() {
        User u = User.builder().email("doc@test.com").build();
        u.setId(9L);
        DoctorProfile dp = DoctorProfile.builder()
                .user(u).organization(org())
                .verificationStatus(DoctorVerificationStatus.PENDING).build();
        dp.setId(5L);
        return dp;
    }

    @Test
    void approveOrganization_setsApproved() {
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(org()));
        assertThat(service.approveOrganization(1L).getStatus()).isEqualTo(OrganizationStatus.APPROVED);
    }

    @Test
    void suspendOrganization_setsSuspended() {
        when(organizationRepository.findById(1L)).thenReturn(Optional.of(org()));
        assertThat(service.suspendOrganization(1L).getStatus()).isEqualTo(OrganizationStatus.SUSPENDED);
    }

    @Test
    void verifyDoctor_setsVerifiedWithTimestamp() {
        when(doctorProfileRepository.findById(5L)).thenReturn(Optional.of(profile()));
        var res = service.verifyDoctor(5L);
        assertThat(res.getVerificationStatus()).isEqualTo(DoctorVerificationStatus.VERIFIED);
        assertThat(res.getVerifiedAt()).isNotNull();
    }

    @Test
    void rejectDoctor_setsRejectedAndClearsTimestamp() {
        when(doctorProfileRepository.findById(5L)).thenReturn(Optional.of(profile()));
        var res = service.rejectDoctor(5L);
        assertThat(res.getVerificationStatus()).isEqualTo(DoctorVerificationStatus.REJECTED);
        assertThat(res.getVerifiedAt()).isNull();
    }

    @Test
    void listDoctorsForAdmin_mapsNameEmailAndStatus() {
        when(doctorProfileRepository.findForAdmin(DoctorVerificationStatus.PENDING))
                .thenReturn(java.util.List.of(profile()));
        User u = User.builder().email("doc@test.com").build();
        u.setId(9L);
        when(userProfileRepository.findByUserIdIn(any()))
                .thenReturn(java.util.List.of(UserProfile.builder().user(u).name("김의사").build()));

        var res = service.listDoctorsForAdmin(DoctorVerificationStatus.PENDING);

        assertThat(res).hasSize(1);
        assertThat(res.get(0).getName()).isEqualTo("김의사");
        assertThat(res.get(0).getEmail()).isEqualTo("doc@test.com");
        assertThat(res.get(0).getVerificationStatus()).isEqualTo(DoctorVerificationStatus.PENDING);
    }
}
