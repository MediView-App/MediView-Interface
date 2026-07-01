package com.mediview.domain.user.repository;

import com.mediview.domain.user.entity.RbacUserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RbacUserRoleRepository extends JpaRepository<RbacUserRole, Long> {

    List<RbacUserRole> findByUserId(Long userId);

    List<RbacUserRole> findByRoleId(Long roleId);

    boolean existsByUserIdAndRoleId(Long userId, Long roleId);

    /**
     * 사용자가 가진 모든 역할에 매핑된 권한 코드를 중복 없이 조회한다.
     */
    @Query("select distinct p.code from RbacUserRole ur " +
            "join ur.role r join r.permissions p " +
            "where ur.user.id = :userId")
    List<String> findPermissionCodesByUserId(@Param("userId") Long userId);
}
