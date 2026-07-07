package com.mediview.domain.review.service;

import com.mediview.domain.review.dto.AdminReviewResponse;
import com.mediview.domain.review.dto.DoctorReviewSummary;
import com.mediview.domain.review.dto.ReviewCreateRequest;
import com.mediview.domain.review.dto.ReviewResponse;

import java.util.List;

public interface ReviewService {

    ReviewResponse create(ReviewCreateRequest request);

    DoctorReviewSummary getDoctorReviews(Long doctorUserId);

    /** 관리자: 최근 리뷰 목록(모더레이션). */
    List<AdminReviewResponse> getRecentReviews();

    /** 관리자: 부적절 리뷰 삭제. */
    void deleteReview(Long id);
}
