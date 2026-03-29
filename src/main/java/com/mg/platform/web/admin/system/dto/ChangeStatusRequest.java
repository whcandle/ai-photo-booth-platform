package com.mg.platform.web.admin.system.dto;

import lombok.Data;

@Data
public class ChangeStatusRequest {
    private Long userId;
    private String status; // ACTIVE / INACTIVE
}

