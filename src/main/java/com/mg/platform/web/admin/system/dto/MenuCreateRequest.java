package com.mg.platform.web.admin.system.dto;

import lombok.Data;

@Data
public class MenuCreateRequest {
    private String menuName;
    private Long parentId;
    private Integer orderNum;
    private String path;
    private String component;
    private String menuType; // M / C / F
    private String visible; // SHOW / HIDE
    private String status; // ACTIVE / INACTIVE
    private String perms;
    private String icon;
    private String remark;
}

