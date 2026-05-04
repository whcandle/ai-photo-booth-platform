package com.mg.platform.service;

import com.mg.platform.domain.LegacyWithdrawRequestRecord;
import com.mg.platform.domain.Merchant;
import com.mg.platform.repo.LegacyWithdrawRequestRepository;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.web.admin.dto.WithdrawRequestView;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminWithdrawService {
    private final LegacyWithdrawRequestRepository legacyWithdrawRequestRepository;
    private final MerchantRepository merchantRepository;

    public record PagedWithdrawRequestsView(List<WithdrawRequestView> records, long total) {}

    @Transactional(readOnly = true)
    public PagedWithdrawRequestsView listWithdrawRequests(Long merchantId, String statusRaw, Integer pageNum, Integer pageSize) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        Byte statusFilter = parseWithdrawStatus(statusRaw);

        Specification<LegacyWithdrawRequestRecord> spec = (root, query, cb) -> cb.conjunction();
        if (merchantId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("merchantId"), merchantId));
        }
        if (statusFilter != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), statusFilter));
        }

        PageRequest pageable = PageRequest.of(pn - 1, ps, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<LegacyWithdrawRequestRecord> page = legacyWithdrawRequestRepository.findAll(spec, pageable);

        Map<Long, String> merchantNameMap = merchantRepository.findAllById(
                        page.getContent().stream().map(LegacyWithdrawRequestRecord::getMerchantId).filter(java.util.Objects::nonNull).collect(Collectors.toSet())
                ).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName, (a, b) -> a));

        List<WithdrawRequestView> records = page.getContent().stream()
                .map(record -> WithdrawRequestView.fromLegacyEntity(record, merchantNameMap.get(record.getMerchantId())))
                .toList();
        return new PagedWithdrawRequestsView(records, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Optional<WithdrawRequestView> getById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        Map<Long, String> merchantNameMap = merchantRepository.findAll().stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName, (a, b) -> a));
        return legacyWithdrawRequestRepository.findById(id)
                .map(record -> WithdrawRequestView.fromLegacyEntity(record, merchantNameMap.get(record.getMerchantId())));
    }

    @Transactional
    public WithdrawRequestView approve(Long id, String proofUrl, String remark) {
        LegacyWithdrawRequestRecord request = requirePendingRequest(id);
        request.setStatus((byte) 1);
        request.setProofImageUrl(trimToNull(proofUrl));
        request.setRemark(trimToNull(remark));
        request.setHandleTime(LocalDateTime.now());
        LegacyWithdrawRequestRecord saved = legacyWithdrawRequestRepository.save(request);
        String merchantName = merchantRepository.findById(saved.getMerchantId()).map(Merchant::getName).orElse(null);
        return WithdrawRequestView.fromLegacyEntity(saved, merchantName);
    }

    @Transactional
    public WithdrawRequestView reject(Long id, String remark) {
        LegacyWithdrawRequestRecord request = requirePendingRequest(id);
        request.setStatus((byte) 2);
        request.setRemark(trimToNull(remark));
        request.setHandleTime(LocalDateTime.now());
        LegacyWithdrawRequestRecord saved = legacyWithdrawRequestRepository.save(request);
        String merchantName = merchantRepository.findById(saved.getMerchantId()).map(Merchant::getName).orElse(null);
        return WithdrawRequestView.fromLegacyEntity(saved, merchantName);
    }

    private LegacyWithdrawRequestRecord requirePendingRequest(Long id) {
        if (id == null) {
            throw new RuntimeException("id is required");
        }
        LegacyWithdrawRequestRecord request = legacyWithdrawRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Withdraw request not found"));
        if (request.getStatus() == null || request.getStatus() != (byte) 0) {
            throw new RuntimeException("Withdraw request already handled");
        }
        return request;
    }

    private Byte parseWithdrawStatus(String statusRaw) {
        if (statusRaw == null || statusRaw.isBlank()) {
            return null;
        }
        String s = statusRaw.trim().toUpperCase();
        return switch (s) {
            case "0", "PENDING" -> (byte) 0;
            case "1", "APPROVED" -> (byte) 1;
            case "2", "REJECTED" -> (byte) 2;
            default -> throw new RuntimeException("Unsupported withdrawal status: " + statusRaw);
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

