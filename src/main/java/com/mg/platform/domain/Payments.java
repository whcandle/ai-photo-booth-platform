package com.mg.platform.domain;

import com.mg.platform.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
@Getter
@Setter
public class Payments extends BaseEntity {
    @Column(name = "merchant_id", nullable = false)
    private Long merchantId;

    @Column(nullable = false, length = 32)
    private String type; // MEMBERSHIP / CREDIT_TOPUP

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(name = "provider_txn_id", length = 128)
    private String providerTxnId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 8)
    private String currency = "USD";

    @Column(nullable = false, length = 32)
    private String status; // PENDING/PAID/FAILED/REFUNDED

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "meta_json", columnDefinition = "JSON")
    private String metaJson;
}

