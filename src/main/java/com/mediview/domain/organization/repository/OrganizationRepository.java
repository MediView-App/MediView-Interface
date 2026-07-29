package com.mediview.domain.organization.repository;

import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.organization.entity.Organization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    Optional<Organization> findByBizNo(String bizNo);

    List<Organization> findByStatus(OrganizationStatus status);

    long countByStatus(OrganizationStatus status);

    boolean existsByBizNo(String bizNo);

    /** 관리자 기관 검색 — 기관명·사업자번호·연락처·주소 부분일치 + 서버 페이지네이션. */
    @Query("""
            select o from Organization o
            where (:q is null
                   or lower(o.name) like lower(concat('%', :q, '%'))
                   or o.bizNo like concat('%', :q, '%')
                   or (o.phone is not null and o.phone like concat('%', :q, '%'))
                   or (o.address is not null and lower(o.address) like lower(concat('%', :q, '%'))))
            """)
    Page<Organization> searchForAdmin(@Param("q") String q, Pageable pageable);
}
