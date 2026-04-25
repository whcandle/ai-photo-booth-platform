package com.mg.platform.service.system;

import com.mg.platform.domain.MembershipPlan;
import com.mg.platform.domain.User;
import com.mg.platform.repo.MembershipPlanRepository;
import com.mg.platform.repo.UserRepository;
import com.mg.platform.web.admin.system.dto.ChangeMembershipPlanStatusRequest;
import com.mg.platform.web.admin.system.dto.MembershipPlanCreateRequest;
import com.mg.platform.web.admin.system.dto.MembershipPlanUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminMembershipPlanService {
    private static final Set<Integer> ALLOWED_DURATION_MONTHS = Set.of(1, 3, 6, 12);

    private final MembershipPlanRepository membershipPlanRepository;
    private final UserRepository userRepository;

    public record PagedMembershipPlans(List<MembershipPlan> records, long total) {}

    public PagedMembershipPlans listPlans(Integer pageNum,
                                          Integer pageSize,
                                          String name,
                                          String status,
                                          Integer durationMonths) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;

        List<MembershipPlan> filtered = membershipPlanRepository.findAll().stream()
                .filter(p -> {
                    if (name == null || name.isBlank()) return true;
                    return p.getName() != null && p.getName().contains(name);
                })
                .filter(p -> {
                    if (status == null || status.isBlank()) return true;
                    return status.equalsIgnoreCase(p.getStatus());
                })
                .filter(p -> durationMonths == null ? true : durationMonths.equals(p.getDurationMonths()))
                .sorted(Comparator.comparing(MembershipPlan::getId).reversed())
                .collect(Collectors.toList());

        long total = filtered.size();
        int from = Math.min((pn - 1) * ps, filtered.size());
        int to = Math.min(from + ps, filtered.size());
        return new PagedMembershipPlans(filtered.subList(from, to), total);
    }

    public MembershipPlan createPlan(MembershipPlanCreateRequest request) {
        String code = generateUniqueCode();
        MembershipPlan plan = new MembershipPlan();
        plan.setCode(code);

        applyFromRequest(plan, request, true);

        // createdAt/updatedAt handled by JPA auditing
        return membershipPlanRepository.save(plan);
    }

    public MembershipPlan updatePlan(Long planId, MembershipPlanUpdateRequest request) {
        if (planId == null) throw new RuntimeException("planId is required");
        MembershipPlan existing = membershipPlanRepository.findById(planId)
                .orElseThrow(() -> new RuntimeException("Membership plan not found"));

        applyFromRequest(existing, request, false);
        return membershipPlanRepository.save(existing);
    }

    public boolean changeStatus(Long planId, ChangeMembershipPlanStatusRequest request) {
        if (planId == null) throw new RuntimeException("planId is required");
        if (request == null || request.getStatus() == null || request.getStatus().isBlank()) {
            throw new RuntimeException("status is required");
        }

        String normalized = normalizeStatus(request.getStatus());
        MembershipPlan existing = membershipPlanRepository.findById(planId)
                .orElseThrow(() -> new RuntimeException("Membership plan not found"));
        existing.setStatus(normalized);
        membershipPlanRepository.save(existing);
        return true;
    }

    private void applyFromRequest(MembershipPlan plan, MembershipPlanCreateRequest request, boolean isCreate) {
        validateRequired(request);
        int durationMonths = normalizeDurationMonths(request.getDurationMonths());

        plan.setName(request.getName().trim());
        plan.setDurationMonths(durationMonths);
        plan.setBillingPeriod(durationMonths == 12 ? "YEAR" : "MONTH");

        BigDecimal priceAmount = request.getPriceAmount();
        if (priceAmount == null) throw new RuntimeException("priceAmount is required");
        if (priceAmount.compareTo(BigDecimal.ZERO) < 0) throw new RuntimeException("priceAmount must be >= 0");
        plan.setPriceAmount(priceAmount);

        Integer includedCredits = request.getIncludedCredits();
        if (includedCredits == null) includedCredits = 0;
        if (includedCredits < 0) throw new RuntimeException("includedCredits must be >= 0");
        plan.setIncludedCredits(includedCredits);

        String status = request.getStatus();
        plan.setStatus(status == null || status.isBlank() ? "active" : normalizeStatus(status));

        plan.setDescription(request.getDescription());
    }

    private void applyFromRequest(MembershipPlan plan, MembershipPlanUpdateRequest request, boolean isCreate) {
        if (request == null) throw new RuntimeException("request is required");

        if (request.getName() != null) {
            if (request.getName().isBlank()) throw new RuntimeException("name is required");
            plan.setName(request.getName().trim());
        }
        if (request.getDurationMonths() != null) {
            int dm = normalizeDurationMonths(request.getDurationMonths());
            plan.setDurationMonths(dm);
            plan.setBillingPeriod(dm == 12 ? "YEAR" : "MONTH");
        }
        if (request.getPriceAmount() != null) {
            BigDecimal priceAmount = request.getPriceAmount();
            if (priceAmount.compareTo(BigDecimal.ZERO) < 0) throw new RuntimeException("priceAmount must be >= 0");
            plan.setPriceAmount(priceAmount);
        }
        if (request.getIncludedCredits() != null) {
            Integer includedCredits = request.getIncludedCredits();
            if (includedCredits < 0) throw new RuntimeException("includedCredits must be >= 0");
            plan.setIncludedCredits(includedCredits);
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            plan.setStatus(normalizeStatus(request.getStatus()));
        }
        if (request.getDescription() != null) {
            plan.setDescription(request.getDescription());
        }
    }

    private void validateRequired(MembershipPlanCreateRequest request) {
        if (request == null) throw new RuntimeException("request is required");
        if (request.getName() == null || request.getName().isBlank()) throw new RuntimeException("name is required");
        if (request.getDurationMonths() == null) throw new RuntimeException("durationMonths is required");
        if (request.getPriceAmount() == null) throw new RuntimeException("priceAmount is required");
    }

    private int normalizeDurationMonths(Integer durationMonths) {
        if (durationMonths == null) throw new RuntimeException("durationMonths is required");
        if (!ALLOWED_DURATION_MONTHS.contains(durationMonths)) {
            throw new RuntimeException("durationMonths must be one of 1/3/6/12");
        }
        return durationMonths;
    }

    private String normalizeStatus(String status) {
        String s = status.trim().toLowerCase();
        if (!("active".equals(s) || "inactive".equals(s))) {
            throw new RuntimeException("status must be ACTIVE/INACTIVE (or active/inactive)");
        }
        return s;
    }

    private String generateUniqueCode() {
        // membership_plans.code has UNIQUE constraint; generate a reasonably unique code.
        for (int i = 0; i < 5; i++) {
            String code = "PLAN_" + System.currentTimeMillis() + "_" + (long) (Math.random() * 1000000);
            if (membershipPlanRepository.findByCode(code).isEmpty()) return code;
        }
        throw new RuntimeException("Cannot generate unique plan code");
    }

    // kept for future use (created_by_user_id style); current entity doesn't store it.
    @SuppressWarnings("unused")
    private Optional<Long> resolveCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) return Optional.empty();
        String email = auth.getName();
        return userRepository.findByEmail(email).map(User::getId);
    }
}

