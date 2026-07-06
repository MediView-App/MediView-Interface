package com.mediview.integration;

import com.mediview.domain.user.repository.RbacRoleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 MariaDB 컨테이너로 부팅해 Flyway 마이그레이션(V1~V4) 적용 + Hibernate ddl-auto=validate 가
 * 스키마와 일치하는지 검증한다. RBAC 시드까지 정상 동작하는지 확인한다.
 *
 * Docker 가 없는 환경에서는 자동으로 스킵된다(disabledWithoutDocker).
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.baseline-on-migrate=false",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
})
class MariaDbFlywayIntegrationTest {

    @Container
    static final MariaDBContainer<?> MARIA = new MariaDBContainer<>("mariadb:11.4");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MARIA::getJdbcUrl);
        registry.add("spring.datasource.username", MARIA::getUsername);
        registry.add("spring.datasource.password", MARIA::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.mariadb.jdbc.Driver");
    }

    @Autowired
    private RbacRoleRepository rbacRoleRepository;

    @Test
    void appBootsWithFlywayAndSeedsRbac() {
        // 컨텍스트가 떴다는 것은 Flyway 적용 + validate 통과를 의미한다.
        // 추가로 RbacSeeder 가 기본 역할을 시드했는지 확인한다.
        assertThat(rbacRoleRepository.findByName("ADMIN")).isPresent();
        assertThat(rbacRoleRepository.findByName("PATIENT")).isPresent();
        assertThat(rbacRoleRepository.findByName("DOCTOR")).isPresent();
    }
}
