package com.mg.platform.repo.system;

import com.mg.platform.domain.system.SysMenu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SysMenuRepository extends JpaRepository<SysMenu, Long> {

    @Query("select distinct m from SysMenu m where m.status = :status order by m.parentId asc, m.orderNum asc")
    List<SysMenu> findAllByStatusOrderByTree(@Param("status") String status);
}

