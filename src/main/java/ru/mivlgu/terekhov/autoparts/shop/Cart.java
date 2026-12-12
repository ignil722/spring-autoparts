package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;


/** Сохранённая корзина пользователя. */
@Entity
@Table(name = "cart")
public class Cart {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;

    protected Cart() {
    }

    Cart(Long userId) {
        this.userId = userId;
    }

    Long id() {
        return id;
    }

    Long userId() {
        return userId;
    }

}

