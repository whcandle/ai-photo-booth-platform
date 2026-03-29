package com.mg.platform.web.admin.system.dto;

import lombok.Data;

@Data
public class RoleCreateRequest {
    private String roleName;
    private String roleKey;
    private Integer roleSort;
    private String status; // ACTIVE / INACTIVE
    private String remark;
}

