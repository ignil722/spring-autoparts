package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;


/** Товар и количество в корзине. */
@Entity
@Table(name = "cart_line")
public class CartLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long cartId;
    private Long productId;
    private int quantity;

    protected CartLine() {
    }

    CartLine(Long cartId, Long productId, int quantity) {
        this.cartId = cartId;
        this.productId = productId;
        this.quantity = quantity;
    }

    Long id() {
        return id;
    }

    Long cartId() {
        return cartId;
    }

    Long productId() {
        return productId;
    }

    int quantity() {
        return quantity;
    }

    void changeQuantity(int quantity) {
        this.quantity = quantity;
    }

}

