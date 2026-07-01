package com.mediview.domain.user.rbac;

import com.mediview.domain.enums.UserRole;
import com.mediview.domain.user.entity.RbacRole;
import com.mediview.domain.user.entity.RbacUserRole;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.repository.RbacRoleRepository;
import com.mediview.domain.user.repository.RbacUserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * RBAC 역할/권한 조회 및 사용자-역할 매핑 서비스.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RbacService {

    private final RbacRoleRepository roleRepository;
    private final RbacUserRoleRepository userRoleRepository;

    /**
     * 사용자의 (역할 기반) 유효 권한 코드를 반환한다. JWT 발급 시 perms 클레임에 담는다.
     */
    public List<String> getPermissionCodes(Long userId) {
        return userRoleRepository.findPermissionCodesByUserId(userId);
    }

    /**
     * 가입 시 사용자에게 UserRole 과 같은 이름의 RBAC 역할을 부여한다(중복 방지).
     * RBAC 역할이 아직 시드되지 않았다면 조용히 건너뛴다(권한은 없는 상태).
     */
    @Transactional
    public void assignDefaultRole(User user, UserRole role) {
        RbacRole rbacRole = roleRepository.findByName(role.name()).orElse(null);
        if (rbacRole == null) {
            log.warn("RBAC role not seeded yet: {}", role);
            return;
        }
        if (userRoleRepository.existsByUserIdAndRoleId(user.getId(), rbacRole.getId())) {
            return;
        }
        userRoleRepository.save(RbacUserRole.builder().user(user).role(rbacRole).build());
    }
}
