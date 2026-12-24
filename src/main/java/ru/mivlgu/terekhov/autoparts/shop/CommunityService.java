package ru.mivlgu.terekhov.autoparts.shop;

import java.time.Clock;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ведёт избранное, различает вопросы и отзывы, сохраняет ответ сотрудника и признак публикации. */
@Service
@Transactional(readOnly = true)
class CommunityService {
    private final FavoriteRepository favorites;
    private final FeedbackRepository messages;
    private final CartService carts;
    private final CatalogService catalog;
    private final Clock clock;

    CommunityService(FavoriteRepository favorites, FeedbackRepository messages, CartService carts,
                     CatalogService catalog, Clock clock) {
        this.favorites = favorites;
        this.messages = messages;
        this.carts = carts;
        this.catalog = catalog;
        this.clock = clock;
    }

    List<Long> saved(long owner) {
        return favorites.active(owner).stream().map(Favorite::productId).toList();
    }

    @Transactional
    boolean toggle(long owner, long item) {
        // Блокировка корзины сериализует повторные нажатия одного покупателя.
        carts.lock(owner);
        catalog.detail(item, false);
        var existing = favorites.findByUserIdAndProductId(owner, item);
        if (existing.isPresent()) favorites.delete(existing.get());
        else favorites.save(new Favorite(owner, item));
        return existing.isEmpty();
    }

    List<CommentView> comments(Long product) { return messages.comments(product); }

    Map<Long,String> scores() {
        var result = new HashMap<Long,String>();
        messages.scores().forEach(r -> result.put((Long) r[0], String.format(Locale.forLanguageTag("ru"), "%.1f", r[1])));
        return result;
    }

    @Transactional
    void write(long owner, long item, Integer rating, String body) {
        carts.lock(owner);
        catalog.detail(item, false);
        if (body.isBlank() || body.length() > 1000 || (rating != null && (rating < 1 || rating > 5))) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Введите текст до 1000 символов и оценку от 1 до 5");
        }
        // Одна оценка на пару покупатель–товар. Вопросы не ограничены этим правилом.
        Feedback entry = rating == null ? new Feedback(owner,item)
                : messages.findByUserIdAndProductIdAndRatingIsNotNull(owner,item)
                        .orElseGet(() -> new Feedback(owner,item));
        entry.write(body.strip(), rating, clock.instant());
        messages.save(entry);
    }

    @Transactional
    void answer(long id, String reply, boolean visible) {
        if (reply.length() > 1000) throw new ShopException(HttpStatus.BAD_REQUEST, "Ответ длиннее 1000 символов");
        messages.findById(id).orElseThrow(() -> ShopException.missing("Сообщение не найдено"))
                .moderate(reply.strip(), visible);
    }
}
