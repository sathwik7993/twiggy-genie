package com.twiggy.user;

public enum Diet {
    VEG, EGGETARIAN, JAIN, NONVEG;

    public String code() {
        return name().toLowerCase();
    }

    // accepts "veg", "Veg", "non-veg", "non veg", "vegetarian"
    public static Diet fromCode(String code) {
        if (code == null) throw new IllegalArgumentException("diet is required");
        String c = code.trim().toLowerCase().replace("-", "").replace(" ", "");
        return switch (c) {
            case "veg", "vegetarian" -> VEG;
            case "eggetarian", "egg" -> EGGETARIAN;
            case "jain" -> JAIN;
            case "nonveg", "nonvegetarian" -> NONVEG;
            default -> throw new IllegalArgumentException("unknown diet: " + code);
        };
    }
}
