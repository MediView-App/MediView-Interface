package com.mediview.domain.user.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptServiceTest {

    @Test
    void locksAfterFiveFailures_andResetClears() {
        LoginAttemptService svc = new LoginAttemptService();
        String email = "user@test.com";

        for (int i = 0; i < 4; i++) {
            svc.recordFailure(email);
            assertThat(svc.isLocked(email)).isFalse();
        }
        svc.recordFailure(email); // 5번째
        assertThat(svc.isLocked(email)).isTrue();

        // 성공 시 초기화되면 잠금 해제
        svc.reset(email);
        assertThat(svc.isLocked(email)).isFalse();
    }

    @Test
    void isCaseInsensitiveOnEmail() {
        LoginAttemptService svc = new LoginAttemptService();
        for (int i = 0; i < 5; i++) {
            svc.recordFailure("User@Test.com");
        }
        assertThat(svc.isLocked("user@test.com")).isTrue();
    }
}
