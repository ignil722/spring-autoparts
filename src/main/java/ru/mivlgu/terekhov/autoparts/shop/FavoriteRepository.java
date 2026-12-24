package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Находит отметку владельца и выбирает для избранного только действующие карточки. */
interface FavoriteRepository extends JpaRepository<Favorite, Long> {
    @Query("select f from Favorite f, Product p where f.productId=p.id and p.active=true and f.userId=:userId order by f.id desc")
    List<Favorite> active(long userId);
    Optional<Favorite> findByUserIdAndProductId(Long userId, Long productId);
}
