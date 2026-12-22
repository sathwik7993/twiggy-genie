package com.twiggy.catalog;

import com.twiggy.user.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/restaurants")
public class CatalogController {

    private final CatalogService catalog;
    private final UserService users;

    public CatalogController(CatalogService catalog, UserService users) {
        this.catalog = catalog;
        this.users = users;
    }

    @GetMapping
    public List<RestaurantView> search(@AuthenticationPrincipal Long userId,
                                       @RequestParam(required = false) String query,
                                       @RequestParam(required = false) String cuisine,
                                       @RequestParam(name = "max_price", required = false) Integer maxPrice,
                                       @RequestParam(name = "min_rating", required = false) Double minRating,
                                       @RequestParam(name = "max_eta_minutes", required = false) Integer maxEta,
                                       @RequestParam(name = "min_spice", required = false) Integer minSpice,
                                       @RequestParam(name = "max_spice", required = false) Integer maxSpice,
                                       @RequestParam(name = "include_closed", defaultValue = "false") boolean includeClosed,
                                       @RequestParam(name = "sort_by", required = false) String sortBy,
                                       @RequestParam(required = false) Integer limit) {
        var criteria = new SearchCriteria(query, cuisine, maxPrice, minRating, maxEta, minSpice, maxSpice,
                includeClosed, sortBy, limit);
        return catalog.search(users.get(userId), criteria);
    }

    @GetMapping("/{id}/menu")
    public RestaurantView menu(@AuthenticationPrincipal Long userId, @PathVariable String id) {
        return catalog.menu(users.get(userId), id);
    }
}
