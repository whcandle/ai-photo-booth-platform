package com.mg.platform.domain.enums;

import com.mg.platform.common.enums.LegacyCodeEnum;

/**
 * Legacy order status mapping for migration:
 * 0=PENDING, 1=PAID, 4=CLOSED.
 */
public enum OrderStatus implements LegacyCodeEnum {
    PENDING("0"),
    PAID("1"),
    CLOSED("4");

    private final String code;

    OrderStatus(String code) {
        this.code = code;
    }

    @Override
    public String getCode() {
        return code;
    }
}

