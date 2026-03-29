package com.mg.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Global/Merchant pricing configuration for credits consumption.
 *
 * Note: pricing_rules table does not contain updated_at, so this entity does not extend BaseEntity.
 */
@Entity
@Table(name = "pricing_rules")
@Getter
@Setter
public class PricingRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 16)
    private String scope; // GLOBAL / MERCHANT

    @Column(name = "merchant_id")
    private Long merchantId; // nullable for GLOBAL

    @Column(name = "item_type", nullable = false, length = 16)
    private String itemType; // IMAGE / VIDEO

    @Column(name = "credits_per_item", nullable = false)
    private Integer creditsPerItem;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo; // null means permanent

    @Column(name = "created_by_user_id")
    private Long createdByUserId; // nullable

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

