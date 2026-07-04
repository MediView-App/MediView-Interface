package com.mediview.domain.doctor.controller;

import com.mediview.domain.doctor.dto.PublicDoctorResponse;
import com.mediview.domain.doctor.service.DoctorQueryService;
import com.mediview.domain.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 환자용 의료진 조회 API. 인증된 사용자면 접근 가능하며,
 * 검증된(VERIFIED) + 승인 기관 소속 의료진만 노출된다.
 */
@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
@Tag(name = "Doctor", description = "Doctor discovery APIs")
@SecurityRequirement(name = "BearerAuth")
public class DoctorController {

    private final DoctorQueryService doctorQueryService;

    @GetMapping
    @Operation(summary = "List bookable doctors")
    public ResponseEntity<ApiResponse<List<PublicDoctorResponse>>> list(
            @RequestParam(required = false) String specialty) {
        List<PublicDoctorResponse> result = doctorQueryService.listBookable(specialty);
        return ResponseEntity.ok(
                ApiResponse.<List<PublicDoctorResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Doctors retrieved")
                        .data(result)
                        .build()
        );
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get doctor detail")
    public ResponseEntity<ApiResponse<PublicDoctorResponse>> get(@PathVariable Long id) {
        PublicDoctorResponse result = doctorQueryService.getBookable(id);
        return ResponseEntity.ok(
                ApiResponse.<PublicDoctorResponse>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Doctor retrieved")
                        .data(result)
                        .build()
        );
    }
}
