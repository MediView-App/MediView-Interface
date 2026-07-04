package com.mediview.domain.document.repository;

import com.mediview.domain.document.entity.Document;
import com.mediview.domain.enums.DocumentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByAppointmentId(Long appointmentId);

    List<Document> findByStatus(DocumentStatus status);

    /**
     * 특정 환자에게 발급된(status) 서류. 담당의/기관을 함께 로딩해 N+1 을 피한다.
     */
    @Query("select d from Document d " +
            "join fetch d.appointment a " +
            "join fetch a.doctor " +
            "join fetch a.organization " +
            "where a.patient.id = :patientId and d.status = :status " +
            "order by d.issuedAt desc")
    List<Document> findIssuedByPatient(
            @Param("patientId") Long patientId,
            @Param("status") DocumentStatus status);
}
