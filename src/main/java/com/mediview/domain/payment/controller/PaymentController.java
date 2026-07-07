package com.mediview.domain.payment.controller;

import com.mediview.domain.auditlog.Audited;
import com.mediview.domain.payment.dto.*;
import com.mediview.domain.payment.service.PaymentReceiptService;
import com.mediview.domain.payment.service.PaymentService;
import com.mediview.domain.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Payment", description = "Payment APIs")
@SecurityRequirement(name = "BearerAuth")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentReceiptService paymentReceiptService;

    @PostMapping("/payments/prepare")
    @Operation(summary = "Prepare payment")
    public ResponseEntity<ApiResponse<PaymentResponse>> prepare(
            @Valid @RequestBody PaymentPrepareRequest request) {
        PaymentResponse result = paymentService.preparePayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<PaymentResponse>builder()
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Payment prepared")
                        .data(result)
                        .build()
        );
    }

    @PostMapping("/payments/confirm")
    @Operation(summary = "Confirm payment")
    @Audited(action = "CONFIRM_PAYMENT", targetType = "Payment")
    public ResponseEntity<ApiResponse<PaymentResponse>> confirm(
            @Valid @RequestBody PaymentConfirmRequest request) {
        PaymentResponse result = paymentService.confirmPayment(request);
        return ResponseEntity.ok(
                ApiResponse.<PaymentResponse>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Payment confirmed")
                        .data(result)
                        .build()
        );
    }

    @PostMapping("/refunds")
    @Operation(summary = "Create refund")
    @Audited(action = "CREATE_REFUND", targetType = "Payment")
    public ResponseEntity<ApiResponse<RefundResponse>> refund(
            @Valid @RequestBody RefundRequest request) {
        RefundResponse result = paymentService.createRefund(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<RefundResponse>builder()
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Refund created")
                        .data(result)
                        .build()
        );
    }

    @GetMapping("/payments/{id}/receipt")
    @Operation(summary = "Download payment receipt PDF")
    public ResponseEntity<Resource> receipt(@PathVariable Long id) {
        PaymentReceiptService.RenderedReceipt receipt = paymentReceiptService.render(id);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(receipt.fileName(), StandardCharsets.UTF_8)
                .build());

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(receipt.bytes().length)
                .body(new ByteArrayResource(receipt.bytes()));
    }
}
