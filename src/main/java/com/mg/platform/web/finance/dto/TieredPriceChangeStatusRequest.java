package com.mg.platform.web.finance.dto;

import lombok.Data;

@Data
public class TieredPriceChangeStatusRequest {
    private Long priceId;
    private String status;
}
