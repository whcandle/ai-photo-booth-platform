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
@Table(name = "sys_withdrawal_request")
@Getter
@Setter
public class LegacyWithdrawRequestRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "request_id")
    private Long requestId;

    @Column(name = "request_no")
    private String requestNo;

    @Column(name = "merchant_id")
    private Long merchantId;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "status")
    private Byte status;

    @Column(name = "proof_image_url")
    private String proofImageUrl;

    @Column(name = "remark")
    private String remark;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "handle_time")
    private LocalDateTime handleTime;
}
