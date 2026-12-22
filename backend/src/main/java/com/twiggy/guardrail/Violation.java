package com.twiggy.guardrail;

public record Violation(Type type, String detail) {

    public enum Type { DIET, ALLERGEN }

    public String code() {
        return type == Type.DIET ? "DIET_CONFLICT" : "ALLERGEN_CONFLICT";
    }
}
