package com.mediview.domain.auditlog.repository;

import com.mediview.domain.auditlog.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByActorId(Long actorId);

    List<AuditLog> findByTargetTypeAndTargetId(String targetType, Long targetId);

    /** 관리자 감사 로그 검색 — 동작·사유·대상타입 부분일치 + 사유 보유만 필터. */
    @Query("""
            select a from AuditLog a
            where (:reasonOnly = false or a.reason is not null)
              and (:q is null
                   or lower(a.action) like lower(concat('%', :q, '%'))
                   or (a.reason is not null and lower(a.reason) like lower(concat('%', :q, '%')))
                   or (a.targetType is not null and lower(a.targetType) like lower(concat('%', :q, '%'))))
            """)
    Page<AuditLog> searchForAdmin(@Param("q") String q, @Param("reasonOnly") boolean reasonOnly, Pageable pageable);
}
