package com.mediview.domain.review.service;

import com.mediview.domain.review.dto.AdminReviewResponse;
import com.mediview.domain.review.dto.DoctorReviewSummary;
import com.mediview.domain.review.dto.ReviewCreateRequest;
import com.mediview.domain.review.dto.ReviewResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ReviewService {

    ReviewResponse create(ReviewCreateRequest request);

    DoctorReviewSummary getDoctorReviews(Long doctorUserId);

    /** 관리자: 최근 리뷰 목록(모더레이션). */
    List<AdminReviewResponse> getRecentReviews();

    /** 관리자: 리뷰 목록(서버 페이지네이션 + 코멘트 검색 + 최대 평점 필터). */
    Page<AdminReviewResponse> getReviews(String q, Integer maxRating, Pageable pageable);

    /** 관리자: 부적절 리뷰 삭제. */
    void deleteReview(Long id);
}
