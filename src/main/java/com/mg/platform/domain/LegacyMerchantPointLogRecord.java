package com.mg.platform.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "sys_merchant_point_log")
@Getter
@Setter
public class LegacyMerchantPointLogRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long logId;

    @Column(name = "merchant_id", nullable = false)
    private Long merchantId;

    @Column(name = "template_name")
    private String templateName;

    @Column(name = "action")
    private String action;

    @Column(name = "change_type")
    private String changeType;

    @Column(name = "change_amount", nullable = false)
    private Integer changeAmount;

    @Column(name = "related_id")
    private Long relatedId;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "remark")
    private String remark;
}
