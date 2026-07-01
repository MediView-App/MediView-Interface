package com.mediview.domain.consultation.websocket;

import com.mediview.domain.response.ApiResponse;
import com.mediview.global.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * WebSocket 접속용 단명 티켓 발급 API. access 토큰으로 인증된 사용자만 발급받을 수 있다.
 * 발급받은 티켓은 {@code /ws/chat/{id}?ticket=...} 핸드셰이크에 사용한다.
 */
@RestController
@RequestMapping("/api/ws")
@RequiredArgsConstructor
@Tag(name = "WebSocket Ticket", description = "WebSocket handshake ticket APIs")
@SecurityRequirement(name = "BearerAuth")
public class WsTicketController {

    private final WsTicketService wsTicketService;

    @PostMapping("/ticket")
    @Operation(summary = "Issue a short-lived WebSocket ticket")
    public ResponseEntity<ApiResponse<Map<String, String>>> issue(
            @AuthenticationPrincipal UserPrincipal principal) {
        String ticket = wsTicketService.issue(principal.getId());
        return ResponseEntity.ok(
                ApiResponse.<Map<String, String>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Ticket issued")
                        .data(Map.of("ticket", ticket))
                        .build()
        );
    }
}
