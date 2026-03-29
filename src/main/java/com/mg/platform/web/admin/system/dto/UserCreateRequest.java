package com.mg.platform.web.admin.system.dto;

import lombok.Data;

@Data
public class UserCreateRequest {
    private String email;
    private String password;
    private String displayName;
    private String phone;
    private String role; // ADMIN / MERCHANT_OWNER / MERCHANT_STAFF
    private String status; // ACTIVE / INACTIVE
    private Long merchantId;
}

