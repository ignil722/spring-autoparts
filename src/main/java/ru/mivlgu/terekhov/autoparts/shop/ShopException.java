package ru.mivlgu.terekhov.autoparts.shop;

import org.springframework.http.HttpStatus;

/** Передаёт статус HTTP и объяснение отказа общему обработчику ошибок. */
final class ShopException extends RuntimeException {
    private final HttpStatus status;

    ShopException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    HttpStatus status() {
        return status;
    }

    static ShopException missing(String message) {
        return new ShopException(HttpStatus.NOT_FOUND, message);
    }

    static ShopException conflict(String message) {
        return new ShopException(HttpStatus.CONFLICT, message);
    }
}

