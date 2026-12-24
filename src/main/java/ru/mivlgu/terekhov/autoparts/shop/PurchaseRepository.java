package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Ограничивает запросы покупателя его заказами. Сотрудник получает отдельное представление всех заказов. */
interface PurchaseRepository extends JpaRepository<Purchase, Long> {
    List<Purchase> findByUserIdOrderByIdDesc(Long userId);
    Optional<Purchase> findByIdAndUserId(Long id, Long userId);

    List<Purchase> findAllByOrderByIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Purchase p where p.id = :id")
    Optional<Purchase> lockOrder(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Purchase p where p.id = :id and p.userId = :userId")
    Optional<Purchase> lockOwned(@Param("id") Long id, @Param("userId") Long userId);
}

