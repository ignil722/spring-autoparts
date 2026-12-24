package ru.mivlgu.terekhov.autoparts.shop;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Ищет учётную запись по нормализованной почте для входа и проверки владельца. */
interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByEmail(String email);
}

