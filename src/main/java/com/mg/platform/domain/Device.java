package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mg.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "devices")
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "merchant"})
public class Device extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    // merchant_id can be NULL for admin-side unbind (see V16__devices_allow_unbind_merchant.sql)
    @JoinColumn(name = "merchant_id", nullable = true)
    private Merchant merchant;

    public Long getMerchantId() {
        return merchant == null ? null : merchant.getId();
    }

    public String getMerchantName() {
        return merchant == null ? null : merchant.getName();
    }

    @Column(name = "device_code", nullable = false, length = 64)
    private String deviceCode;

    @Column(length = 255)
    private String secret;

    @Column(length = 128)
    private String name;

    @Column(nullable = false, length = 32)
    private String status = "ACTIVE";

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

    @Column(name = "client_version", length = 32)
    private String clientVersion;

    @Column(name = "meta_json", columnDefinition = "JSON")
    private String metaJson;
}
