package com.mediview.domain.auditlog.service;

import com.mediview.domain.auditlog.dto.AuditLogResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AuditLogService {

    void log(Long actorId, String action, String targetType, Long targetId, String ip, String userAgent,
             String metadataJson, String reason);

    List<AuditLogResponse> getAllLogs();

    Page<AuditLogResponse> getLogs(String q, boolean reasonOnly, Pageable pageable);
}
