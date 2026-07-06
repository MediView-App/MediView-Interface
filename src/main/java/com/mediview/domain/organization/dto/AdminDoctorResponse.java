package com.mediview.domain.organization.dto;

import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.enums.OrganizationStatus;
import lombok.Builder;
import lombok.Data;

/** 관리자 의료진 검증 화면용 응답. */
@Data
@Builder
public class AdminDoctorResponse {

    private Long id;          // DoctorProfile id
    private Long userId;
    private String name;
    private String email;
    private String specialty;
    private Long organizationId;
    private String organizationName;
    private OrganizationStatus organizationStatus;
    private DoctorVerificationStatus verificationStatus;
}
