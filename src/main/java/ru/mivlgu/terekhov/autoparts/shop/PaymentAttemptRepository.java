package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {
    List<PaymentAttempt> findByOrderIdOrderByIdDesc(Long orderId);
}

