package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Читает позиции конкретной корзины и находит прежнюю строку при повторном выборе товара. */
interface CartLineRepository extends JpaRepository<CartLine, Long> {
    List<CartLine> findByCartIdOrderById(Long cartId);
}

