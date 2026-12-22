package com.twiggy.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String email;
    @Column(name = "password_hash")
    private String passwordHash;
    private String name;
    private Diet diet;
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    private List<String> allergens;
    private String city;
    private String address;
    private double lat;
    private double lng;
    @Column(name = "default_budget")
    private Integer defaultBudget;
    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected User() {}

    public User(String email, String passwordHash, String name) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
    }

    // allergens must already be normalised (see Allergens.normalise)
    public void updateProfile(Diet diet, List<String> allergens, String city, String address,
                              double lat, double lng, Integer defaultBudget) {
        this.diet = diet;
        this.allergens = List.copyOf(allergens);
        this.city = city;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
        this.defaultBudget = defaultBudget;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getName() { return name; }
    public Diet getDiet() { return diet; }
    public List<String> getAllergens() { return allergens; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public Integer getDefaultBudget() { return defaultBudget; }
    public Instant getCreatedAt() { return createdAt; }
}
