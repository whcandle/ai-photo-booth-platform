package com.mg.platform.domain.system;

import com.mg.platform.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "sys_roles")
@Getter
@Setter
public class SysRole extends BaseEntity {

    @Column(name = "role_name", nullable = false, length = 64)
    private String roleName;

    @Column(name = "role_key", nullable = false, length = 64, unique = true)
    private String roleKey;

    @Column(name = "role_sort", nullable = false)
    private Integer roleSort;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "remark", length = 255)
    private String remark;
}

