package com.mg.platform.web.admin.system.dto;

import lombok.Data;

import java.util.List;

@Data
public class RoleMenuIdsRequest {
    private List<Long> menuIds;
}

