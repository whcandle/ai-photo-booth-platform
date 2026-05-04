package com.mg.platform.persistence.converter;

import com.mg.platform.common.enums.LegacyEnumMapper;
import com.mg.platform.domain.enums.MerchantSubscriptionStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class MerchantSubscriptionStatusConverter implements AttributeConverter<MerchantSubscriptionStatus, String> {
    @Override
    public String convertToDatabaseColumn(MerchantSubscriptionStatus attribute) {
        return LegacyEnumMapper.toCode(attribute);
    }

    @Override
    public MerchantSubscriptionStatus convertToEntityAttribute(String dbData) {
        return LegacyEnumMapper.fromCode(MerchantSubscriptionStatus.class, dbData);
    }
}

