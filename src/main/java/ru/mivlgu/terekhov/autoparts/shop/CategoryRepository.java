package ru.mivlgu.terekhov.autoparts.shop;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByOrderByName();
    Optional<Category> findByName(String name);
}

