package com.mg.platform.service;

import com.mg.platform.domain.PointsLedger;
import com.mg.platform.domain.User;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.repo.PointsLedgerRepository;
import com.mg.platform.repo.UserRepository;
import com.mg.platform.security.PlatformUserDetails;
import com.mg.platform.web.admin.dto.AdminPointsAdjustRequest;
import lombok.RequiredArgsConstructor;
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
    private static final String TYPE_ADJUST = "ADJUST";

    private final PointsLedgerRepository pointsLedgerRepository;
    private final MerchantRepository merchantRepository;
    private final UserRepository userRepository;

    public record PagedPointsLedger(List<PointsLedger> records, long total) {}

    @Transactional(readOnly = true)
    public PagedPointsLedger listByMerchantId(Long merchantId, Integer pageNum, Integer pageSize) {
        assertAdminOperator();
        if (merchantId == null) {
            throw new RuntimeException("merchantId is required");
        }
        merchantRepository.findById(merchantId).orElseThrow(() -> new RuntimeException("Merchant not found"));

        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        List<PointsLedger> all = pointsLedgerRepository.findByMerchantIdOrderByIdDesc(merchantId);
        long total = all.size();
        int from = Math.min((pn - 1) * ps, all.size());
        int to = Math.min(from + ps, all.size());
        return new PagedPointsLedger(all.subList(from, to), total);
    }

    @Transactional
    public PointsLedger adjustPoints(Long merchantId, AdminPointsAdjustRequest request) {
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

        PointsLedger entry = new PointsLedger();
        entry.setMerchantId(merchantId);
        entry.setType(TYPE_ADJUST);
        entry.setDelta(request.getDelta());
        entry.setRefType("ADMIN_MANUAL");
        entry.setRefId(null);
        entry.setNote(trimToNull(request.getNote()));
        entry.setCreatedByUserId(resolveCurrentUserId());
        entry.setCreatedAt(LocalDateTime.now());
        return pointsLedgerRepository.save(entry);
    }

    private void assertAdminOperator() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof PlatformUserDetails principal) || !principal.isAdmin()) {
            throw new AccessDeniedException("ADMIN role required");
        }
    }

    private Long resolveCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            return null;
        }
        return userRepository.findByEmail(auth.getName()).map(User::getId).orElse(null);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

