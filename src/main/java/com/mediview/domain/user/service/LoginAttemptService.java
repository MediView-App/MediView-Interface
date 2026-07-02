package com.mediview.domain.user.service;

import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 로그인 브루트포스 방어. 계정(이메일) 단위로 연속 실패를 세고 일정 횟수 초과 시 잠근다.
 *
 * 인스턴스 로컬(메모리) 구현이라 다중 인스턴스 환경에서는 Redis 등 공유 저장소로 대체해야 한다.
 * (분산 환경 전까지의 최소 방어선.)
 */
@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCK_MILLIS = 15 * 60 * 1000L; // 15분

    private record Attempt(int count, long lockedUntil) {
    }

    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public boolean isLocked(String email) {
        Attempt a = attempts.get(key(email));
        return a != null && a.lockedUntil() > System.currentTimeMillis();
    }

    public void recordFailure(String email) {
        String k = key(email);
        attempts.compute(k, (unused, prev) -> {
            int count = (prev == null ? 0 : prev.count()) + 1;
            long lockedUntil = count >= MAX_ATTEMPTS ? System.currentTimeMillis() + LOCK_MILLIS : 0L;
            return new Attempt(count, lockedUntil);
        });
    }

    public void reset(String email) {
        attempts.remove(key(email));
    }

    private String key(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
