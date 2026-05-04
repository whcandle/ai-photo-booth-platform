package com.mg.platform.domain;

import com.mg.platform.domain.enums.PointsLedgerType;
import com.mg.platform.persistence.converter.PointsLedgerTypeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Merchant points ledger.
 *
 * Note: points_ledger table has created_at only (no updated_at),
 * so this entity does not extend BaseEntity.
 */
@Entity
@Table(name = "points_ledger")
@Getter
@Setter
public class PointsLedger {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "merchant_id", nullable = false)
    private Long merchantId;

    @Convert(converter = PointsLedgerTypeConverter.class)
    @Column(nullable = false, length = 32)
    private PointsLedgerType type;

    @Column(nullable = false)
    private Integer delta;

    @Column(name = "ref_type", length = 32)
    private String refType;

    @Column(name = "ref_id")
    private Long refId;

    @Column(length = 255)
    private String note;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

