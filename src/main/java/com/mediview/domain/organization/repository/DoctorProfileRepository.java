package com.mediview.domain.organization.repository;

import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.organization.entity.DoctorProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, Long> {

    Optional<DoctorProfile> findByUserId(Long userId);

    List<DoctorProfile> findByOrganizationId(Long organizationId);

    /**
     * 환자에게 노출 가능한 의료진: 면허 검증(VERIFIED) + 소속 기관 승인(APPROVED).
     * user/organization 을 함께 로딩해 N+1 을 피한다.
     */
    @Query("select dp from DoctorProfile dp " +
            "join fetch dp.organization o " +
            "join fetch dp.user " +
            "where dp.verificationStatus = :status and o.status = :orgStatus")
    List<DoctorProfile> findBookable(
            @Param("status") DoctorVerificationStatus status,
            @Param("orgStatus") OrganizationStatus orgStatus);
}
