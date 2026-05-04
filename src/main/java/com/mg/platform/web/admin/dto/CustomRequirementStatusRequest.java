package com.mg.platform.web.admin.dto;

import lombok.Data;

@Data
public class CustomRequirementStatusRequest {
    private Long reqId;
    private String status;
}
