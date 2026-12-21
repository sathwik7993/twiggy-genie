package com.twiggy.catalog;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class VegTypeConverter implements AttributeConverter<VegType, String> {

    @Override
    public String convertToDatabaseColumn(VegType value) {
        return value == null ? null : value.code();
    }

    @Override
    public VegType convertToEntityAttribute(String code) {
        return code == null ? null : VegType.fromCode(code);
    }
}
