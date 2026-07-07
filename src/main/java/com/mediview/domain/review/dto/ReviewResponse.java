package com.mediview.domain.review.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ReviewResponse {

    private Long id;
    private Integer rating;
    private String comment;
    private String patientName;
    private LocalDateTime createdAt;
}
