package com.mediview.domain.user.rbac;

import com.mediview.domain.enums.UserRole;
import com.mediview.domain.user.entity.RbacPermission;
import com.mediview.domain.user.entity.RbacRole;
import com.mediview.domain.user.repository.RbacPermissionRepository;
import com.mediview.domain.user.repository.RbacRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Map;

/**
 * 애플리케이션 기동 시 기본 RBAC 권한/역할/매핑을 멱등하게 시드한다.
 * 이미 존재하면 건너뛰므로 매 기동마다 안전하게 실행된다.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class RbacSeeder implements ApplicationRunner {

    private final RbacPermissionRepository permissionRepository;
    private final RbacRoleRepository roleRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // 1) 권한 시드
        Map<String, RbacPermission> permByCode = new java.util.HashMap<>();
        for (String code : Permissions.ALL) {
            RbacPermission perm = permissionRepository.findByCode(code)
                    .orElseGet(() -> permissionRepository.save(
                            RbacPermission.builder().code(code).description(code).build()));
            permByCode.put(code, perm);
        }

        // 2) 역할 + 역할-권한 매핑 시드
        for (Map.Entry<UserRole, java.util.List<String>> entry : Permissions.ROLE_DEFAULTS.entrySet()) {
            String roleName = entry.getKey().name();
            RbacRole role = roleRepository.findByName(roleName)
                    .orElseGet(() -> RbacRole.builder()
                            .name(roleName)
                            .description(roleName + " 기본 역할")
                            .permissions(new HashSet<>())
                            .build());

            // 누락된 권한만 채워 넣는다(멱등).
            boolean changed = false;
            for (String code : entry.getValue()) {
                RbacPermission perm = permByCode.get(code);
                if (perm != null && role.getPermissions().stream().noneMatch(p -> p.getCode().equals(code))) {
                    role.getPermissions().add(perm);
                    changed = true;
                }
            }
            if (role.getId() == null || changed) {
                roleRepository.save(role);
            }
        }
        log.info("RBAC seed completed: {} permissions, {} roles", Permissions.ALL.size(),
                Permissions.ROLE_DEFAULTS.size());
    }
}
