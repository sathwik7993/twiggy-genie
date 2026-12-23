package com.twiggy.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// name and price are copied at order time, so later menu changes do not rewrite history
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    @JoinColumn(name = "order_id")
    private Order order;
    @Column(name = "dish_id")
    private String dishId;
    private String name;
    @Column(name = "unit_price")
    private int unitPrice;
    private int quantity;

    protected OrderItem() {}

    OrderItem(Order order, String dishId, String name, int unitPrice, int quantity) {
        this.order = order;
        this.dishId = dishId;
        this.name = name;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public String getDishId() { return dishId; }
    public String getName() { return name; }
    public int getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
}
