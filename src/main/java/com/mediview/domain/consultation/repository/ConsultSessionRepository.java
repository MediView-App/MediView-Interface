package com.mediview.domain.consultation.repository;

import com.mediview.domain.consultation.entity.ConsultSession;
import com.mediview.domain.enums.ConsultStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConsultSessionRepository extends JpaRepository<ConsultSession, Long> {

    Optional<ConsultSession> findByAppointmentId(Long appointmentId);

    List<ConsultSession> findByStatus(ConsultStatus status);

    /**
     * 해당 사용자가 세션의 참여자(예약의 환자 또는 담당의)인지 검사한다.
     */
    @Query("select case when count(s) > 0 then true else false end " +
            "from ConsultSession s " +
            "where s.id = :sessionId " +
            "and (s.appointment.patient.id = :userId or s.appointment.doctor.id = :userId)")
    boolean isParticipant(@Param("sessionId") Long sessionId, @Param("userId") Long userId);

    /**
     * WebRTC roomId 기준으로 참여자 여부를 검사한다.
     */
    @Query("select case when count(s) > 0 then true else false end " +
            "from ConsultSession s " +
            "where s.webrtcRoomId = :roomId " +
            "and (s.appointment.patient.id = :userId or s.appointment.doctor.id = :userId)")
    boolean isParticipantByRoom(@Param("roomId") String roomId, @Param("userId") Long userId);
}
