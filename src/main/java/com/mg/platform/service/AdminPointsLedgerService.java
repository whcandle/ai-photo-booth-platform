package com.mg.platform.service;

import com.mg.platform.domain.LegacyMerchantPointLogRecord;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.repo.LegacyMerchantPointLogRepository;
import com.mg.platform.security.PlatformUserDetails;
import com.mg.platform.web.admin.dto.PointsLedgerView;
import com.mg.platform.web.admin.dto.AdminPointsAdjustRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminPointsLedgerService {
    private final LegacyMerchantPointLogRepository pointLogRepository;
    private final MerchantRepository merchantRepository;

    public record PagedPointsLedger(List<LegacyMerchantPointLogRecord> records, long total) {}
    public record PagedPointsLedgerView(List<PointsLedgerView> records, long total) {}

    @Transactional(readOnly = true)
    public PagedPointsLedger listByMerchantId(Long merchantId, Integer pageNum, Integer pageSize) {
        assertAdminOperator();
        if (merchantId == null) {
            throw new RuntimeException("merchantId is required");
        }
        merchantRepository.findById(merchantId).orElseThrow(() -> new RuntimeException("Merchant not found"));

        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        PageRequest pageable = PageRequest.of(pn - 1, ps, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<LegacyMerchantPointLogRecord> page = pointLogRepository.findByMerchantId(merchantId, pageable);
        return new PagedPointsLedger(page.getContent(), page.getTotalElements());
    }

    @Transactional
    public LegacyMerchantPointLogRecord adjustPoints(Long merchantId, AdminPointsAdjustRequest request) {
        assertAdminOperator();
        if (merchantId == null) {
            throw new RuntimeException("merchantId is required");
        }
        if (request == null) {
            throw new RuntimeException("request body is required");
        }
        if (request.getDelta() == null || request.getDelta() == 0) {
            throw new RuntimeException("delta is required and cannot be 0");
        }

        merchantRepository.findById(merchantId).orElseThrow(() -> new RuntimeException("Merchant not found"));

        LegacyMerchantPointLogRecord entry = new LegacyMerchantPointLogRecord();
        entry.setMerchantId(merchantId);
        entry.setAction("ADMIN_ADJUST");
        entry.setChangeType("adjust");
        entry.setChangeAmount(request.getDelta());
        entry.setRelatedId(null);
        entry.setRemark(trimToNull(request.getNote()));
        entry.setCreateTime(LocalDateTime.now());
        return pointLogRepository.save(entry);
    }

    private void assertAdminOperator() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof PlatformUserDetails principal) || !principal.isAdmin()) {
            throw new AccessDeniedException("ADMIN role required");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

