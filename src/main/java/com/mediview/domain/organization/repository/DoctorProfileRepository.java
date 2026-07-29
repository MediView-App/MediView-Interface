package com.mediview.domain.organization.repository;

import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.organization.entity.DoctorProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, Long> {

    Optional<DoctorProfile> findByUserId(Long userId);

    List<DoctorProfile> findByOrganizationId(Long organizationId);

    long countByVerificationStatus(DoctorVerificationStatus status);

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

    /**
     * 관리자용 의료진 목록. status 가 null 이면 전체, 아니면 해당 검증 상태만.
     */
    @Query("select dp from DoctorProfile dp " +
            "join fetch dp.organization " +
            "join fetch dp.user " +
            "where (:status is null or dp.verificationStatus = :status) " +
            "order by dp.id desc")
    List<DoctorProfile> findForAdmin(@Param("status") DoctorVerificationStatus status);

    /**
     * 관리자 의료진 목록(서버 페이지네이션 + 검색). ToOne fetch join 이라 페이지네이션 안전.
     * 검색은 이메일·전문과·기관명 부분일치(이름은 별도 테이블이라 제외).
     */
    @Query(value = "select dp from DoctorProfile dp " +
            "join fetch dp.organization " +
            "join fetch dp.user " +
            "where (:status is null or dp.verificationStatus = :status) " +
            "and (:q is null " +
            "     or lower(dp.user.email) like lower(concat('%', :q, '%')) " +
            "     or (dp.specialty is not null and lower(dp.specialty) like lower(concat('%', :q, '%'))) " +
            "     or lower(dp.organization.name) like lower(concat('%', :q, '%')))",
            countQuery = "select count(dp) from DoctorProfile dp " +
                    "where (:status is null or dp.verificationStatus = :status) " +
                    "and (:q is null " +
                    "     or lower(dp.user.email) like lower(concat('%', :q, '%')) " +
                    "     or (dp.specialty is not null and lower(dp.specialty) like lower(concat('%', :q, '%'))) " +
                    "     or lower(dp.organization.name) like lower(concat('%', :q, '%')))")
    Page<DoctorProfile> findForAdmin(@Param("status") DoctorVerificationStatus status,
                                     @Param("q") String q, Pageable pageable);
}
