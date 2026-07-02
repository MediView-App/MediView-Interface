package com.mediview.global.security;

import com.mediview.domain.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.List;

/**
 * JWT 발급/검증 서비스.
 *
 * 보안 원칙
 * - 시크릿은 소스코드에 두지 않는다. {@code jwt.secret} (환경변수/Vault) 로만 주입한다.
 *   값이 없거나 32바이트 미만이면 애플리케이션을 기동하지 않는다(fail-fast).
 * - Access 토큰은 짧게(기본 30분), Refresh 토큰은 별도로 발급한다.
 * - 토큰에 userId/role/type 클레임을 담아 매 요청마다 DB를 조회하지 않는다.
 */
@Service
@Slf4j
public class JwtService {

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_PERMS = "perms";
    private static final String CLAIM_TYPE = "typ";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    // 기본 30분
    @Value("${jwt.access.expiration:1800000}")
    private long accessExpirationMs;

    // 기본 14일
    @Value("${jwt.refresh.expiration:1209600000}")
    private long refreshExpirationMs;

    // 기본값 없음: 반드시 외부에서 주입되어야 한다.
    @Value("${jwt.secret:}")
    private String jwtSecretBase64;

    private SecretKey secretKey;

    @PostConstruct
    public void init() {
        if (!StringUtils.hasText(jwtSecretBase64)) {
            throw new IllegalStateException(
                    "jwt.secret 이(가) 설정되지 않았습니다. 환경변수 JWT_SECRET 또는 secret.properties 로 256bit 이상의 Base64 키를 주입하세요.");
        }
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecretBase64);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT secret too short: HS256 에는 32바이트(256bit) 이상이 필요합니다.");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(Long userId, String email, UserRole role, List<String> permissions) {
        long now = System.currentTimeMillis();
        var builder = Jwts.builder()
                .subject(email)
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .issuedAt(new Date(now))
                .expiration(new Date(now + accessExpirationMs));
        if (role != null) {
            builder.claim(CLAIM_ROLE, role.name());
        }
        if (permissions != null && !permissions.isEmpty()) {
            builder.claim(CLAIM_PERMS, permissions);
        }
        return builder.signWith(secretKey, Jwts.SIG.HS256).compact();
    }

    /** refresh 토큰은 서버측 회수/회전을 위해 식별자(jti)를 담는다. */
    public String generateRefreshToken(Long userId, String email, String jti) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .id(jti)
                .subject(email)
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_TYPE, TYPE_REFRESH)
                .issuedAt(new Date(now))
                .expiration(new Date(now + refreshExpirationMs))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    public String getJti(Claims claims) {
        return claims.getId();
    }

    /**
     * 서명/만료를 검증하고 Claims 를 반환한다. 유효하지 않으면 {@link JwtException} 을 던진다.
     */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isAccessToken(Claims claims) {
        return TYPE_ACCESS.equals(claims.get(CLAIM_TYPE, String.class));
    }

    public boolean isRefreshToken(Claims claims) {
        return TYPE_REFRESH.equals(claims.get(CLAIM_TYPE, String.class));
    }

    public String getEmail(Claims claims) {
        return claims.getSubject();
    }

    public Long getUserId(Claims claims) {
        Object uid = claims.get(CLAIM_USER_ID);
        return uid == null ? null : Long.valueOf(uid.toString());
    }

    public UserRole getRole(Claims claims) {
        String role = claims.get(CLAIM_ROLE, String.class);
        return role == null ? null : UserRole.valueOf(role);
    }

    public List<String> getPermissions(Claims claims) {
        Object perms = claims.get(CLAIM_PERMS);
        if (perms instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
