package com.mediview.domain.review.service;

import com.mediview.domain.review.dto.DoctorReviewSummary;
import com.mediview.domain.review.dto.ReviewCreateRequest;
import com.mediview.domain.review.dto.ReviewResponse;

public interface ReviewService {

    ReviewResponse create(ReviewCreateRequest request);

    DoctorReviewSummary getDoctorReviews(Long doctorUserId);
}
