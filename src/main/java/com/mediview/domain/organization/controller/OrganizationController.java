package com.mediview.domain.organization.controller;

import com.mediview.domain.auditlog.Audited;
import com.mediview.domain.enums.DoctorVerificationStatus;
import com.mediview.domain.organization.dto.*;
import com.mediview.domain.organization.service.OrganizationService;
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

import java.util.List;

@RestController
@RequestMapping("/api/admin/organizations")
@RequiredArgsConstructor
@Tag(name = "Organization (Admin)", description = "Organization management APIs")
@SecurityRequirement(name = "BearerAuth")
public class OrganizationController {

    private final OrganizationService organizationService;

    @PostMapping
    @Operation(summary = "Create organization")
    public ResponseEntity<ApiResponse<OrganizationResponse>> create(
            @Valid @RequestBody OrganizationCreateRequest request) {
        OrganizationResponse result = organizationService.createOrganization(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<OrganizationResponse>builder()
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Organization created")
                        .data(result)
                        .build()
        );
    }

    @GetMapping
    @Operation(summary = "List organizations (paged)")
    public ResponseEntity<ApiResponse<PageResponse<OrganizationResponse>>> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int capped = Math.min(Math.max(size, 1), 100);
        Page<OrganizationResponse> result = organizationService.getOrganizations(
                q, PageRequest.of(Math.max(page, 0), capped, Sort.by(Sort.Direction.DESC, "id")));
        return ResponseEntity.ok(
                ApiResponse.<PageResponse<OrganizationResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Organizations retrieved")
                        .data(PageResponse.of(result))
                        .build()
        );
    }

    @PostMapping("/{id}/doctors/invite")
    @Operation(summary = "Invite doctor to organization")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> inviteDoctor(
            @PathVariable Long id,
            @Valid @RequestBody DoctorInviteRequest request) {
        DoctorProfileResponse result = organizationService.inviteDoctor(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<DoctorProfileResponse>builder()
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Doctor invited")
                        .data(result)
                        .build()
        );
    }

    // ---- 승인 워크플로 ------------------------------------------------------

    @GetMapping("/doctors")
    @Operation(summary = "List doctors for verification (paged)")
    @PreAuthorize("hasAuthority('" + Permissions.ORG_APPROVE + "')")
    public ResponseEntity<ApiResponse<PageResponse<AdminDoctorResponse>>> listDoctors(
            @RequestParam(required = false) DoctorVerificationStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int capped = Math.min(Math.max(size, 1), 100);
        Page<AdminDoctorResponse> result = organizationService.listDoctorsForAdmin(
                status, q, PageRequest.of(Math.max(page, 0), capped, Sort.by(Sort.Direction.DESC, "id")));
        return ResponseEntity.ok(
                ApiResponse.<PageResponse<AdminDoctorResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Doctors retrieved")
                        .data(PageResponse.of(result))
                        .build()
        );
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve organization")
    @PreAuthorize("hasAuthority('" + Permissions.ORG_APPROVE + "')")
    @Audited(action = "APPROVE_ORGANIZATION", targetType = "Organization")
    public ResponseEntity<ApiResponse<OrganizationResponse>> approve(@PathVariable Long id) {
        return ok(organizationService.approveOrganization(id), "Organization approved");
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject organization", description = "reason(사유)은 감사 로그에 기록된다")
    @PreAuthorize("hasAuthority('" + Permissions.ORG_APPROVE + "')")
    @Audited(action = "REJECT_ORGANIZATION", targetType = "Organization")
    public ResponseEntity<ApiResponse<OrganizationResponse>> reject(
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {
        return ok(organizationService.rejectOrganization(id), "Organization rejected");
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Suspend organization", description = "reason(사유)은 감사 로그에 기록된다")
    @PreAuthorize("hasAuthority('" + Permissions.ORG_APPROVE + "')")
    @Audited(action = "SUSPEND_ORGANIZATION", targetType = "Organization")
    public ResponseEntity<ApiResponse<OrganizationResponse>> suspend(
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {
        return ok(organizationService.suspendOrganization(id), "Organization suspended");
    }

    @PostMapping("/doctors/{profileId}/verify")
    @Operation(summary = "Verify doctor license")
    @PreAuthorize("hasAuthority('" + Permissions.ORG_APPROVE + "')")
    @Audited(action = "VERIFY_DOCTOR", targetType = "DoctorProfile")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> verifyDoctor(@PathVariable Long profileId) {
        DoctorProfileResponse result = organizationService.verifyDoctor(profileId);
        return ResponseEntity.ok(ApiResponse.<DoctorProfileResponse>builder()
                .statusCode(HttpStatus.OK.value()).message("Doctor verified").data(result).build());
    }

    @PostMapping("/doctors/{profileId}/reject")
    @Operation(summary = "Reject doctor verification", description = "reason(사유)은 감사 로그에 기록된다")
    @PreAuthorize("hasAuthority('" + Permissions.ORG_APPROVE + "')")
    @Audited(action = "REJECT_DOCTOR", targetType = "DoctorProfile")
    public ResponseEntity<ApiResponse<DoctorProfileResponse>> rejectDoctor(
            @PathVariable Long profileId,
            @RequestParam(required = false) String reason) {
        DoctorProfileResponse result = organizationService.rejectDoctor(profileId);
        return ResponseEntity.ok(ApiResponse.<DoctorProfileResponse>builder()
                .statusCode(HttpStatus.OK.value()).message("Doctor rejected").data(result).build());
    }

    private ResponseEntity<ApiResponse<OrganizationResponse>> ok(OrganizationResponse result, String message) {
        return ResponseEntity.ok(ApiResponse.<OrganizationResponse>builder()
                .statusCode(HttpStatus.OK.value()).message(message).data(result).build());
    }
}
