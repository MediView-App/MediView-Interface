package com.mediview.domain.review.controller;

import com.mediview.domain.response.ApiResponse;
import com.mediview.domain.review.dto.DoctorReviewSummary;
import com.mediview.domain.review.dto.ReviewCreateRequest;
import com.mediview.domain.review.dto.ReviewResponse;
import com.mediview.domain.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
@Tag(name = "Review", description = "Consultation review APIs")
@SecurityRequirement(name = "BearerAuth")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @Operation(summary = "Create a review for a completed appointment")
    public ResponseEntity<ApiResponse<ReviewResponse>> create(
            @Valid @RequestBody ReviewCreateRequest request) {
        ReviewResponse result = reviewService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<ReviewResponse>builder()
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Review created")
                        .data(result)
                        .build()
        );
    }

    @GetMapping("/doctor/{doctorUserId}")
    @Operation(summary = "Get a doctor's reviews and rating summary")
    public ResponseEntity<ApiResponse<DoctorReviewSummary>> doctorReviews(
            @PathVariable Long doctorUserId) {
        DoctorReviewSummary result = reviewService.getDoctorReviews(doctorUserId);
        return ResponseEntity.ok(
                ApiResponse.<DoctorReviewSummary>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Reviews retrieved")
                        .data(result)
                        .build()
        );
    }
}
