package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Читает попытки от последней к первой для истории оплаты и получения номера операции. */
interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {
    List<PaymentAttempt> findByOrderIdOrderByIdDesc(Long orderId);
}

