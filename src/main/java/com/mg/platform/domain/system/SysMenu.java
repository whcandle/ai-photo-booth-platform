package com.mg.platform.domain.system;

import com.mg.platform.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "sys_menus")
@Getter
@Setter
public class SysMenu extends BaseEntity {

    @Column(name = "menu_name", nullable = false, length = 64)
    private String menuName;

    @Column(name = "parent_id", nullable = false)
    private Long parentId;

    @Column(name = "order_num", nullable = false)
    private Integer orderNum;

    @Column(name = "path", length = 128)
    private String path;

    @Column(name = "component", length = 255)
    private String component;

    @Column(name = "menu_type", nullable = false, length = 8)
    private String menuType;

    @Column(name = "visible", nullable = false, length = 16)
    private String visible;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "perms", length = 128)
    private String perms;

    @Column(name = "icon", length = 64)
    private String icon;

    @Column(name = "remark", length = 255)
    private String remark;
}

