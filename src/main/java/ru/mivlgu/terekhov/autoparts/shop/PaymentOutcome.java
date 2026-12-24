package ru.mivlgu.terekhov.autoparts.shop;

/** Отличает отказ учебной карты от недоступности товара при повторной проверке склада. */
enum PaymentOutcome {
    APPROVED, DECLINED, UNAVAILABLE
}

