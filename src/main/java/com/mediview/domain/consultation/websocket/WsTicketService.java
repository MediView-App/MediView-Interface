package com.mediview.domain.consultation.websocket;

import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 접속용 단명(短命) 1회성 티켓 발급/검증.
 *
 * 브라우저 WebSocket 은 커스텀 헤더를 못 실어 access 토큰을 쿼리스트링으로 넘기게 되는데,
 * 그러면 프록시/서버 액세스 로그에 JWT 가 평문으로 남는다. 이를 피하기 위해
 * 인증된 사용자가 60초 유효·1회용 티켓을 발급받아 핸드셰이크에 사용한다.
 *
 * 인스턴스 로컬(메모리) 구현이므로 다중 인스턴스에서는 공유 저장소(Redis)로 대체해야 한다.
 */
@Service
public class WsTicketService {

    private static final long TTL_MILLIS = 60_000L;

    private record Entry(Long userId, long expiresAt) {
    }

    private final ConcurrentHashMap<String, Entry> tickets = new ConcurrentHashMap<>();

    public String issue(Long userId) {
        String ticket = UUID.randomUUID().toString().replace("-", "");
        tickets.put(ticket, new Entry(userId, System.currentTimeMillis() + TTL_MILLIS));
        return ticket;
    }

    /** 티켓을 검증하고 즉시 소비한다(1회성). 유효하지 않으면 null 을 반환한다. */
    public Long consume(String ticket) {
        if (ticket == null) {
            return null;
        }
        Entry e = tickets.remove(ticket);
        if (e == null || e.expiresAt() < System.currentTimeMillis()) {
            return null;
        }
        return e.userId();
    }
}
