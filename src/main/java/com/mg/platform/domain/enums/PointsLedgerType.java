package com.mg.platform.domain.enums;

import com.mg.platform.common.enums.LegacyCodeEnum;

public enum PointsLedgerType implements LegacyCodeEnum {
    CREDIT_GRANT("CREDIT_GRANT"),
    CREDIT_PURCHASE("CREDIT_PURCHASE"),
    CONSUME_IMAGE("CONSUME_IMAGE"),
    CONSUME_VIDEO("CONSUME_VIDEO"),
    ADJUST("ADJUST");

    private final String code;

    PointsLedgerType(String code) {
        this.code = code;
    }

    @Override
    public String getCode() {
        return code;
    }
}

