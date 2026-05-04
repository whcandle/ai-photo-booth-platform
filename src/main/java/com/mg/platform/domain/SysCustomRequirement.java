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
@Table(name = "sys_custom_requirement")
@Getter
@Setter
public class SysCustomRequirement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "req_id")
    private Long reqId;

    @Column(name = "merchant_id", nullable = false)
    private Long merchantId;

    @Column(name = "req_type", nullable = false, length = 64)
    private String reqType;

    @Column(name = "req_desc", nullable = false, columnDefinition = "TEXT")
    private String reqDesc;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "del_flag", nullable = false, columnDefinition = "char(1)")
    private String delFlag;

    @Column(name = "create_by", length = 64)
    private String createBy;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "update_by", length = 64)
    private String updateBy;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @Column(name = "remark", length = 255)
    private String remark;
}
