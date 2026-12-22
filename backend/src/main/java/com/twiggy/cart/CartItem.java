package com.twiggy.cart;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "cart_items")
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    @JoinColumn(name = "cart_id")
    private Cart cart;
    @Column(name = "dish_id")
    private String dishId;
    private int quantity;

    protected CartItem() {}

    CartItem(Cart cart, String dishId, int quantity) {
        this.cart = cart;
        this.dishId = dishId;
        this.quantity = quantity;
    }

    void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public String getDishId() { return dishId; }
    public int getQuantity() { return quantity; }
}
