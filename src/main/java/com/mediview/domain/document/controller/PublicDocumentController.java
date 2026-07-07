package com.mediview.domain.document.controller;

import com.mediview.domain.document.service.DocumentVerificationService;
import com.mediview.domain.document.service.DocumentVerificationService.VerificationResult;
import com.mediview.domain.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 문서 진위확인 공개 API. 인증 없이 QR/검증코드로 발급 여부를 확인한다.
 * 민감정보는 노출하지 않는다(환자명 마스킹).
 */
@RestController
@RequestMapping("/api/public/documents")
@RequiredArgsConstructor
@Tag(name = "Document Verification", description = "Public document verification API")
public class PublicDocumentController {

    private final DocumentVerificationService verificationService;

    @GetMapping("/verify")
    @Operation(summary = "Verify an issued document by id + code")
    public ResponseEntity<ApiResponse<VerificationResult>> verify(
            @RequestParam("doc") Long documentId,
            @RequestParam("code") String code) {
        VerificationResult result = verificationService.verify(documentId, code);
        return ResponseEntity.ok(
                ApiResponse.<VerificationResult>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message(result.isValid() ? "Valid document" : "Invalid or not found")
                        .data(result)
                        .build()
        );
    }
}
