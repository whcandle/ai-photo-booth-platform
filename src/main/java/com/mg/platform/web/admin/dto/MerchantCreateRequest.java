package com.mg.platform.web.admin.dto;

import lombok.Data;

@Data
public class MerchantCreateRequest {
    /** 必填 */
    private String name;
    /** 可选；不传则后端生成唯一 code */
    private String code;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String country;
    /** 默认 Asia/Shanghai */
    private String timezone;
    /** 默认 ACTIVE */
    private String status;
    private String currency;
    private java.math.BigDecimal commissionRate;
}
