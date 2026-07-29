package com.mediview.domain.review.controller;

import com.mediview.domain.auditlog.Audited;
import com.mediview.domain.response.ApiResponse;
import com.mediview.domain.response.PageResponse;
import com.mediview.domain.review.dto.AdminReviewResponse;
import com.mediview.domain.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    @Operation(summary = "List reviews for moderation (paged, newest first)")
    public ResponseEntity<ApiResponse<PageResponse<AdminReviewResponse>>> recent(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer maxRating,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int capped = Math.min(Math.max(size, 1), 100);
        Page<AdminReviewResponse> result = reviewService.getReviews(
                q, maxRating,
                PageRequest.of(Math.max(page, 0), capped, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(
                ApiResponse.<PageResponse<AdminReviewResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Reviews retrieved")
                        .data(PageResponse.of(result))
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an inappropriate review", description = "reason(사유)은 감사 로그에 기록된다")
    @Audited(action = "DELETE_REVIEW", targetType = "Review")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id,
                                                    @RequestParam(required = false) String reason) {
        reviewService.deleteReview(id);
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Review deleted")
                        .build()
        );
    }
}
