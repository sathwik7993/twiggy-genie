package com.twiggy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Entity
@Table(name = "dishes")
public class Dish {

    @Id
    private String id;
    @Column(name = "restaurant_id")
    private String restaurantId;
    private String name;
    @Column(name = "veg_type")
    private VegType vegType;
    @Column(name = "jain_friendly")
    private boolean jainFriendly;
    @Column(name = "spice_level")
    private int spiceLevel;
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    private List<String> allergens;
    private int price;
    @Column(name = "prep_minutes")
    private int prepMinutes;
    private double rating;

    protected Dish() {
    }

    public Dish(String id, String restaurantId, String name, VegType vegType, boolean jainFriendly,
                int spiceLevel, List<String> allergens, int price, int prepMinutes, double rating) {
        this.id = id;
        this.restaurantId = restaurantId;
        this.name = name;
        this.vegType = vegType;
        this.jainFriendly = jainFriendly;
        this.spiceLevel = spiceLevel;
        this.allergens = List.copyOf(allergens);
        this.price = price;
        this.prepMinutes = prepMinutes;
        this.rating = rating;
    }

    public String getId() { return id; }
    public String getRestaurantId() { return restaurantId; }
    public String getName() { return name; }
    public VegType getVegType() { return vegType; }
    public boolean isJainFriendly() { return jainFriendly; }
    public int getSpiceLevel() { return spiceLevel; }
    public List<String> getAllergens() { return allergens; }
    public int getPrice() { return price; }
    public int getPrepMinutes() { return prepMinutes; }
    public double getRating() { return rating; }
}
