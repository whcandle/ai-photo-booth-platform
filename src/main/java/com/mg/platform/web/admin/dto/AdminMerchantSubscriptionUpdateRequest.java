package com.mg.platform.web.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AdminMerchantSubscriptionUpdateRequest {
    private Long planId;
    private String status;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Boolean autoRenew;
    private LocalDateTime trialEndAt;
}

