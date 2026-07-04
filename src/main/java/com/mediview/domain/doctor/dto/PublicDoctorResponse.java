package com.mediview.domain.doctor.dto;

import lombok.Builder;
import lombok.Data;

/** 환자에게 노출되는 의료진 정보(공개 프로필). */
@Data
@Builder
public class PublicDoctorResponse {

    private Long id;          // DoctorProfile id
    private Long userId;
    private String name;
    private String specialty;
    private Long organizationId;
    private String organizationName;
    private boolean verified;
}
