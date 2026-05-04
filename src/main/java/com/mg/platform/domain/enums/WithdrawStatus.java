package com.mg.platform.domain.enums;

import com.mg.platform.common.enums.LegacyCodeEnum;

/**
 * Legacy withdraw status mapping for migration:
 * 0=PENDING, 1=APPROVED, 2=REJECTED.
 */
public enum WithdrawStatus implements LegacyCodeEnum {
    PENDING("0"),
    APPROVED("1"),
    REJECTED("2");

    private final String code;

    WithdrawStatus(String code) {
        this.code = code;
    }

    @Override
    public String getCode() {
        return code;
    }
}

