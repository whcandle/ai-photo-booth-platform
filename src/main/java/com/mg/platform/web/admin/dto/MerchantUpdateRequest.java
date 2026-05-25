package com.mg.platform.web.admin.dto;

import lombok.Data;

@Data
public class MerchantUpdateRequest {
    private String name;
    private String code;
    private String status;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String country;
    private String timezone;
    private String currency;
    private java.math.BigDecimal commissionRate;
}
