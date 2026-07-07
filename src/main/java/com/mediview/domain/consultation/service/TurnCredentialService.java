package com.mediview.domain.consultation.service;

import com.mediview.domain.consultation.dto.IceServersResponse;
import com.mediview.domain.consultation.dto.IceServersResponse.IceServer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * coturn 의 {@code use-auth-secret}(시간제한 자격증명) 방식으로 단기 TURN 자격증명을 발급한다.
 *
 * - username = "{만료 epoch(초)}:{userId}"
 * - credential = Base64( HMAC-SHA1( static-auth-secret, username ) )
 *
 * coturn 의 {@code static-auth-secret} 과 여기 {@code turn.static-auth-secret} 은 동일해야 한다.
 * 자격증명은 짧은 TTL 로 만료되므로 앱/코드에 TURN 비밀번호를 박지 않는다.
 */
@Service
public class TurnCredentialService {

    @Value("${turn.enabled:false}")
    private boolean enabled;

    @Value("${turn.host:}")
    private String turnHost;

    @Value("${turn.static-auth-secret:}")
    private String secret;

    @Value("${turn.ttl-seconds:3600}")
    private long ttlSeconds;

    @Value("${stun.urls:stun:stun.l.google.com:19302}")
    private String[] stunUrls;

    public IceServersResponse issue(Long userId) {
        List<IceServer> servers = new ArrayList<>();

        // STUN 은 자격증명 없이 항상 제공한다.
        servers.add(new IceServer(Arrays.asList(stunUrls), null, null));

        // TURN 은 활성화 + 호스트/시크릿이 주입된 경우에만 단기 자격증명과 함께 제공한다.
        if (enabled && StringUtils.hasText(turnHost) && StringUtils.hasText(secret)) {
            long expiry = System.currentTimeMillis() / 1000L + ttlSeconds;
            String username = expiry + ":" + userId;
            String credential = hmacSha1Base64(secret, username);
            List<String> turnUrls = List.of(
                    "turn:" + turnHost + ":3478?transport=udp",
                    "turn:" + turnHost + ":3478?transport=tcp",
                    "turns:" + turnHost + ":5349?transport=tcp"
            );
            servers.add(new IceServer(turnUrls, username, credential));
        }

        return new IceServersResponse(servers, ttlSeconds);
    }

    private String hmacSha1Base64(String key, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            byte[] sig = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(sig);
        } catch (Exception e) {
            throw new IllegalStateException("TURN 자격증명 생성 실패", e);
        }
    }
}
