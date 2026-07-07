package com.mediview.domain.review.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AdminReviewResponse {

    private Long id;
    private Integer rating;
    private String comment;
    private String doctorName;
    private String patientName;
    private LocalDateTime createdAt;
}
