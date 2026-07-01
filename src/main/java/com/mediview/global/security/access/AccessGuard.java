package com.mediview.global.security.access;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.global.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 리소스 접근 인가를 한 곳에서 강제하는 공통 컴포넌트("양식").
 *
 * 소유권/참여자 검증 로직을 각 서비스에 흩어 놓으면 누락이 구조적으로 발생한다(진단서·문진·정산이 그랬다).
 * 민감 리소스에 접근하는 서비스는 반드시 이 컴포넌트를 거치도록 한다.
 *
 * 모든 검증은 관리자(ADMIN)에게는 통과시키고, 위반 시 {@link AccessDeniedException} 을 던진다.
 * 상태를 갖지 않으며 {@link SecurityUtils} 로 현재 인증 주체를 조회한다.
 */
@Component
public class AccessGuard {

    public Long currentUserId() {
        return SecurityUtils.getCurrentUserId();
    }

    public boolean isAdmin() {
        return SecurityUtils.isAdmin();
    }

    /** 진료(예약)의 환자 또는 담당의(또는 관리자)만 접근을 허용한다. */
    public void assertAppointmentParticipant(Appointment appointment) {
        if (isAdmin()) {
            return;
        }
        Long userId = currentUserId();
        boolean participant = appointment.getPatient().getId().equals(userId)
                || appointment.getDoctor().getId().equals(userId);
        if (!participant) {
            throw new AccessDeniedException("해당 진료의 참여자가 아닙니다.");
        }
    }

    /** 진단서 발급/승인 등 의료 행위는 담당 의료인(또는 관리자)만 허용한다. */
    public void assertAppointmentDoctor(Appointment appointment) {
        if (isAdmin()) {
            return;
        }
        if (!appointment.getDoctor().getId().equals(currentUserId())) {
            throw new AccessDeniedException("담당 의료인만 수행할 수 있습니다.");
        }
    }

    /** 특정 사용자 소유 리소스는 본인(또는 관리자)만 허용한다. */
    public void assertOwner(Long ownerUserId) {
        if (isAdmin()) {
            return;
        }
        if (ownerUserId == null || !ownerUserId.equals(currentUserId())) {
            throw new AccessDeniedException("본인의 리소스가 아닙니다.");
        }
    }
}
