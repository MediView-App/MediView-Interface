package com.mediview.domain.admin.service;

import com.mediview.domain.enums.UserRole;
import com.mediview.domain.enums.UserStatus;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.RefreshTokenRepository;
import com.mediview.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;

    private AdminUserService service;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new AdminUserService(userRepository, refreshTokenRepository);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private User user(Long id) {
        User u = User.builder().email("u@test.com").role(UserRole.PATIENT).status(UserStatus.ACTIVE).build();
        u.setId(id);
        return u;
    }

    @Test
    void suspend_revokesAllRefreshTokens() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));

        var res = service.changeStatus(1L, UserStatus.SUSPENDED);

        assertThat(res.getStatus()).isEqualTo(UserStatus.SUSPENDED);
        verify(refreshTokenRepository, times(1)).revokeAllByUserId(1L);
    }

    @Test
    void activate_doesNotRevokeTokens() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));

        service.changeStatus(1L, UserStatus.ACTIVE);

        verify(refreshTokenRepository, never()).revokeAllByUserId(any());
    }
}
