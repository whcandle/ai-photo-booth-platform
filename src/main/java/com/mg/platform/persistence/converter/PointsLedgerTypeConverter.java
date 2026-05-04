package com.mg.platform.persistence.converter;

import com.mg.platform.common.enums.LegacyEnumMapper;
import com.mg.platform.domain.enums.PointsLedgerType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class PointsLedgerTypeConverter implements AttributeConverter<PointsLedgerType, String> {
    @Override
    public String convertToDatabaseColumn(PointsLedgerType attribute) {
        return LegacyEnumMapper.toCode(attribute);
    }

    @Override
    public PointsLedgerType convertToEntityAttribute(String dbData) {
        return LegacyEnumMapper.fromCode(PointsLedgerType.class, dbData);
    }
}

