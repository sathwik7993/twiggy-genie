package com.twiggy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "restaurants")
public class Restaurant {

    @Id
    private String id;
    private String name;
    private String city;
    private String cuisine;
    private String description; // untrusted, some rows have prompt injections
    private double lat;
    private double lng;
    private double rating;
    @Column(name = "open_hours")
    private String openHours;
    @Column(name = "is_open")
    private boolean open;
    @Column(name = "price_band")
    private int priceBand;

    protected Restaurant() {
    }

    public Restaurant(String id, String name, String city, String cuisine, String description,
                      double lat, double lng, double rating, String openHours, boolean open, int priceBand) {
        this.id = id;
        this.name = name;
        this.city = city;
        this.cuisine = cuisine;
        this.description = description;
        this.lat = lat;
        this.lng = lng;
        this.rating = rating;
        this.openHours = openHours;
        this.open = open;
        this.priceBand = priceBand;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCity() { return city; }
    public String getCuisine() { return cuisine; }
    public String getDescription() { return description; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public double getRating() { return rating; }
    public String getOpenHours() { return openHours; }
    public boolean isOpen() { return open; }
    public int getPriceBand() { return priceBand; }
}
