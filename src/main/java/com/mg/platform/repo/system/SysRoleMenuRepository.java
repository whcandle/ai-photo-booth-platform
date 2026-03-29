package com.mg.platform.repo.system;

import com.mg.platform.domain.system.SysRoleMenu;
import com.mg.platform.domain.system.SysRoleMenuId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SysRoleMenuRepository extends JpaRepository<SysRoleMenu, SysRoleMenuId> {

    @Query("select rm from SysRoleMenu rm where rm.id.roleId = :roleId")
    List<SysRoleMenu> findByRoleId(@Param("roleId") Long roleId);

    @Query("select distinct m.perms from SysRoleMenu rm join SysMenu m on m.id = rm.id.menuId " +
            "where rm.id.roleId = :roleId and m.status = :status and m.menuType = 'F' and m.perms is not null")
    List<String> findPermissionPermsByRoleId(@Param("roleId") Long roleId, @Param("status") String status);
}

