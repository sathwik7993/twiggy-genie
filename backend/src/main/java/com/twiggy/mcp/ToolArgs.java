package com.twiggy.mcp;

import com.twiggy.common.ApiException;

import java.util.Map;

// Reads tool arguments with type checks. LLMs sometimes send "2" instead of 2, so numbers
// given as strings are accepted; anything else that does not fit is INVALID_ARGUMENT.
final class ToolArgs {

    private final Map<String, Object> raw;

    ToolArgs(Map<String, Object> raw) {
        this.raw = raw == null ? Map.of() : raw;
    }

    String string(String name) {
        Object v = raw.get(name);
        if (v == null) return null;
        if (v instanceof String s) return s.isBlank() ? null : s.trim();
        if (v instanceof Number n) return n.toString();
        throw invalid(name, "a string");
    }

    String requiredString(String name) {
        String v = string(name);
        if (v == null) throw ApiException.badRequest("INVALID_ARGUMENT", name + " is required");
        return v;
    }

    Integer integer(String name) {
        Object v = raw.get(name);
        if (v == null) return null;
        if (v instanceof Number || v instanceof String) {
            try {
                return new java.math.BigDecimal(v.toString().trim()).intValueExact();
            } catch (NumberFormatException | ArithmeticException e) {
                throw invalid(name, "a whole number in range");
            }
        }
        throw invalid(name, "a whole number");
    }

    Double number(String name) {
        Object v = raw.get(name);
        if (v == null) return null;
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                throw invalid(name, "a number");
            }
        }
        throw invalid(name, "a number");
    }

    boolean bool(String name) {
        Object v = raw.get(name);
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        if (v instanceof String s && (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false"))) return Boolean.parseBoolean(s);
        throw invalid(name, "true or false");
    }

    private static ApiException invalid(String name, String expected) {
        return ApiException.badRequest("INVALID_ARGUMENT", name + " must be " + expected);
    }
}
