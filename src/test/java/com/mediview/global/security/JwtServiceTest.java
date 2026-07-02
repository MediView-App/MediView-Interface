package com.mediview.global.security;

import com.mediview.domain.enums.UserRole;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    // Base64( 32 bytes ) - 테스트 전용 키
    private static final String SECRET = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecretBase64", SECRET);
        ReflectionTestUtils.setField(jwtService, "accessExpirationMs", 1_800_000L);
        ReflectionTestUtils.setField(jwtService, "refreshExpirationMs", 1_209_600_000L);
        jwtService.init();
    }

    @Test
    void init_throws_whenSecretMissing() {
        JwtService bare = new JwtService();
        ReflectionTestUtils.setField(bare, "jwtSecretBase64", "");
        assertThatThrownBy(bare::init).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void init_throws_whenSecretTooShort() {
        JwtService bare = new JwtService();
        // Base64( 4 bytes ) -> 32바이트 미만
        ReflectionTestUtils.setField(bare, "jwtSecretBase64", "AQEBAQ==");
        assertThatThrownBy(bare::init).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void accessToken_carriesUserIdRolePermsAndType() {
        String token = jwtService.generateAccessToken(
                42L, "doc@test.com", UserRole.DOCTOR, List.of("CONSULT_READ", "CONSULT_WRITE"));

        Claims claims = jwtService.parseClaims(token);
        assertThat(jwtService.isAccessToken(claims)).isTrue();
        assertThat(jwtService.isRefreshToken(claims)).isFalse();
        assertThat(jwtService.getUserId(claims)).isEqualTo(42L);
        assertThat(jwtService.getEmail(claims)).isEqualTo("doc@test.com");
        assertThat(jwtService.getRole(claims)).isEqualTo(UserRole.DOCTOR);
        assertThat(jwtService.getPermissions(claims)).containsExactlyInAnyOrder("CONSULT_READ", "CONSULT_WRITE");
    }

    @Test
    void refreshToken_isTypedRefresh_carriesJti_andHasNoRole() {
        String token = jwtService.generateRefreshToken(42L, "doc@test.com", "jti-123");

        Claims claims = jwtService.parseClaims(token);
        assertThat(jwtService.isRefreshToken(claims)).isTrue();
        assertThat(jwtService.isAccessToken(claims)).isFalse();
        assertThat(jwtService.getRole(claims)).isNull();
        assertThat(jwtService.getJti(claims)).isEqualTo("jti-123");
    }

    @Test
    void parseClaims_rejects_tokenSignedWithDifferentKey() {
        JwtService other = new JwtService();
        // 다른 키(Base64 32바이트 of 0x02)
        ReflectionTestUtils.setField(other, "jwtSecretBase64", "AgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgI=");
        ReflectionTestUtils.setField(other, "accessExpirationMs", 1_800_000L);
        ReflectionTestUtils.setField(other, "refreshExpirationMs", 1_209_600_000L);
        other.init();

        String foreignToken = other.generateAccessToken(1L, "x@test.com", UserRole.PATIENT, List.of());

        assertThatThrownBy(() -> jwtService.parseClaims(foreignToken))
                .isInstanceOf(io.jsonwebtoken.JwtException.class);
    }
}
