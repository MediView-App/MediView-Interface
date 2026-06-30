package com.mediview.domain.consultation.repository;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.consultation.entity.ConsultSession;
import com.mediview.domain.enums.AppointmentStatus;
import com.mediview.domain.enums.AppointmentType;
import com.mediview.domain.enums.ConsultChannel;
import com.mediview.domain.enums.ConsultStatus;
import com.mediview.domain.enums.OrganizationStatus;
import com.mediview.domain.enums.OrganizationType;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.OrganizationRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * IDOR 방어의 핵심인 참여자 판별 쿼리를 검증한다.
 * 참여자(환자/담당의)만 true, 제3자는 false 여야 한다.
 *
 * 풀 컨텍스트(@SpringBootTest, 기본 MOCK 웹 환경)로 띄워 테스트 H2 + 시크릿 주입으로 부팅까지 함께 검증한다.
 */
@SpringBootTest
@Transactional
class ConsultSessionRepositoryTest {

    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private ConsultSessionRepository sessionRepository;

    private Long patientId;
    private Long doctorId;
    private Long strangerId;
    private Long sessionId;
    private String roomId;

    @BeforeEach
    void setUp() {
        User patient = persistUser("patient@test.com", UserRole.PATIENT);
        User doctor = persistUser("doctor@test.com", UserRole.DOCTOR);
        User stranger = persistUser("stranger@test.com", UserRole.PATIENT);
        patientId = patient.getId();
        doctorId = doctor.getId();
        strangerId = stranger.getId();

        Organization org = organizationRepository.save(Organization.builder()
                .name("테스트의원").type(OrganizationType.CLINIC).bizNo("123-45-67890")
                .status(OrganizationStatus.APPROVED).build());

        Appointment appointment = appointmentRepository.save(Appointment.builder()
                .patient(patient).doctor(doctor).organization(org)
                .type(AppointmentType.QUEUE)
                .status(AppointmentStatus.IN_PROGRESS)
                .build());

        roomId = "room-uuid-1";
        ConsultSession session = sessionRepository.save(ConsultSession.builder()
                .appointment(appointment).channel(ConsultChannel.VIDEO)
                .status(ConsultStatus.IN_PROGRESS).webrtcRoomId(roomId).build());
        sessionId = session.getId();
    }

    private User persistUser(String email, UserRole role) {
        return userRepository.save(User.builder().email(email).passwordHash("x").role(role).build());
    }

    @Test
    void isParticipant_true_forPatientAndDoctor() {
        assertThat(sessionRepository.isParticipant(sessionId, patientId)).isTrue();
        assertThat(sessionRepository.isParticipant(sessionId, doctorId)).isTrue();
    }

    @Test
    void isParticipant_false_forStranger() {
        assertThat(sessionRepository.isParticipant(sessionId, strangerId)).isFalse();
    }

    @Test
    void isParticipantByRoom_respectsParticipants() {
        assertThat(sessionRepository.isParticipantByRoom(roomId, patientId)).isTrue();
        assertThat(sessionRepository.isParticipantByRoom(roomId, doctorId)).isTrue();
        assertThat(sessionRepository.isParticipantByRoom(roomId, strangerId)).isFalse();
    }

    @Test
    void isParticipantByRoom_false_forUnknownRoom() {
        assertThat(sessionRepository.isParticipantByRoom("nonexistent-room", patientId)).isFalse();
    }
}
