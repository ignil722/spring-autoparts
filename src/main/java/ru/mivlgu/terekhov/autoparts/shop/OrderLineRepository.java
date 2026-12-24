package ru.mivlgu.terekhov.autoparts.shop;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Читает состав покупки и группирует оплаченные позиции по товару за заданный период. */
interface OrderLineRepository extends JpaRepository<OrderLine, Long> {
    List<OrderLine> findByOrderIdOrderById(Long orderId);

    @Query("select l.productId, sum(l.quantity) from OrderLine l, Purchase p where p.id=l.orderId and p.paidAt is not null group by l.productId")
    List<Object[]> popularity();

    @Query("""
            select l.productId, sum(l.quantity), sum(l.price * l.quantity)
            from OrderLine l, Purchase p
            where l.orderId = p.id and p.paidAt >= :from and p.paidAt < :until
            group by l.productId
            """)
    List<Object[]> sales(@Param("from") Instant from, @Param("until") Instant until);
}

