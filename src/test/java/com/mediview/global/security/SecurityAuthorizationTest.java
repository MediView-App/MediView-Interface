package com.mediview.global.security;

import com.mediview.domain.user.rbac.Permissions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * URL 규칙 + @PreAuthorize(RBAC 권한 코드) 인가가 실제로 401/403 을 강제하는지 통합 검증한다.
 */
@SpringBootTest
class SecurityAuthorizationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void unauthenticated_isRejectedWith401() throws Exception {
        mvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdmin_isForbiddenByUrlRule() throws Exception {
        mvc.perform(get("/api/admin/audit-logs").with(user("p").authorities(authority("PATIENT"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_withoutAuditPermission_isForbiddenByPreAuthorize() throws Exception {
        // URL 규칙(hasAuthority ADMIN)은 통과하지만 @PreAuthorize(AUDIT_READ)에서 막혀야 한다.
        mvc.perform(get("/api/admin/audit-logs").with(user("a").authorities(authority("ADMIN"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_withAuditPermission_isAllowed() throws Exception {
        mvc.perform(get("/api/admin/audit-logs")
                        .with(user("a").authorities(authority("ADMIN"), authority(Permissions.AUDIT_READ))))
                .andExpect(status().isOk());
    }

    private static org.springframework.security.core.authority.SimpleGrantedAuthority authority(String a) {
        return new org.springframework.security.core.authority.SimpleGrantedAuthority(a);
    }
}
