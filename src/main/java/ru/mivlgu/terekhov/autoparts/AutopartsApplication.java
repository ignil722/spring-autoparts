package ru.mivlgu.terekhov.autoparts;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Точка запуска интернет-магазина автозапчастей. */
@SpringBootApplication
public class AutopartsApplication {
    /**
     * Запускает приложение Spring Boot.
     * @param args аргументы командной строки
     */
    public static void main(String[] args) throws java.io.IOException {
        SpringApplication.run(AutopartsApplication.class, PortableDemo.prepare(args));
    }
}

