package com.mg.platform.web.admin.system.dto;

import lombok.Data;

@Data
public class ResetPasswordRequest {
    private Long userId;
    private String password;
}

