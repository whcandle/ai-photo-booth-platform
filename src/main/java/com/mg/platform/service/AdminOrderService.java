package com.mg.platform.service;

import com.mg.platform.domain.LegacyOrderRecord;
import com.mg.platform.domain.Merchant;
import com.mg.platform.repo.LegacyOrderRepository;
import com.mg.platform.repo.MerchantRepository;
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
                .map(order -> OrderView.fromLegacyEntity(order, merchantNameMap.get(order.getMerchantId())));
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

