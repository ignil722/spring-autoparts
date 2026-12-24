package ru.mivlgu.terekhov.autoparts.shop;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Возвращает историю карточки и сумму изменений до заданной границы времени. */
interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    boolean existsByProductId(Long productId);

    @Query("""
            select m.productId, sum(m.delta) from StockMovement m
            where m.occurredAt < :until group by m.productId
            """)
    List<Object[]> balancesBefore(@Param("until") Instant until);

    List<StockMovement> findTop100ByProductIdOrderByOccurredAtDescIdDesc(Long productId);
}

