package com.mediview.domain.notification.service;

import com.mediview.domain.enums.NotificationType;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.notification.entity.Notification;
import com.mediview.domain.notification.entity.PushToken;
import com.mediview.domain.notification.repository.NotificationRepository;
import com.mediview.domain.notification.repository.PushTokenRepository;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * 알림 발송의 단일 진입점. 인앱 알림(Notification)을 저장하고, 등록된 기기로 푸시를 전송한다.
 */
@Service
@RequiredArgsConstructor
public class PushDispatchService {

    private final PushTokenRepository pushTokenRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final ExpoPushSender expoPushSender;

    /** 디바이스 푸시 토큰 등록/갱신(기기가 계정을 바꾸면 소유자만 갱신). */
    @Transactional
    public void register(Long userId, String token, String platform) {
        if (!StringUtils.hasText(token)) {
            return;
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        PushToken pushToken = pushTokenRepository.findByToken(token)
                .orElseGet(PushToken::new);
        pushToken.setUser(user);
        pushToken.setToken(token);
        pushToken.setPlatform(platform);
        pushTokenRepository.save(pushToken);
    }

    /** 인앱 알림 저장 + 푸시 전송. 알림 실패는 호출 트랜잭션을 막지 않는다. */
    @Transactional
    public void notify(Long userId, String title, String content, Map<String, Object> data) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return;
        }

        notificationRepository.save(Notification.builder()
                .user(user)
                .type(NotificationType.IN_APP)
                .title(title)
                .content(content)
                .isRead(false)
                .build());

        List<String> tokens = pushTokenRepository.findByUserId(userId).stream()
                .map(PushToken::getToken)
                .toList();
        expoPushSender.send(tokens, title, content, data);
    }
}
