package com.mediview.domain.review.controller;

import com.mediview.domain.auditlog.Audited;
import com.mediview.domain.response.ApiResponse;
import com.mediview.domain.review.dto.AdminReviewResponse;
import com.mediview.domain.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 관리자 리뷰 모더레이션. /api/admin/** 는 SecurityConfig 에서 ADMIN 권한으로 제한된다.
 */
@RestController
@RequestMapping("/api/admin/reviews")
@RequiredArgsConstructor
@Tag(name = "Admin Review", description = "Admin review moderation APIs")
@SecurityRequirement(name = "BearerAuth")
public class AdminReviewController {

    private final ReviewService reviewService;

    @GetMapping
    @Operation(summary = "List recent reviews for moderation")
    public ResponseEntity<ApiResponse<List<AdminReviewResponse>>> recent() {
        List<AdminReviewResponse> result = reviewService.getRecentReviews();
        return ResponseEntity.ok(
                ApiResponse.<List<AdminReviewResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Reviews retrieved")
                        .data(result)
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an inappropriate review")
    @Audited(action = "DELETE_REVIEW", targetType = "Review")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        reviewService.deleteReview(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Review deleted")
                        .build()
        );
    }
}
