package com.mediview.domain.document.dto;

import com.mediview.domain.enums.DocumentStatus;
import com.mediview.domain.enums.DocumentType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** 환자 서류함 목록용 응답(담당의/기관명 포함). */
@Data
@Builder
public class MyDocumentResponse {

    private Long id;
    private DocumentType type;
    private DocumentStatus status;
    private String doctorName;
    private String organizationName;
    private LocalDateTime issuedAt;
}
