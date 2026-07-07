package com.mediview.domain.consultation.controller;

import com.mediview.domain.consultation.dto.IceServersResponse;
import com.mediview.domain.consultation.service.TurnCredentialService;
import com.mediview.domain.response.ApiResponse;
import com.mediview.global.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 화상 진료 클라이언트가 통화 시작 직전에 호출해 STUN/TURN 서버 목록을 받는다.
 * 인증된 사용자만 접근 가능(/api/** 는 인증 필요). TURN 자격증명은 단기 발급된다.
 */
@RestController
@RequestMapping("/api/webrtc")
@RequiredArgsConstructor
@Tag(name = "WebRTC")
public class WebRtcIceController {

    private final TurnCredentialService turnCredentialService;

    @GetMapping("/ice")
    @Operation(summary = "WebRTC ICE 서버(STUN/TURN) 발급")
    public ResponseEntity<ApiResponse<IceServersResponse>> ice() {
        Long userId = SecurityUtils.getCurrentUserId();
        IceServersResponse data = turnCredentialService.issue(userId);
        return ResponseEntity.ok(
                ApiResponse.<IceServersResponse>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("OK")
                        .data(data)
                        .build()
        );
    }
}
