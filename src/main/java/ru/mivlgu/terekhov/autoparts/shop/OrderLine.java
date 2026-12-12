package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** Зафиксированные при заказе данные товара. */
@Entity
@Table(name = "order_line")
public class OrderLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private Long productId;
    private String sku;
    private String name;
    private BigDecimal price;
    private int quantity;

    protected OrderLine() {
    }

    OrderLine(Long orderId, Long productId, String sku, String name, BigDecimal price, int quantity) {
        this.orderId = orderId;
        this.productId = productId;
        this.sku = sku;
        this.name = name;
        this.price = price;
        this.quantity = quantity;
    }

    Long id() {
        return id;
    }

    Long orderId() {
        return orderId;
    }

    Long productId() {
        return productId;
    }

    String sku() {
        return sku;
    }

    String name() {
        return name;
    }

    BigDecimal price() {
        return price;
    }

    int quantity() {
        return quantity;
    }

}

