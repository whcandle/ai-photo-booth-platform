package com.mg.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "sys_order")
@Getter
@Setter
public class LegacyOrderRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "order_no")
    private String orderNo;

    @Column(name = "merchant_id")
    private Long merchantId;

    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "template_id")
    private Long templateId;

    @Column(name = "total_amount")
    private BigDecimal totalAmount;

    @Column(name = "merchant_income")
    private BigDecimal merchantIncome;

    @Column(name = "platform_income")
    private BigDecimal platformIncome;

    @Column(name = "status")
    private Byte status;

    @Column(name = "pay_channel")
    private String payChannel;

    @Column(name = "third_party_no")
    private String thirdPartyNo;

    @Column(name = "session_id")
    private String sessionId;

    @Column(name = "order_type")
    private Byte orderType;

    @Column(name = "points")
    private Integer points;

    @Column(name = "plan_id")
    private Long planId;

    @Column(name = "payer_account")
    private String payerAccount;

    @Column(name = "currency")
    private String currency = "USD";

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "pay_time")
    private LocalDateTime payTime;
}
