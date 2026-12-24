package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;

/** Хранит одну отметку покупателя на товаре. Повторение пары запрещено схемой H2. */
@Entity
class Favorite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long productId;

    protected Favorite() {}
    Favorite(long userId, long productId) {
        this.userId = userId;
        this.productId = productId;
    }
    Long productId() { return productId; }
}
