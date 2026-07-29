package com.mediview.domain.user.repository;

import com.mediview.domain.enums.UserRole;
import com.mediview.domain.enums.UserStatus;
import com.mediview.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByRole(UserRole role);

    List<User> findByStatus(com.mediview.domain.enums.UserStatus status);

    List<User> findByEmailContainingIgnoreCase(String email);

    /** 관리자 사용자 검색 — 역할·상태·이메일(부분일치) 선택 필터 + 서버 페이지네이션. */
    @Query("""
            select u from User u
            where (:role is null or u.role = :role)
              and (:status is null or u.status = :status)
              and (:email is null or lower(u.email) like lower(concat('%', :email, '%')))
            """)
    Page<User> searchForAdmin(@Param("role") UserRole role,
                              @Param("status") UserStatus status,
                              @Param("email") String email,
                              Pageable pageable);

    long countByRole(UserRole role);

    long countByStatus(com.mediview.domain.enums.UserStatus status);

    long countByCreatedAtBetween(java.time.LocalDateTime from, java.time.LocalDateTime to);

    /**
     * 대기열 순번 채번 등 의사 단위의 동시성 제어를 위해 행 잠금(SELECT ... FOR UPDATE)으로 조회한다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);
}
