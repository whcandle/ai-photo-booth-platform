package com.mg.platform.web.admin.dto;

import com.mg.platform.domain.LegacyOrderRecord;
import com.mg.platform.domain.OrderRecord;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

@Data
public class OrderView {
    private Long id;
    private Long merchantId;
    private String merchantName;
    private String orderNo;
    private BigDecimal amount;
    private BigDecimal merchantIncome;
    private BigDecimal platformIncome;
    private String currency;
    private String statusCode;
    private String status;
    private LocalDateTime paidAt;
    private String legacySource;
    private Long legacyRefId;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private Integer orderType;
    private Integer points;
    private Long planId;
    private String payChannel;
    private String thirdPartyNo;
    private String sessionId;
    private String eventName;
    private String templateName;
    private String planName;
    private String payerAccount;

    public static OrderView fromEntity(OrderRecord entity) {
        OrderView view = new OrderView();
        view.setId(entity.getId());
        view.setMerchantId(entity.getMerchant() != null ? entity.getMerchant().getId() : null);
        view.setMerchantName(entity.getMerchant() != null ? entity.getMerchant().getName() : null);
        view.setOrderNo(entity.getOrderNo());
        view.setAmount(entity.getAmount());
        view.setMerchantIncome(null);
        view.setPlatformIncome(null);
        view.setCurrency(entity.getCurrency());
        view.setStatusCode(entity.getStatus() != null ? entity.getStatus().getCode() : null);
        view.setStatus(entity.getStatus() != null ? entity.getStatus().name() : null);
        view.setPaidAt(entity.getPaidAt());
        view.setLegacySource(entity.getLegacySource());
        view.setLegacyRefId(entity.getLegacyRefId());
        view.setRemark(entity.getRemark());
        view.setCreatedAt(entity.getCreatedAt());
        view.setUpdatedAt(entity.getUpdatedAt());
        return view;
    }

    public static OrderView fromLegacyEntity(LegacyOrderRecord entity, String merchantName) {
        OrderView view = new OrderView();
        view.setId(entity.getOrderId());
        view.setMerchantId(entity.getMerchantId());
        view.setMerchantName(merchantName);
        view.setOrderNo(entity.getOrderNo());
        view.setAmount(entity.getTotalAmount());
        view.setMerchantIncome(entity.getMerchantIncome());
        view.setPlatformIncome(entity.getPlatformIncome());
        view.setCurrency(entity.getCurrency());
        String statusCode = entity.getStatus() == null ? null : String.valueOf(entity.getStatus());
        view.setStatusCode(statusCode);
        view.setStatus(toSemanticStatus(statusCode));
        view.setPaidAt(entity.getPayTime());
        view.setLegacySource("sys_order");
        view.setLegacyRefId(entity.getOrderId());
        view.setRemark(entity.getPayChannel());
        view.setCreatedAt(entity.getCreateTime());
        view.setUpdatedAt(entity.getPayTime());

        view.setOrderType(entity.getOrderType() == null ? null : entity.getOrderType().intValue());
        view.setPoints(entity.getPoints());
        view.setPlanId(entity.getPlanId());
        view.setPayChannel(entity.getPayChannel());
        view.setThirdPartyNo(entity.getThirdPartyNo());
        view.setSessionId(entity.getSessionId());
        view.setPayerAccount(entity.getPayerAccount());
        return view;
    }

    private static String toSemanticStatus(String statusCode) {
        if (statusCode == null || statusCode.isBlank()) {
            return "PENDING";
        }
        return switch (statusCode.trim().toLowerCase(Locale.ROOT)) {
            case "1", "paid" -> "PAID";
            case "4", "closed", "timeout" -> "CLOSED";
            default -> "PENDING";
        };
    }
}

