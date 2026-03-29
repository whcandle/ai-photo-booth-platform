package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mg.platform.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "membership_plans")
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class MembershipPlan extends BaseEntity {

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(nullable = false, length = 16)
    private String billingPeriod = "YEAR";

    @Column(name = "price_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceAmount;

    @Column(name = "price_currency", nullable = false, length = 8)
    private String priceCurrency = "USD";

    @Column(name = "included_credits", nullable = false)
    private Integer includedCredits = 0;

    /**
     * Status: ACTIVE / INACTIVE
     */
    @Column(nullable = false, length = 32)
    private String status = "ACTIVE";

    /**
     * Legacy support: duration in months (1/3/6/12)
     */
    @Column(name = "duration_months", nullable = false)
    private Integer durationMonths;

    @Column(name = "description", length = 500)
    private String description;
}

