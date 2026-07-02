package com.mediview.domain.user.rbac;

import com.mediview.domain.enums.UserRole;

import java.util.List;
import java.util.Map;

/**
 * RBAC 권한 코드 카탈로그와 기본 역할-권한 매핑.
 * 권한 코드는 JWT 의 perms 클레임과 {@code @PreAuthorize("hasAuthority('...')")} 에서 사용한다.
 */
public final class Permissions {

    private Permissions() {
    }

    public static final String APPOINTMENT_READ = "APPOINTMENT_READ";
    public static final String APPOINTMENT_WRITE = "APPOINTMENT_WRITE";
    public static final String PAYMENT_WRITE = "PAYMENT_WRITE";
    public static final String REFUND_WRITE = "REFUND_WRITE";
    public static final String CONSULT_READ = "CONSULT_READ";
    public static final String CONSULT_WRITE = "CONSULT_WRITE";
    public static final String KYC_VERIFY = "KYC_VERIFY";
    public static final String AUDIT_READ = "AUDIT_READ";
    public static final String POLICY_WRITE = "POLICY_WRITE";
    public static final String USER_MANAGE = "USER_MANAGE";
    public static final String DASHBOARD_READ = "DASHBOARD_READ";
    public static final String REPORT_GENERATE = "REPORT_GENERATE";
    public static final String ORG_APPROVE = "ORG_APPROVE";

    /** 전체 권한 목록(시드용). */
    public static final List<String> ALL = List.of(
            APPOINTMENT_READ, APPOINTMENT_WRITE, PAYMENT_WRITE, REFUND_WRITE,
            CONSULT_READ, CONSULT_WRITE, KYC_VERIFY, AUDIT_READ, POLICY_WRITE,
            USER_MANAGE, DASHBOARD_READ, REPORT_GENERATE, ORG_APPROVE);

    /** 기본 역할별 권한 매핑(시드용). 역할 이름은 {@link UserRole} 와 일치시킨다. */
    public static final Map<UserRole, List<String>> ROLE_DEFAULTS = Map.of(
            UserRole.PATIENT, List.of(
                    APPOINTMENT_READ, APPOINTMENT_WRITE, PAYMENT_WRITE,
                    CONSULT_READ, CONSULT_WRITE, KYC_VERIFY),
            UserRole.DOCTOR, List.of(
                    APPOINTMENT_READ, CONSULT_READ, CONSULT_WRITE),
            UserRole.ADMIN, ALL
    );
}
