package com.mediview.domain.consultation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * WebRTC 클라이언트에 내려줄 ICE 서버 목록.
 * STUN 은 항상 포함, TURN 은 활성화 시 단기 자격증명과 함께 포함된다.
 */
public record IceServersResponse(List<IceServer> iceServers, long ttlSeconds) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record IceServer(List<String> urls, String username, String credential) {
    }
}
