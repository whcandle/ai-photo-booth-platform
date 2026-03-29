package com.mg.platform.domain.system;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "sys_role_menu")
@Getter
@Setter
public class SysRoleMenu {

    @EmbeddedId
    private SysRoleMenuId id = new SysRoleMenuId();
}

