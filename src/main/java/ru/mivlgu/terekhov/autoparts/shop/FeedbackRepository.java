package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Выбирает сообщения, средние оценки и предыдущий отзыв автора о выбранном товаре. */
interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    Optional<Feedback> findByUserIdAndProductIdAndRatingIsNotNull(Long userId, Long productId);

    @Query("""
        select new ru.mivlgu.terekhov.autoparts.shop.CommentView(
               f.id, p.id, p.name, a.fullName, f.body, f.rating, f.postedAt, f.reply, f.published)
        from Feedback f, Account a, Product p where a.id=f.userId and p.id=f.productId
        and (:productId is null or (p.id=:productId and f.published=true)) order by f.id desc
        """)
    List<CommentView> comments(Long productId);

    @Query("select f.productId, avg(f.rating) from Feedback f where f.published=true and f.rating is not null group by f.productId")
    List<Object[]> scores();
}
