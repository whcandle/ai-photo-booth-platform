package com.mg.platform.service;

import com.mg.platform.common.enums.LegacyEnumMapper;
import com.mg.platform.domain.MembershipPlan;
import com.mg.platform.domain.Merchant;
import com.mg.platform.domain.MerchantSubscription;
import com.mg.platform.domain.enums.MerchantSubscriptionStatus;
import com.mg.platform.repo.MembershipPlanRepository;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.repo.MerchantSubscriptionRepository;
import com.mg.platform.web.admin.dto.MerchantSubscriptionView;
import com.mg.platform.web.admin.dto.AdminMerchantSubscriptionCreateRequest;
import com.mg.platform.web.admin.dto.AdminMerchantSubscriptionUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AdminMerchantSubscriptionService {
    private final MerchantSubscriptionRepository merchantSubscriptionRepository;
    private final MerchantRepository merchantRepository;
    private final MembershipPlanRepository membershipPlanRepository;

    public record PagedSubscriptions(List<MerchantSubscription> records, long total) {}
    public record PagedSubscriptionsView(List<MerchantSubscriptionView> records, long total) {}

    @Transactional(readOnly = true)
    public PagedSubscriptions listByMerchantId(Long merchantId, Integer pageNum, Integer pageSize) {
        if (merchantId == null) {
            throw new RuntimeException("merchantId is required");
        }
        merchantRepository.findById(merchantId).orElseThrow(() -> new RuntimeException("Merchant not found"));

        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        List<MerchantSubscription> all = merchantSubscriptionRepository.findByMerchantIdWithDetails(merchantId);
        long total = all.size();
        int from = Math.min((pn - 1) * ps, all.size());
        int to = Math.min(from + ps, all.size());
        return new PagedSubscriptions(all.subList(from, to), total);
    }

    @Transactional(readOnly = true)
    public Optional<MerchantSubscription> getById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return merchantSubscriptionRepository.findByIdWithDetails(id);
    }

    @Transactional
    public MerchantSubscription createForMerchant(Long merchantId, AdminMerchantSubscriptionCreateRequest request) {
        if (merchantId == null) {
            throw new RuntimeException("merchantId is required");
        }
        if (request == null) {
            throw new RuntimeException("request body is required");
        }
        Merchant merchant = merchantRepository.findById(merchantId)
                .orElseThrow(() -> new RuntimeException("Merchant not found"));
        MembershipPlan plan = resolvePlan(request.getPlanId());

        MerchantSubscription subscription = new MerchantSubscription();
        subscription.setMerchant(merchant);
        subscription.setPlan(plan);
        applyCreateFields(subscription, request);
        return merchantSubscriptionRepository.save(subscription);
    }

    @Transactional
    public MerchantSubscription updateById(Long id, AdminMerchantSubscriptionUpdateRequest request) {
        if (id == null) {
            throw new RuntimeException("id is required");
        }
        if (request == null) {
            throw new RuntimeException("request body is required");
        }
        MerchantSubscription existing = merchantSubscriptionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Subscription not found"));

        if (request.getPlanId() != null) {
            existing.setPlan(resolvePlan(request.getPlanId()));
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            existing.setStatus(normalizeStatus(request.getStatus()));
        }
        if (request.getStartAt() != null) {
            existing.setStartAt(request.getStartAt());
        }
        if (request.getEndAt() != null) {
            existing.setEndAt(request.getEndAt());
        }
        if (existing.getStartAt() != null && existing.getEndAt() != null
                && existing.getEndAt().isBefore(existing.getStartAt())) {
            throw new RuntimeException("endAt must be >= startAt");
        }
        if (request.getAutoRenew() != null) {
            existing.setAutoRenew(request.getAutoRenew());
        }
        if (request.getTrialEndAt() != null) {
            existing.setTrialEndAt(request.getTrialEndAt());
        }
        return merchantSubscriptionRepository.save(existing);
    }

    @Transactional
    public void deleteById(Long id) {
        if (id == null) {
            throw new RuntimeException("id is required");
        }
        if (!merchantSubscriptionRepository.existsById(id)) {
            throw new RuntimeException("Subscription not found");
        }
        merchantSubscriptionRepository.deleteById(id);
    }

    private void applyCreateFields(MerchantSubscription subscription, AdminMerchantSubscriptionCreateRequest request) {
        if (request.getStartAt() == null) {
            throw new RuntimeException("startAt is required");
        }
        if (request.getEndAt() == null) {
            throw new RuntimeException("endAt is required");
        }
        if (request.getEndAt().isBefore(request.getStartAt())) {
            throw new RuntimeException("endAt must be >= startAt");
        }
        subscription.setStartAt(request.getStartAt());
        subscription.setEndAt(request.getEndAt());
        subscription.setStatus(normalizeStatus(request.getStatus() == null ? MerchantSubscriptionStatus.ACTIVE.name() : request.getStatus()));
        subscription.setAutoRenew(Boolean.TRUE.equals(request.getAutoRenew()));
        subscription.setTrialEndAt(request.getTrialEndAt());
    }

    private MembershipPlan resolvePlan(Long planId) {
        if (planId == null) {
            throw new RuntimeException("planId is required");
        }
        MembershipPlan plan = membershipPlanRepository.findById(planId)
                .orElseThrow(() -> new RuntimeException("Membership plan not found"));
        if (plan.getStatus() == null || !"active".equalsIgnoreCase(plan.getStatus())) {
            throw new RuntimeException("Membership plan is not active");
        }
        return plan;
    }

    private MerchantSubscriptionStatus normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new RuntimeException("status is required");
        }
        try {
            return LegacyEnumMapper.fromNameOrCode(MerchantSubscriptionStatus.class, status);
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("status must be ACTIVE/CANCELED/EXPIRED/TRIALING");
        }
    }
}

