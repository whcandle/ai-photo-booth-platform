package com.mg.platform.persistence.converter;

import com.mg.platform.common.enums.LegacyEnumMapper;
import com.mg.platform.domain.enums.OrderStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class OrderStatusConverter implements AttributeConverter<OrderStatus, String> {
    @Override
    public String convertToDatabaseColumn(OrderStatus attribute) {
        return LegacyEnumMapper.toCode(attribute);
    }

    @Override
    public OrderStatus convertToEntityAttribute(String dbData) {
        return LegacyEnumMapper.fromCode(OrderStatus.class, dbData);
    }
}

