package com.mediview.domain.enums;

/**
 * 의사(면허) 검증 상태. 무자격자가 진료에 배정되는 것을 막는 관문.
 */
public enum DoctorVerificationStatus {
    PENDING,
    VERIFIED,
    REJECTED,
    SUSPENDED
}
