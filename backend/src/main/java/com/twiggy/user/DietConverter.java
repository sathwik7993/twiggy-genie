package com.twiggy.user;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class DietConverter implements AttributeConverter<Diet, String> {

    @Override
    public String convertToDatabaseColumn(Diet diet) {
        return diet == null ? null : diet.code();
    }

    @Override
    public Diet convertToEntityAttribute(String code) {
        return code == null ? null : Diet.fromCode(code);
    }
}
