package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;
import java.time.Instant;

/** Результат попытки демонстрационной оплаты. */
@Entity
@Table(name = "payment_attempt")
public class PaymentAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private Instant attemptedAt;
    @Enumerated(EnumType.STRING)
    private PaymentOutcome outcome;

    protected PaymentAttempt() {
    }

    PaymentAttempt(Long orderId, Instant attemptedAt, PaymentOutcome outcome) {
        this.orderId = orderId;
        this.attemptedAt = attemptedAt;
        this.outcome = outcome;
    }

    Long id() {
        return id;
    }

    Long orderId() {
        return orderId;
    }

    Instant attemptedAt() {
        return attemptedAt;
    }

    PaymentOutcome outcome() {
        return outcome;
    }

}

