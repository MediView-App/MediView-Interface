package com.mediview.domain.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Expo Push 서비스로 알림을 전송한다(https://exp.host).
 * 별도 자격증명이 필요 없으며, 토큰이 없으면 아무 것도 하지 않는다.
 */
@Slf4j
@Component
public class ExpoPushSender {

    private final RestClient client = RestClient.create("https://exp.host");

    public void send(List<String> tokens, String title, String body, Map<String, Object> data) {
        if (tokens == null || tokens.isEmpty()) {
            return;
        }
        List<Map<String, Object>> messages = tokens.stream()
                .filter(t -> t != null && t.startsWith("ExponentPushToken"))
                .map(t -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("to", t);
                    m.put("title", title);
                    m.put("body", body);
                    m.put("sound", "default");
                    if (data != null) {
                        m.put("data", data);
                    }
                    return m;
                })
                .toList();
        if (messages.isEmpty()) {
            return;
        }
        try {
            client.post()
                    .uri("/--/api/v2/push/send")
                    .header("Content-Type", "application/json")
                    .body(messages)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            // 알림 실패가 핵심 트랜잭션을 막지 않도록 조용히 로깅만 한다.
            log.warn("Expo push send failed: {}", e.getMessage());
        }
    }
}
