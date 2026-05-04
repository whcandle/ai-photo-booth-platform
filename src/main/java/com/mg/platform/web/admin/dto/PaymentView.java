package com.mg.platform.web.admin.dto;

import com.mg.platform.domain.SysBillRecord;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

@Data
@AllArgsConstructor
public class PaymentView {
    private Long id;
    private Long merchantId;
    private String type;
    private String provider;
    private String providerTxnId;
    private BigDecimal amount;
    private String currency;
    private String statusCode;
    private String status;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static PaymentView fromBillRecord(SysBillRecord bill) {
        String statusCode = bill.getStatus();
        return new PaymentView(
                bill.getBillId(),
                bill.getMerchantId(),
                bill.getBillType(),
                bill.getPaymentMethod(),
                bill.getBillCode(),
                bill.getAmount(),
                bill.getCurrency(),
                statusCode,
                toSemanticStatus(statusCode),
                bill.getCreateTime(),
                bill.getCreateTime(),
                bill.getUpdateTime()
        );
    }

    private static String toSemanticStatus(String statusCode) {
        if (statusCode == null || statusCode.isBlank()) {
            return "UNKNOWN";
        }
        return statusCode.trim().toUpperCase(Locale.ROOT);
    }
}
