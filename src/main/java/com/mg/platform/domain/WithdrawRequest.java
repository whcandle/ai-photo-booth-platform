package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mg.platform.common.BaseEntity;
import com.mg.platform.domain.enums.WithdrawStatus;
import com.mg.platform.persistence.converter.WithdrawStatusConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "withdraw_requests")
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class WithdrawRequest extends BaseEntity {
    @Column(name = "request_no", nullable = false, unique = true, length = 64)
    private String requestNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merchant_id", nullable = false)
    private Merchant merchant;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Convert(converter = WithdrawStatusConverter.class)
    @Column(name = "status_code", nullable = false, length = 16)
    private WithdrawStatus status;

    @Column(name = "proof_url", length = 512)
    private String proofUrl;

    @Column(length = 255)
    private String remark;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Column(name = "handled_by_user_id")
    private Long handledByUserId;
}

