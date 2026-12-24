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
    private String destination = "Самовывоз";
    private String stage = "NEW";

    String destination() { return destination; }
    void sendTo(String address) { destination = address; }
    String stage() { return stage; }

    // Движение заказа и факт оплаты независимы. Отмена допустима только до списания.
    void advance(String next) {
        boolean allowed = switch (next) {
            case "CANCELLED" -> status == PurchaseStatus.PENDING && stage.equals("NEW");
            case "READY" -> status == PurchaseStatus.PAID && stage.equals("NEW");
            case "COMPLETED" -> status == PurchaseStatus.PAID && stage.equals("READY");
            default -> false;
        };
        if (!allowed) throw ShopException.conflict("Этот переход статуса недоступен");
        stage = next;
    }

    String label() {
        return switch (stage) {
            case "CANCELLED" -> "Отменён";
            case "READY" -> destination.equals("Самовывоз") ? "Готов к выдаче" : "Передан курьеру";
            case "COMPLETED" -> "Получен";
            default -> status == PurchaseStatus.PAID ? "Оплачен" : "Ожидает оплаты";
        };
    }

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

