package com.mediview.global.security.access;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.user.entity.User;
import com.mediview.global.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccessGuardTest {

    private final AccessGuard guard = new AccessGuard();

    private static final Long PATIENT = 1L;
    private static final Long DOCTOR = 2L;
    private static final Long STRANGER = 3L;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void authAs(Long id, UserRole role) {
        UserPrincipal p = new UserPrincipal(id, "u@test.com", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private Appointment appointment() {
        User patient = User.builder().role(UserRole.PATIENT).build();
        patient.setId(PATIENT);
        User doctor = User.builder().role(UserRole.DOCTOR).build();
        doctor.setId(DOCTOR);
        Appointment a = Appointment.builder().patient(patient).doctor(doctor).build();
        a.setId(10L);
        return a;
    }

    @Test
    void participant_allowsPatientAndDoctor_deniesStranger() {
        Appointment a = appointment();

        authAs(PATIENT, UserRole.PATIENT);
        assertThatCode(() -> guard.assertAppointmentParticipant(a)).doesNotThrowAnyException();

        authAs(DOCTOR, UserRole.DOCTOR);
        assertThatCode(() -> guard.assertAppointmentParticipant(a)).doesNotThrowAnyException();

        authAs(STRANGER, UserRole.PATIENT);
        assertThatThrownBy(() -> guard.assertAppointmentParticipant(a))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void doctorOnly_deniesPatient() {
        Appointment a = appointment();

        authAs(DOCTOR, UserRole.DOCTOR);
        assertThatCode(() -> guard.assertAppointmentDoctor(a)).doesNotThrowAnyException();

        authAs(PATIENT, UserRole.PATIENT);
        assertThatThrownBy(() -> guard.assertAppointmentDoctor(a))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void owner_deniesNonOwner_butAdminAlwaysPasses() {
        authAs(PATIENT, UserRole.PATIENT);
        assertThatCode(() -> guard.assertOwner(PATIENT)).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.assertOwner(STRANGER)).isInstanceOf(AccessDeniedException.class);

        authAs(99L, UserRole.ADMIN);
        assertThat(guard.isAdmin()).isTrue();
        assertThatCode(() -> guard.assertOwner(STRANGER)).doesNotThrowAnyException();
        assertThatCode(() -> guard.assertAppointmentDoctor(appointment())).doesNotThrowAnyException();
    }
}
