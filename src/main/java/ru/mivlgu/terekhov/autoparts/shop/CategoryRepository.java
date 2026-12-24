package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Возвращает справочник категорий и позволяет найти категорию при начальной загрузке каталога. */
interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByOrderByName();
    Optional<Category> findByName(String name);
}

