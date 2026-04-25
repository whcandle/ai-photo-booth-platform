package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mg.platform.common.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "sys_member_package")
@AttributeOverrides({
    @AttributeOverride(name = "id", column = @Column(name = "package_id")),
    @AttributeOverride(name = "createdAt", column = @Column(name = "create_time", updatable = false)),
    @AttributeOverride(name = "updatedAt", column = @Column(name = "update_time"))
})
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class MembershipPlan extends BaseEntity {

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "duration", nullable = false)
    private Integer durationMonths;

    @Column(name = "billing_period", nullable = false, length = 16)
    private String billingPeriod = "YEAR";

    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal priceAmount;

    @Column(name = "price_currency", nullable = false, length = 8)
    private String priceCurrency = "CNY";

    @Column(name = "points", nullable = false)
    private Integer includedCredits = 0;

    @Column(length = 20)
    private String status = "active";

    @Column(name = "description", length = 500)
    private String description;
}

