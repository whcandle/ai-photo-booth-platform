package com.mg.platform.service.system;

import com.mg.platform.domain.PricingRule;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.User;
import com.mg.platform.repo.PricingRuleRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminPricingRuleService {
    private final PricingRuleRepository pricingRuleRepository;
    private final TemplateRepository templateRepository;
    private final UserRepository userRepository;

    public record PagedPricingRules(List<PricingRule> records, long total) {}

    private static final String SCOPE_GLOBAL = "GLOBAL";

    public PagedPricingRules listRules(Integer pageNum, Integer pageSize, Long templateId) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;

        List<PricingRule> filtered = pricingRuleRepository.findAll().stream()
                .filter(r -> SCOPE_GLOBAL.equals(r.getScope()))
                .filter(r -> templateId == null || templateId.equals(r.getTemplateId()))
                .sorted(Comparator.comparing(PricingRule::getEffectiveFrom, Comparator.nullsLast(LocalDateTime::compareTo)).reversed()
                        .thenComparing(PricingRule::getId, Comparator.nullsLast(Long::compareTo)).reversed())
                .collect(Collectors.toList());

        long total = filtered.size();
        int from = Math.min((pn - 1) * ps, filtered.size());
        int to = Math.min(from + ps, filtered.size());
        return new PagedPricingRules(filtered.subList(from, to), total);
    }

    public PricingRule createRule(com.mg.platform.web.admin.system.dto.PricingRuleCreateRequest request) {
        Long templateId = requireTemplateId(request.getTemplateId());
        validateCredits(request.getCreditsPerItem());
        LocalDateTime effectiveFrom = requireNonNull("effectiveFrom", request.getEffectiveFrom());
        LocalDateTime effectiveTo = request.getEffectiveTo();
        validateEffectiveTo(effectiveFrom, effectiveTo);

        PricingRule rule = new PricingRule();
        rule.setScope(SCOPE_GLOBAL);
        rule.setMerchantId(null);
        rule.setTemplateId(templateId);
        rule.setCreditsPerItem(request.getCreditsPerItem());
        rule.setEffectiveFrom(effectiveFrom);
        rule.setEffectiveTo(effectiveTo);
        rule.setCreatedByUserId(resolveCurrentUserId().orElse(null));
        rule.setCreatedAt(LocalDateTime.now());

        return pricingRuleRepository.save(rule);
    }

    public PricingRule updateRule(Long ruleId, com.mg.platform.web.admin.system.dto.PricingRuleUpdateRequest request) {
        if (ruleId == null) throw new RuntimeException("ruleId is required");
        PricingRule existing = pricingRuleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("Pricing rule not found"));

        Long templateId = requireTemplateId(request.getTemplateId());
        validateCredits(request.getCreditsPerItem());
        LocalDateTime effectiveFrom = requireNonNull("effectiveFrom", request.getEffectiveFrom());
        LocalDateTime effectiveTo = request.getEffectiveTo();
        validateEffectiveTo(effectiveFrom, effectiveTo);

        existing.setTemplateId(templateId);
        existing.setCreditsPerItem(request.getCreditsPerItem());
        existing.setEffectiveFrom(effectiveFrom);
        existing.setEffectiveTo(effectiveTo);

        return pricingRuleRepository.save(existing);
    }

    public boolean deactivateRule(Long ruleId) {
        if (ruleId == null) throw new RuntimeException("ruleId is required");
        PricingRule existing = pricingRuleRepository.findById(ruleId)
                .orElseThrow(() -> new RuntimeException("Pricing rule not found"));

        existing.setEffectiveTo(LocalDateTime.now());
        pricingRuleRepository.save(existing);
        return true;
    }

    /**
     * Rule lookup used by future consumption logic.
     * Strategy B (overlap allowed):
     * - same templateId, same scope=GLOBAL
     * - effectiveFrom <= now && (effectiveTo is null || effectiveTo > now)
     * - pick effectiveFrom 最大的一条；若 effectiveFrom 相同，再按 id desc
     */
    public Optional<PricingRule> findApplicableRule(Long templateId, LocalDateTime now) {
        if (now == null) now = LocalDateTime.now();
        Long requiredTemplateId = requireTemplateId(templateId);
        List<PricingRule> list = pricingRuleRepository.findApplicableGlobalRule(requiredTemplateId, now);
        return list == null || list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    private Optional<Long> resolveCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) return Optional.empty();
        String email = auth.getName();
        return userRepository.findByEmail(email).map(User::getId);
    }

    private Long requireTemplateId(Long templateId) {
        if (templateId == null) {
            throw new RuntimeException("templateId is required");
        }
        Optional<Template> template = templateRepository.findByIdNotDeleted(templateId);
        if (template.isEmpty()) {
            throw new RuntimeException("Template not found");
        }
        return templateId;
    }

    private static void validateCredits(Integer creditsPerItem) {
        if (creditsPerItem == null || creditsPerItem <= 0) {
            throw new RuntimeException("creditsPerItem must be > 0");
        }
    }

    private static LocalDateTime requireNonNull(String field, LocalDateTime value) {
        if (value == null) throw new RuntimeException(field + " is required");
        return value;
    }

    private static void validateEffectiveTo(LocalDateTime effectiveFrom, LocalDateTime effectiveTo) {
        if (effectiveTo == null) return; // permanent
        if (!effectiveTo.isAfter(effectiveFrom)) {
            throw new RuntimeException("effectiveTo must be after effectiveFrom (or null for permanent)");
        }
    }
}

