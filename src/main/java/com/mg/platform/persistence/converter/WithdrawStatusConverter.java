package com.mg.platform.persistence.converter;

import com.mg.platform.common.enums.LegacyEnumMapper;
import com.mg.platform.domain.enums.WithdrawStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class WithdrawStatusConverter implements AttributeConverter<WithdrawStatus, String> {
    @Override
    public String convertToDatabaseColumn(WithdrawStatus attribute) {
        return LegacyEnumMapper.toCode(attribute);
    }

    @Override
    public WithdrawStatus convertToEntityAttribute(String dbData) {
        return LegacyEnumMapper.fromCode(WithdrawStatus.class, dbData);
    }
}

