package com.mediview.domain.review.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class DoctorReviewSummary {

    private double average;
    private long count;
    private List<ReviewResponse> reviews;
}
