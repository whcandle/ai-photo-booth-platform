package com.mg.platform.service;

import com.mg.platform.domain.LegacyOrderRecord;
import com.mg.platform.domain.Merchant;
import com.mg.platform.domain.Activity;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.MembershipPlan;
import com.mg.platform.repo.LegacyOrderRepository;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.repo.ActivityRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.MembershipPlanRepository;
import com.mg.platform.web.admin.dto.OrderView;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminOrderService {
    private final LegacyOrderRepository legacyOrderRepository;
    private final MerchantRepository merchantRepository;
    private final ActivityRepository activityRepository;
    private final TemplateRepository templateRepository;
    private final MembershipPlanRepository membershipPlanRepository;

    public record PagedOrdersView(List<OrderView> records, long total) {}

    @Transactional(readOnly = true)
    public PagedOrdersView listOrders(Long merchantId, String statusRaw, String orderNo, Integer pageNum, Integer pageSize) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        Byte statusFilter = parseOrderStatus(statusRaw);
        String orderNoFilter = trimToNull(orderNo);

        Specification<LegacyOrderRecord> spec = (root, query, cb) -> cb.conjunction();
        if (merchantId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("merchantId"), merchantId));
        }
        if (statusFilter != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), statusFilter));
        }
        if (orderNoFilter != null) {
            spec = spec.and((root, query, cb) -> cb.like(root.get("orderNo"), "%" + orderNoFilter + "%"));
        }

        PageRequest pageable = PageRequest.of(pn - 1, ps, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<LegacyOrderRecord> page = legacyOrderRepository.findAll(spec, pageable);

        Map<Long, String> merchantNameMap = merchantRepository.findAllById(
                        page.getContent().stream().map(LegacyOrderRecord::getMerchantId).filter(java.util.Objects::nonNull).collect(Collectors.toSet())
                ).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName, (a, b) -> a));

        List<OrderView> records = page.getContent().stream()
                .map(order -> OrderView.fromLegacyEntity(order, merchantNameMap.get(order.getMerchantId())))
                .toList();

        // Batch fetch event names, template names, plan names
        java.util.Set<Long> eventIds = page.getContent().stream()
                .map(LegacyOrderRecord::getEventId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        java.util.Set<Long> templateIds = page.getContent().stream()
                .map(LegacyOrderRecord::getTemplateId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        java.util.Set<Long> planIds = page.getContent().stream()
                .map(LegacyOrderRecord::getPlanId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());

        java.util.Map<Long, String> eventNameMap = eventIds.isEmpty() ? java.util.Collections.emptyMap() :
                activityRepository.findAllById(eventIds).stream()
                        .collect(Collectors.toMap(Activity::getId, Activity::getName, (a, b) -> a));

        java.util.Map<Long, String> templateNameMap = templateIds.isEmpty() ? java.util.Collections.emptyMap() :
                templateRepository.findAllById(templateIds).stream()
                        .collect(Collectors.toMap(Template::getId, Template::getName, (a, b) -> a));

        java.util.Map<Long, String> planNameMap = planIds.isEmpty() ? java.util.Collections.emptyMap() :
                membershipPlanRepository.findAllById(planIds).stream()
                        .collect(Collectors.toMap(MembershipPlan::getId, MembershipPlan::getName, (a, b) -> a));

        records.forEach(view -> {
            LegacyOrderRecord entity = page.getContent().stream()
                    .filter(o -> o.getOrderId().equals(view.getId()))
                    .findFirst()
                    .orElse(null);
            if (entity != null) {
                if (entity.getEventId() != null) {
                    view.setEventName(eventNameMap.get(entity.getEventId()));
                }
                if (entity.getTemplateId() != null) {
                    view.setTemplateName(templateNameMap.get(entity.getTemplateId()));
                }
                if (entity.getPlanId() != null) {
                    view.setPlanName(planNameMap.get(entity.getPlanId()));
                }
            }
        });

        return new PagedOrdersView(records, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Optional<OrderView> getById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        Map<Long, String> merchantNameMap = merchantRepository.findAll().stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName, (a, b) -> a));
        return legacyOrderRepository.findById(id)
                .map(order -> {
                    OrderView view = OrderView.fromLegacyEntity(order, merchantNameMap.get(order.getMerchantId()));
                    if (order.getEventId() != null) {
                        activityRepository.findById(order.getEventId()).ifPresent(e -> view.setEventName(e.getName()));
                    }
                    if (order.getTemplateId() != null) {
                        templateRepository.findById(order.getTemplateId()).ifPresent(t -> view.setTemplateName(t.getName()));
                    }
                    if (order.getPlanId() != null) {
                        membershipPlanRepository.findById(order.getPlanId()).ifPresent(p -> view.setPlanName(p.getName()));
                    }
                    return view;
                });
    }

    private Byte parseOrderStatus(String statusRaw) {
        if (statusRaw == null || statusRaw.isBlank()) {
            return null;
        }
        String s = statusRaw.trim().toUpperCase();
        return switch (s) {
            case "0", "PENDING" -> (byte) 0;
            case "1", "PAID" -> (byte) 1;
            case "4", "CLOSED", "TIMEOUT" -> (byte) 4;
            default -> throw new RuntimeException("Unsupported order status: " + statusRaw);
        };
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

