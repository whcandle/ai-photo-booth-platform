package com.mg.platform.web.admin.system.dto;

import lombok.Data;

@Data
public class ChangeMembershipPlanStatusRequest {
    private String status; // ACTIVE / INACTIVE
}

