package com.mg.platform.web.admin.dto;

import lombok.Data;

@Data
public class CustomRequirementRequest {
    private Long reqId;
    private Long merchantId;
    private String reqType;
    private String reqDesc;
    private String status;
}
