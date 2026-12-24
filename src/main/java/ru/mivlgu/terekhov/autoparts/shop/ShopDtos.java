package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

/** Формы и представления магазина. Эти типы отделены от сущностей БД. */
public final class ShopDtos {
    private ShopDtos() {
    }

    /** Поля регистрации покупателя. */
    public record Registration(@NotBlank @Size(max = 100) String fullName,
                               @NotBlank @Email @Size(max = 254) String email,
                               @NotBlank @Size(min = 8, max = 72) String password) {
    }

    /** Поля создания и редактирования карточки товара. */
    public record ProductForm(@NotNull @Positive Long categoryId,
                              @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{2,40}") String sku,
                              @NotBlank @Size(max = 120) String name,
                              @NotBlank @Size(max = 1600) String description,
                              @NotBlank @Pattern(regexp = "[a-z0-9_-]+[.](png|jpg|webp)") @Size(max = 80) String image,
                              @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
                              @Size(max = 70) String brand) {
        /** Карточка без указанного производителя. */
        public ProductForm(Long categoryId, String sku, String name, String description, String image, BigDecimal price) {
            this(categoryId, sku, name, description, image, price, "");
        }
    }

    /** Количество единиц, которое требуется установить в корзине. */
    public record Quantity(@NotNull @Min(0) @Max(99) Integer quantity) {
    }

    /** Складское изменение с положительным или отрицательным знаком. */
    public record StockChange(@NotNull @Min(-100000) @Max(100000) Integer delta) {
    }

    /** Запрос на демонстрационную оплату. */
    public record PaymentRequest(@NotBlank @Pattern(regexp = "approve|decline") String result) {
    }

    /** Публичная карточка товара. */
    public record ProductView(long id, long categoryId, String category, String sku, String name,
                              String description, String image, BigDecimal price, int stock, boolean active, String brand) {
        /** Карточка без указанного производителя. */
        public ProductView(long id, long categoryId, String category, String sku, String name, String description,
                           String image, BigDecimal price, int stock, boolean active) {
            this(id, categoryId, category, sku, name, description, image, price, stock, active, "");
        }
    }

    /** Категория для каталога и формы администратора. */
    public record CategoryView(long id, String name) {
    }

    /** Снимок строки корзины. */
    public record CartRow(ProductView product, int quantity, BigDecimal subtotal) {
    }

    /** Строки и сумма корзины. */
    public record CartView(List<CartRow> rows, BigDecimal total) {
    }

    /** Снимок позиции заказа на момент оформления. */
    public record PurchaseRow(String sku, String name, BigDecimal price, int quantity, BigDecimal subtotal) {
    }

    /** Данные заказа для владельца. */
    public record PurchaseView(long id, String created, String paid, String status, boolean settled,
                               BigDecimal total, List<PurchaseRow> rows, List<String> attempts,
                               String destination, String stage, Long operation) {
        /** Отображаемый номер заказа. */
        public String number() { return "AP-%06d".formatted(id); }
        /** Разрешена оплата и отмена только для нового неоплаченного заказа. */
        public boolean payable() { return !settled && stage.equals("NEW"); }
    }

    /** Результат оплаты и состояние заказа после обработки. */
    public record PaymentView(String outcome, PurchaseView order) {
    }

    /** Запись складского журнала. */
    public record MovementView(String time, Integer delta, String reason, Long orderId) {
    }
}

