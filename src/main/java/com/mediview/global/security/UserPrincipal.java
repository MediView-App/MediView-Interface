package com.mediview.global.security;

import com.mediview.domain.enums.UserRole;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * JWT 클레임으로부터 구성되는 인증 주체.
 * userId/role/permissions 를 담아 소유권 검증과 RBAC 권한 검사를 DB 조회 없이 수행할 수 있게 한다.
 */
@Getter
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final UserRole role;
    private final List<String> permissions;

    public UserPrincipal(Long id, String email, UserRole role) {
        this(id, email, role, List.of());
    }

    public UserPrincipal(Long id, String email, UserRole role, List<String> permissions) {
        this.id = id;
        this.email = email;
        this.role = role;
        this.permissions = permissions == null ? List.of() : permissions;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // 역할(role.name())과 RBAC 권한 코드를 모두 authority 로 노출한다.
        // → SecurityConfig 의 hasAuthority("ADMIN") 및 @PreAuthorize("hasAuthority('PERM_CODE')") 모두 동작.
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(role.name()));
        for (String perm : permissions) {
            authorities.add(new SimpleGrantedAuthority(perm));
        }
        return authorities;
    }

    @Override
    public String getPassword() {
        return null; // 인증은 JWT 로 끝났으므로 비밀번호는 보관하지 않는다.
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
