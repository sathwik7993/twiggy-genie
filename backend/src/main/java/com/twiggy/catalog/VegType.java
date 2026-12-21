package com.twiggy.catalog;

public enum VegType {
    VEG, EGG, NONVEG;

    // db and json use lowercase: veg, egg, nonveg
    public String code() {
        return name().toLowerCase();
    }

    public static VegType fromCode(String code) {
        return valueOf(code.trim().toUpperCase());
    }
}
