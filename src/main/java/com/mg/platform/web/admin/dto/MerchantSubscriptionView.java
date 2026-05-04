package com.mg.platform.web.admin.dto;

import com.mg.platform.domain.MembershipPlan;
import com.mg.platform.domain.MerchantSubscription;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MerchantSubscriptionView {
    private Long id;
    private Long merchantId;
    private PlanSummary plan;
    private String statusCode;
    private String status;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Boolean autoRenew;
    private LocalDateTime trialEndAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    public static class PlanSummary {
        private Long id;
        private String name;
        private Integer durationMonths;
        private Integer includedCredits;
        private String description;
    }

    public static MerchantSubscriptionView fromEntity(MerchantSubscription entity) {
        MerchantSubscriptionView view = new MerchantSubscriptionView();
        view.setId(entity.getId());
        view.setMerchantId(entity.getMerchant() != null ? entity.getMerchant().getId() : null);
        view.setStatusCode(entity.getStatus() != null ? entity.getStatus().getCode() : null);
        view.setStatus(entity.getStatus() != null ? entity.getStatus().name() : null);
        view.setStartAt(entity.getStartAt());
        view.setEndAt(entity.getEndAt());
        view.setAutoRenew(entity.getAutoRenew());
        view.setTrialEndAt(entity.getTrialEndAt());
        view.setCreatedAt(entity.getCreatedAt());
        view.setUpdatedAt(entity.getUpdatedAt());

        MembershipPlan plan = entity.getPlan();
        if (plan != null) {
            PlanSummary summary = new PlanSummary();
            summary.setId(plan.getId());
            summary.setName(plan.getName());
            summary.setDurationMonths(plan.getDurationMonths());
            summary.setIncludedCredits(plan.getIncludedCredits());
            summary.setDescription(plan.getDescription());
            view.setPlan(summary);
        }
        return view;
    }
}

