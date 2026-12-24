package ru.mivlgu.terekhov.autoparts.shop;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

/** Задаёт часы приложения, часовой пояс отчётов, локаль интерфейса и кодировщик паролей. */
@Configuration
@org.springframework.scheduling.annotation.EnableAsync
class ShopConfiguration {
    static final ZoneId REPORT_ZONE = ZoneId.of("Europe/Moscow");

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    LocaleResolver localeResolver() {
        return new FixedLocaleResolver(Locale.forLanguageTag("ru-RU"));
    }
}

