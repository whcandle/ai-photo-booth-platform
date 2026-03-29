package com.mg.platform.web.admin.system.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PricingRuleUpdateRequest {
    private String itemType; // IMAGE/VIDEO
    private Integer creditsPerItem;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo; // null means permanent
}

