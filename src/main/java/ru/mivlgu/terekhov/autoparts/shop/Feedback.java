package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;
import java.time.Instant;

/** Вопрос не имеет оценки. Для отзыва хранится число звёзд, для ответа сотрудника предусмотрено поле reply. */
@Entity
class Feedback {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long productId;
    private Integer rating;
    private String body;
    private Instant postedAt;
    private String reply;
    private boolean published;

    protected Feedback() {}
    Feedback(long userId, long productId) {
        this.userId = userId;
        this.productId = productId;
    }

    void write(String body, Integer rating, Instant now) {
        this.body = body;
        this.rating = rating;
        postedAt = now;
        reply = null;
        published = true;
    }

    void moderate(String answer, boolean visible) {
        reply = answer;
        published = visible;
    }
}
