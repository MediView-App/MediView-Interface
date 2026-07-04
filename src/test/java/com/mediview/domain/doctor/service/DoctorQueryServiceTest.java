package com.mediview.domain.doctor.service;

import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.organization.entity.DoctorProfile;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class DoctorQueryServiceTest {

    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private UserProfileRepository userProfileRepository;

    private DoctorQueryService service;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new DoctorQueryService(doctorProfileRepository, userProfileRepository);
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private User user(Long id) {
        User u = User.builder().email("d@test.com").role(UserRole.DOCTOR).build();
        u.setId(id);
        return u;
    }

    private DoctorProfile profile(Long id, Long userId, String specialty, DoctorVerificationStatus vs, OrganizationStatus os) {
        Organization org = Organization.builder().name("연세의원").status(os).build();
        org.setId(9L);
        DoctorProfile dp = DoctorProfile.builder()
                .user(user(userId)).organization(org).specialty(specialty).verificationStatus(vs).build();
        dp.setId(id);
        return dp;
    }

    private UserProfile userProfile(Long userId, String name) {
        UserProfile up = UserProfile.builder().user(user(userId)).name(name).build();
        return up;
    }

    @Test
    void listBookable_mapsNamesAndFiltersBySpecialty() {
        when(doctorProfileRepository.findBookable(any(), any())).thenReturn(List.of(
                profile(1L, 100L, "내과", DoctorVerificationStatus.VERIFIED, OrganizationStatus.APPROVED),
                profile(2L, 200L, "피부과", DoctorVerificationStatus.VERIFIED, OrganizationStatus.APPROVED)
        ));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(
                userProfile(100L, "김서연"),
                userProfile(200L, "박준호")
        ));

        var all = service.listBookable(null);
        assertThat(all).hasSize(2);
        assertThat(all.get(0).getName()).isEqualTo("김서연");

        var derm = service.listBookable("피부과");
        assertThat(derm).hasSize(1);
        assertThat(derm.get(0).getName()).isEqualTo("박준호");
    }

    @Test
    void getBookable_rejects_whenNotVerified() {
        when(doctorProfileRepository.findById(5L)).thenReturn(Optional.of(
                profile(5L, 300L, "내과", DoctorVerificationStatus.PENDING, OrganizationStatus.APPROVED)));

        assertThatThrownBy(() -> service.getBookable(5L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void getBookable_rejects_whenOrgNotApproved() {
        when(doctorProfileRepository.findById(6L)).thenReturn(Optional.of(
                profile(6L, 400L, "내과", DoctorVerificationStatus.VERIFIED, OrganizationStatus.PENDING)));

        assertThatThrownBy(() -> service.getBookable(6L)).isInstanceOf(NotFoundException.class);
    }
}
