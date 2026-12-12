package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.persistence.*;


/** Категория каталога. */
@Entity
@Table(name = "category")
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    protected Category() {
    }

    Category(String name) {
        this.name = name;
    }

    Long id() {
        return id;
    }

    String name() {
        return name;
    }

}

