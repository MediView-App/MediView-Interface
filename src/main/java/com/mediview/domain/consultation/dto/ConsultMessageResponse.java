package com.mediview.domain.consultation.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ConsultMessageResponse {

    private Long id;
    private Long senderId;
    private String senderName;
    private String msgType;
    private String content;
    private LocalDateTime createdAt;
}
