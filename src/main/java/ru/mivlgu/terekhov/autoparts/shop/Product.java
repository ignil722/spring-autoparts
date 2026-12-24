package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Товар каталога и его текущий складской остаток. */
@Entity
@Table(name = "product")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long categoryId;
    private String sku;
    private String brand = "";

    String brand() { return brand; }

    void setBrand(String value) {
        brand = value == null ? "" : value.strip();
    }

    void restore() { active = true; }
    private String name;
    private String description;
    private String image;
    private BigDecimal price;
    private int stock;
    private boolean active;
    private Instant createdAt;

    protected Product() {
    }

    Product(Long categoryId, String sku, String name, String description, String image, BigDecimal price, int stock, boolean active, Instant createdAt) {
        this.categoryId = categoryId;
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.image = image;
        this.price = price;
        this.stock = stock;
        this.active = active;
        this.createdAt = createdAt;
    }

    Long id() {
        return id;
    }

    Long categoryId() {
        return categoryId;
    }

    String sku() {
        return sku;
    }

    String name() {
        return name;
    }

    String description() {
        return description;
    }

    String image() {
        return image;
    }

    BigDecimal price() {
        return price;
    }

    int stock() {
        return stock;
    }

    boolean active() {
        return active;
    }

    Instant createdAt() {
        return createdAt;
    }

    void update(Long categoryId, String sku, String name, String description, String image, BigDecimal price) {
        this.categoryId = categoryId;
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.image = image;
        this.price = price;
    }

    void changeStock(int balance) {
        stock = balance;
    }

    void archive() {
        active = false;
    }

}

