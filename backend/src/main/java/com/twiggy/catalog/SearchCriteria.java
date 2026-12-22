package com.twiggy.catalog;

// All filters are optional. City always comes from the user's profile.
public record SearchCriteria(String query, String cuisine, Integer maxPrice, Double minRating,
                             Integer maxEtaMinutes, Integer minSpice, Integer maxSpice,
                             boolean includeClosed, String sortBy, Integer limit) {

    public static SearchCriteria any() {
        return new SearchCriteria(null, null, null, null, null, null, null, false, null, null);
    }
}
