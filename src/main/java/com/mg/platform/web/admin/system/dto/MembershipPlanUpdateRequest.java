package com.mg.platform.web.admin.system.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class MembershipPlanUpdateRequest {
    private String name;
    private Integer durationDays; // 1/3/6/12
    private BigDecimal priceAmount;
    private String priceCurrency; // USD/CNY
    private Integer includedCredits;
    private String status; // ACTIVE/INACTIVE (optional)
    private String description;
}

