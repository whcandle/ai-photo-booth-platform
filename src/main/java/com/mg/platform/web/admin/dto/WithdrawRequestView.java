package com.mg.platform.web.admin.dto;

import com.mg.platform.domain.LegacyWithdrawRequestRecord;
import com.mg.platform.domain.WithdrawRequest;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

@Data
public class WithdrawRequestView {
    private Long id;
    private String requestNo;
    private Long merchantId;
    private String merchantName;
    private BigDecimal amount;
    private String statusCode;
    private String status;
    private String proofUrl;
    private String remark;
    private LocalDateTime handledAt;
    private Long handledByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static WithdrawRequestView fromEntity(WithdrawRequest entity) {
        WithdrawRequestView view = new WithdrawRequestView();
        view.setId(entity.getId());
        view.setRequestNo(entity.getRequestNo());
        view.setMerchantId(entity.getMerchant() != null ? entity.getMerchant().getId() : null);
        view.setMerchantName(entity.getMerchant() != null ? entity.getMerchant().getName() : null);
        view.setAmount(entity.getAmount());
        view.setStatusCode(entity.getStatus() != null ? entity.getStatus().getCode() : null);
        view.setStatus(entity.getStatus() != null ? entity.getStatus().name() : null);
        view.setProofUrl(entity.getProofUrl());
        view.setRemark(entity.getRemark());
        view.setHandledAt(entity.getHandledAt());
        view.setHandledByUserId(entity.getHandledByUserId());
        view.setCreatedAt(entity.getCreatedAt());
        view.setUpdatedAt(entity.getUpdatedAt());
        return view;
    }

    public static WithdrawRequestView fromLegacyEntity(LegacyWithdrawRequestRecord entity, String merchantName) {
        WithdrawRequestView view = new WithdrawRequestView();
        view.setId(entity.getRequestId());
        view.setRequestNo(entity.getRequestNo());
        view.setMerchantId(entity.getMerchantId());
        view.setMerchantName(merchantName);
        view.setAmount(entity.getAmount());
        String statusCode = entity.getStatus() == null ? null : String.valueOf(entity.getStatus());
        view.setStatusCode(statusCode);
        view.setStatus(toSemanticStatus(statusCode));
        view.setProofUrl(entity.getProofImageUrl());
        view.setRemark(entity.getRemark());
        view.setHandledAt(entity.getHandleTime());
        view.setHandledByUserId(null);
        view.setCreatedAt(entity.getCreateTime());
        view.setUpdatedAt(entity.getHandleTime());
        return view;
    }

    private static String toSemanticStatus(String statusCode) {
        if (statusCode == null || statusCode.isBlank()) {
            return "PENDING";
        }
        return switch (statusCode.trim().toLowerCase(Locale.ROOT)) {
            case "1", "approved" -> "APPROVED";
            case "2", "rejected" -> "REJECTED";
            default -> "PENDING";
        };
    }
}

