package com.mg.platform.web.admin.dto;

import lombok.Data;

@Data
public class AdminPointsAdjustRequest {
    private Integer delta;
    private String note;
}

