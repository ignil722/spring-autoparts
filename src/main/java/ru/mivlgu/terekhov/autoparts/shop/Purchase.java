package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;
import java.time.Instant;
import java.math.BigDecimal;

/** Заказ покупателя и состояние его оплаты. */
@Entity
@Table(name = "shop_order")
public class Purchase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Instant createdAt;
    private Instant paidAt;
    @Enumerated(EnumType.STRING)
    private PurchaseStatus status;
    private BigDecimal total;

    protected Purchase() {
    }

    Purchase(Long userId, Instant createdAt, Instant paidAt, PurchaseStatus status, BigDecimal total) {
        this.userId = userId;
        this.createdAt = createdAt;
        this.paidAt = paidAt;
        this.status = status;
        this.total = total;
    }

    Long id() {
        return id;
    }

    Long userId() {
        return userId;
    }

    Instant createdAt() {
        return createdAt;
    }

    Instant paidAt() {
        return paidAt;
    }

    PurchaseStatus status() {
        return status;
    }

    BigDecimal total() {
        return total;
    }

    void markPaid(Instant time) {
        status = PurchaseStatus.PAID;
        paidAt = time;
    }

}

