package ru.mivlgu.terekhov.autoparts.shop;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Создаёт пользователя и его корзину в одной транзакции. При входе возвращает Spring Security хеш и роль. */
@Service
class AccountService implements UserDetailsService {
    private final AccountRepository accounts;
    private final CartRepository carts;
    private final PasswordEncoder passwords;

    AccountService(AccountRepository accounts, CartRepository carts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.carts = carts;
        this.passwords = passwords;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        Account account = accounts.findByEmail(normalize(email))
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));
        return User.withUsername(account.email()).password(account.passwordHash())
                .roles(account.role().name()).build();
    }

    @Transactional
    void register(ShopDtos.Registration form) {
        create(form.fullName(), form.email(), form.password(), Role.CUSTOMER);
    }

    @Transactional
    Account create(String name, String email, String password, Role role) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Пароль должен занимать не более 72 байт");
        }
        Account account;
        try {
            account = accounts.saveAndFlush(new Account(normalize(email), name.strip(), passwords.encode(password), role));
        } catch (DataIntegrityViolationException e) {
            throw ShopException.conflict("Этот адрес электронной почты уже зарегистрирован");
        }
        if (role == Role.CUSTOMER) {
            carts.save(new Cart(account.id()));
        }
        return account;
    }

    Account byEmail(String email) {
        return accounts.findByEmail(normalize(email))
                .orElseThrow(() -> ShopException.missing("Пользователь не найден"));
    }

    private String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}

