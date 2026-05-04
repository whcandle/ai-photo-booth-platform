package com.mg.platform.domain.enums;

import com.mg.platform.common.enums.LegacyCodeEnum;

public enum MerchantSubscriptionStatus implements LegacyCodeEnum {
    ACTIVE("ACTIVE"),
    CANCELED("CANCELED"),
    EXPIRED("EXPIRED"),
    TRIALING("TRIALING");

    private final String code;

    MerchantSubscriptionStatus(String code) {
        this.code = code;
    }

    @Override
    public String getCode() {
        return code;
    }
}

