package com.mg.platform.web.admin.system.dto;

import lombok.Data;

@Data
public class RoleUpdateRequest {
    private Long roleId;
    private String roleName;
    private String roleKey;
    private Integer roleSort;
    private String status;
    private String remark;
}

