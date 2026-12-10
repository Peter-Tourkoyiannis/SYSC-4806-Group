package com.SYSC4806.MiniShopifyApp.model;

import jakarta.persistence.*;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "saved_carts")
public class SavedCart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ElementCollection
    @CollectionTable(
            name = "saved_cart_items",
            joinColumns = @JoinColumn(name = "cart_id")
    )
    @MapKeyColumn(name = "product_id")
    @Column(name = "quantity", nullable = false)
    private Map<Long, Integer> items = new HashMap<>();

    protected SavedCart() {
    }

    public SavedCart(User user) {
        this.user = user;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Map<Long, Integer> getItems() {
        return Map.copyOf(items);
    }

    public void replaceItems(Map<Long, Integer> newItems) {
        items.clear();
        items.putAll(newItems);
    }
}