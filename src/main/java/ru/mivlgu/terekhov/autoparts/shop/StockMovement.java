package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;
import java.time.Instant;

/** Неизменяемая запись о складском движении товара. */
@Entity
@Table(name = "stock_movement")
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long productId;
    private Long orderId;
    private Instant occurredAt;
    private int delta;
    @Enumerated(EnumType.STRING)
    private MovementReason reason;

    protected StockMovement() {
    }

    StockMovement(Long productId, Long orderId, Instant occurredAt, int delta, MovementReason reason) {
        this.productId = productId;
        this.orderId = orderId;
        this.occurredAt = occurredAt;
        this.delta = delta;
        this.reason = reason;
    }

    Long id() {
        return id;
    }

    Long productId() {
        return productId;
    }

    Long orderId() {
        return orderId;
    }

    Instant occurredAt() {
        return occurredAt;
    }

    int delta() {
        return delta;
    }

    MovementReason reason() {
        return reason;
    }

}

