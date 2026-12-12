package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface CartLineRepository extends JpaRepository<CartLine, Long> {
    List<CartLine> findByCartIdOrderById(Long cartId);
}

