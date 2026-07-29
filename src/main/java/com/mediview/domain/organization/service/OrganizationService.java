package com.mediview.domain.organization.service;

import com.mediview.domain.organization.dto.DoctorInviteRequest;
import com.mediview.domain.organization.dto.DoctorProfileResponse;
import com.mediview.domain.organization.dto.OrganizationCreateRequest;
import com.mediview.domain.organization.dto.OrganizationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface OrganizationService {

    OrganizationResponse createOrganization(OrganizationCreateRequest request);

    List<OrganizationResponse> getAllOrganizations();

    /** 기관 목록(서버 페이지네이션 + 검색). */
    Page<OrganizationResponse> getOrganizations(String q, Pageable pageable);

    DoctorProfileResponse inviteDoctor(Long organizationId, DoctorInviteRequest request);

    /** 기관 상태 전이(승인/반려/정지). */
    OrganizationResponse approveOrganization(Long organizationId);

    OrganizationResponse rejectOrganization(Long organizationId);

    OrganizationResponse suspendOrganization(Long organizationId);

    /** 의사 면허 검증(승인/반려). */
    DoctorProfileResponse verifyDoctor(Long doctorProfileId);

    DoctorProfileResponse rejectDoctor(Long doctorProfileId);

    /** 관리자용 의료진 목록(검증 상태 필터, null 이면 전체). */
    java.util.List<com.mediview.domain.organization.dto.AdminDoctorResponse> listDoctorsForAdmin(
            com.mediview.domain.enums.DoctorVerificationStatus status);

    /** 관리자용 의료진 목록(서버 페이지네이션 + 검색). */
    Page<com.mediview.domain.organization.dto.AdminDoctorResponse> listDoctorsForAdmin(
            com.mediview.domain.enums.DoctorVerificationStatus status, String q, Pageable pageable);
}
