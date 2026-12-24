package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Читает каталог для витрины и фиксирует порядок захвата блокировок при покупке нескольких товаров. */
interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findAllByOrderByName();
    List<Product> findByActiveTrueOrderByName();
    Optional<Product> findBySku(String sku);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id in :ids order by p.id")
    List<Product> lockByIds(@Param("ids") Collection<Long> ids);
}

