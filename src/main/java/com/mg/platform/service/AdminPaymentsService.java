package com.mg.platform.service;

import com.mg.platform.domain.SysBillRecord;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.repo.MerchantSubscriptionRepository;
import com.mg.platform.repo.PointsLedgerRepository;
import com.mg.platform.repo.SysBillRepository;
import com.mg.platform.security.PlatformUserDetails;
import com.mg.platform.web.admin.dto.PaymentView;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AdminPaymentsService {
    private final SysBillRepository sysBillRepository;
    private final MerchantRepository merchantRepository;
    private final MerchantSubscriptionRepository merchantSubscriptionRepository;
    private final PointsLedgerRepository pointsLedgerRepository;

    public record PagedPayments(List<SysBillRecord> records, long total) {}
    public record PagedPaymentsView(List<PaymentView> records, long total) {}

    @Data
    public static class PaymentDetailDto {
        private SysBillRecord bill;
        private Long subscriptionCount;
        private Long pointsLedgerCount;
    }

    @Transactional(readOnly = true)
    public PagedPayments listByMerchantId(Long merchantId, Integer pageNum, Integer pageSize) {
        if (merchantId == null) {
            throw new RuntimeException("merchantId is required");
        }
        merchantRepository.findById(merchantId).orElseThrow(() -> new RuntimeException("Merchant not found"));

        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        PageRequest pageable = PageRequest.of(pn - 1, ps, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<SysBillRecord> page = sysBillRepository.findByMerchantId(merchantId, pageable);
        return new PagedPayments(page.getContent(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Optional<PaymentDetailDto> getById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return sysBillRepository.findById(id).map(bill -> {
            PaymentDetailDto dto = new PaymentDetailDto();
            dto.setBill(bill);
            dto.setSubscriptionCount(merchantSubscriptionRepository.countByMerchantId(bill.getMerchantId()));
            dto.setPointsLedgerCount(pointsLedgerRepository.countByMerchantId(bill.getMerchantId()));
            return dto;
        });
    }

    @Transactional(readOnly = true)
    public PagedPayments listForMerchantReadonly(Long requestedMerchantId, Integer pageNum, Integer pageSize) {
        PlatformUserDetails user = currentUserOrThrow();
        Long effectiveMerchantId = requestedMerchantId;
        if (!user.isAdmin()) {
            if (user.getMerchantId() == null) {
                throw new AccessDeniedException("Merchant account has no merchant assignment");
            }
            effectiveMerchantId = user.getMerchantId();
        } else if (effectiveMerchantId == null) {
            throw new RuntimeException("merchantId is required for ADMIN");
        }
        return listByMerchantId(effectiveMerchantId, pageNum, pageSize);
    }

    private PlatformUserDetails currentUserOrThrow() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof PlatformUserDetails user)) {
            throw new AccessDeniedException("Unauthorized");
        }
        return user;
    }
}

