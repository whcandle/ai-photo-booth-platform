package com.mg.platform.common.enums;

import com.mg.platform.domain.enums.MerchantSubscriptionStatus;
import com.mg.platform.domain.enums.OrderStatus;
import com.mg.platform.domain.enums.WithdrawStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LegacyEnumMapperTest {

    @Test
    void shouldMapByCodeAndName() {
        assertEquals(MerchantSubscriptionStatus.ACTIVE,
                LegacyEnumMapper.fromCode(MerchantSubscriptionStatus.class, "ACTIVE"));
        assertEquals(MerchantSubscriptionStatus.TRIALING,
                LegacyEnumMapper.fromNameOrCode(MerchantSubscriptionStatus.class, "trialing"));
        assertEquals(OrderStatus.PAID,
                LegacyEnumMapper.fromCode(OrderStatus.class, "1"));
        assertEquals(WithdrawStatus.REJECTED,
                LegacyEnumMapper.fromNameOrCode(WithdrawStatus.class, "2"));
    }

    @Test
    void shouldMapToLegacyCode() {
        assertEquals("ACTIVE", LegacyEnumMapper.toCode(MerchantSubscriptionStatus.ACTIVE));
        assertEquals("0", LegacyEnumMapper.toCode(OrderStatus.PENDING));
        assertEquals("2", LegacyEnumMapper.toCode(WithdrawStatus.REJECTED));
    }

    @Test
    void shouldThrowForUnknownValues() {
        assertThrows(IllegalArgumentException.class,
                () -> LegacyEnumMapper.fromCode(MerchantSubscriptionStatus.class, "UNKNOWN"));
        assertThrows(IllegalArgumentException.class,
                () -> LegacyEnumMapper.fromNameOrCode(OrderStatus.class, "PAID_OK"));
    }
}

