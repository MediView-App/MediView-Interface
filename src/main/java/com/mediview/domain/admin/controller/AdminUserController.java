package com.mediview.domain.admin.controller;

import com.mediview.domain.admin.dto.AdminUserResponse;
import com.mediview.domain.admin.dto.UserStatusUpdateRequest;
import com.mediview.domain.admin.service.AdminUserService;
import com.mediview.domain.auditlog.Audited;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.enums.UserStatus;
import com.mediview.domain.response.ApiResponse;
import com.mediview.domain.response.PageResponse;
import com.mediview.domain.user.rbac.Permissions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@Tag(name = "Admin User Management", description = "Admin user management APIs")
@SecurityRequirement(name = "BearerAuth")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    @Operation(summary = "List/search users (paged)")
    @PreAuthorize("hasAuthority('" + Permissions.USER_MANAGE + "')")
    public ResponseEntity<ApiResponse<PageResponse<AdminUserResponse>>> list(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String email,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int capped = Math.min(Math.max(size, 1), 100);
        Page<AdminUserResponse> result = adminUserService.listUsers(
                role, status, email,
                PageRequest.of(Math.max(page, 0), capped, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(
                ApiResponse.<PageResponse<AdminUserResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Users retrieved")
                        .data(PageResponse.of(result))
                        .build()
        );
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change user account status (suspend/activate)")
    @PreAuthorize("hasAuthority('" + Permissions.USER_MANAGE + "')")
    @Audited(action = "CHANGE_USER_STATUS", targetType = "User")
    public ResponseEntity<ApiResponse<AdminUserResponse>> changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody UserStatusUpdateRequest request) {
        AdminUserResponse result = adminUserService.changeStatus(id, request.getStatus());
        return ResponseEntity.ok(
                ApiResponse.<AdminUserResponse>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("User status updated")
                        .data(result)
                        .build()
        );
    }
}
