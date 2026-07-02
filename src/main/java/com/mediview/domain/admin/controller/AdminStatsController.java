package com.mediview.domain.admin.controller;

import com.mediview.domain.admin.dto.AdminOverviewResponse;
import com.mediview.domain.admin.service.AdminStatsService;
import com.mediview.domain.response.ApiResponse;
import com.mediview.domain.user.rbac.Permissions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
@Tag(name = "Admin Dashboard", description = "Admin statistics APIs")
@SecurityRequirement(name = "BearerAuth")
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    @GetMapping("/overview")
    @Operation(summary = "Platform overview statistics")
    @PreAuthorize("hasAuthority('" + Permissions.DASHBOARD_READ + "')")
    public ResponseEntity<ApiResponse<AdminOverviewResponse>> overview() {
        AdminOverviewResponse result = adminStatsService.overview();
        return ResponseEntity.ok(
                ApiResponse.<AdminOverviewResponse>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Overview retrieved")
                        .data(result)
                        .build()
        );
    }
}
