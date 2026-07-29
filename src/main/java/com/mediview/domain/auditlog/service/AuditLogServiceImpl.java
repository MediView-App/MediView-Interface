package com.mediview.domain.auditlog.service;

import com.mediview.domain.auditlog.dto.AuditLogResponse;
import com.mediview.domain.auditlog.entity.AuditLog;
import com.mediview.domain.auditlog.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public void log(Long actorId, String action, String targetType, Long targetId,
                    String ip, String userAgent, String metadataJson, String reason) {
        AuditLog auditLog = AuditLog.builder()
                .actorId(actorId)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .ip(ip)
                .userAgent(userAgent)
                .metadataJson(metadataJson)
                .reason(reason)
                .build();
        auditLogRepository.save(auditLog);
    }

    @Override
    public List<AuditLogResponse> getAllLogs() {
        return auditLogRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public Page<AuditLogResponse> getLogs(String q, boolean reasonOnly, Pageable pageable) {
        String kw = (q != null && !q.isBlank()) ? q.trim() : null;
        return auditLogRepository.searchForAdmin(kw, reasonOnly, pageable).map(this::toResponse);
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .actorId(log.getActorId())
                .action(log.getAction())
                .targetType(log.getTargetType())
                .targetId(log.getTargetId())
                .ip(log.getIp())
                .metadataJson(log.getMetadataJson())
                .reason(log.getReason())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
