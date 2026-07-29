package com.mediview.domain.auditlog.controller;

import com.mediview.domain.auditlog.dto.AuditLogResponse;
import com.mediview.domain.auditlog.service.AuditLogService;
import com.mediview.domain.response.ApiResponse;
import com.mediview.domain.response.PageResponse;
import com.mediview.domain.user.rbac.Permissions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
@Tag(name = "Audit Log (Admin)", description = "Audit log APIs")
@SecurityRequirement(name = "BearerAuth")
public class AuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "List audit logs (paged, newest first)")
    @PreAuthorize("hasAuthority('" + Permissions.AUDIT_READ + "')")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean reasonOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        int capped = Math.min(Math.max(size, 1), 100);
        Page<AuditLogResponse> result = auditLogService.getLogs(
                q, reasonOnly,
                PageRequest.of(Math.max(page, 0), capped, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(
                ApiResponse.<PageResponse<AuditLogResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Audit logs retrieved")
                        .data(PageResponse.of(result))
                        .build()
        );
    }
}
