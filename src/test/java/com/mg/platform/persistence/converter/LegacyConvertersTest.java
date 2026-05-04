package com.mg.platform.persistence.converter;

import com.mg.platform.domain.enums.MerchantSubscriptionStatus;
import com.mg.platform.domain.enums.PointsLedgerType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LegacyConvertersTest {

    private final MerchantSubscriptionStatusConverter subscriptionStatusConverter = new MerchantSubscriptionStatusConverter();
    private final PointsLedgerTypeConverter pointsLedgerTypeConverter = new PointsLedgerTypeConverter();

    @Test
    void shouldConvertSubscriptionStatusBidirectionally() {
        assertEquals("ACTIVE", subscriptionStatusConverter.convertToDatabaseColumn(MerchantSubscriptionStatus.ACTIVE));
        assertEquals(MerchantSubscriptionStatus.CANCELED, subscriptionStatusConverter.convertToEntityAttribute("CANCELED"));
    }

    @Test
    void shouldConvertPointsLedgerTypeBidirectionally() {
        assertEquals("ADJUST", pointsLedgerTypeConverter.convertToDatabaseColumn(PointsLedgerType.ADJUST));
        assertEquals(PointsLedgerType.CONSUME_IMAGE, pointsLedgerTypeConverter.convertToEntityAttribute("CONSUME_IMAGE"));
    }

    @Test
    void shouldRejectUnknownLegacyCode() {
        assertThrows(IllegalArgumentException.class,
                () -> subscriptionStatusConverter.convertToEntityAttribute("INVALID"));
        assertThrows(IllegalArgumentException.class,
                () -> pointsLedgerTypeConverter.convertToEntityAttribute("UNKNOWN"));
    }
}

