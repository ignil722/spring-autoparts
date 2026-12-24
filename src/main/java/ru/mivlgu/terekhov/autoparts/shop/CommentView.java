package ru.mivlgu.terekhov.autoparts.shop;

import java.time.Instant;

/** Данные отзыва или вопроса для витрины и панели ответов. */
public record CommentView(long id, long productId, String name, String author, String body,
                          Integer rating, Instant posted, String reply, boolean published) {
    /** @return время публикации по Москве */
    public String date() { return CatalogService.format(posted); }
}
