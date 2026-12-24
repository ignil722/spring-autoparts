package ru.mivlgu.terekhov.autoparts.shop;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class DemoData implements CommandLineRunner {
    private final AccountRepository accounts;
    private final AccountService users;
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final StockMovementRepository stock;
    private final PurchaseRepository orders;
    private final OrderLineRepository lines;
    private final PaymentAttemptRepository payments;
    private final Clock clock;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final boolean demo;
    private final String administrator;
    private final String password;

    DemoData(AccountRepository accounts, AccountService users, ProductRepository products, CategoryRepository categories,
             StockMovementRepository stock, PurchaseRepository orders, OrderLineRepository lines,
             PaymentAttemptRepository payments, org.springframework.jdbc.core.JdbcTemplate jdbc, Clock clock, @Value("${shop.demo}") boolean demo,
             @Value("${shop.administrator.email}") String administrator,
             @Value("${shop.administrator.password}") String password) {
        this.accounts = accounts;
        this.users = users;
        this.products = products;
        this.categories = categories;
        this.stock = stock;
        this.orders = orders;
        this.lines = lines;
        this.payments = payments;
        this.clock = clock;
        this.jdbc = jdbc;
        this.demo = demo;
        this.administrator = administrator;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!administrator.isBlank() && !password.isBlank()) {
            account("Администратор", administrator, password, Role.ADMIN);
        }
        // Учебные записи и пароль создаются только при явном включении демонстрационного режима.
        if (demo) {
            account("Администратор", "admin@autoparts.test", "DemoAdmin!17", Role.ADMIN);
            Account buyer = account("Терехов Сергей", "buyer@autoparts.test", "DemoBuyer!17", Role.CUSTOMER);
            if (products.count() == 0) {
                fixtures(buyer);
            }
            expandCatalog();
        }
        if (categories.count() == 0) {
            categories.saveAll(List.of(new Category("Автозапчасти"), new Category("Автотовары")));
        }
    }

    private Account account(String name, String email, String pass, Role role) {
        String normalized = email.strip().toLowerCase(java.util.Locale.ROOT);
        return accounts.findByEmail(normalized).orElseGet(() -> users.create(name, normalized, pass, role));
    }

    private void fixtures(Account buyer) {
        Category brakes = category("Тормозная система");
        Category ignition = category("Зажигание");
        Category electrical = category("Электрика");
        Category accessories = category("Автотовары");
        Product pads = item(brakes, "BRM-P06072", "Тормозные колодки Brembo P 06 072",
                "Комплект дисковых тормозных колодок. Сверяйте артикул с каталогом автомобиля.", "brm-p06072.png", "6840.00", 18);
        Product plugs = item(ignition, "DEN-4704", "Свечи зажигания Denso Iridium TT",
                "Четыре свечи зажигания. Совместимость определяют по спецификации двигателя.", "den-4704.png", "3820.00", 14);
        item(electrical, "VAR-A7-70", "Аккумулятор VARTA Silver Dynamic AGM",
                "Аккумулятор AGM. Перед установкой проверьте размер корпуса и полярность.", "var-a7-70.png", "21990.00", 6);
        item(accessories, "CAS-15B2F3", "Моторное масло Castrol EDGE",
                "Синтетическое масло для обслуживания двигателя.", "cas-15b2f3.png", "3590.00", 26);
        item(ignition, "DEN-IK20", "Свеча зажигания Denso Iridium Power IK20",
                "Свеча зажигания для подходящих бензиновых двигателей.", "den-ik20.png", "1150.00", 9);
        previousSale(buyer, pads, 2, 12);
        previousSale(buyer, plugs, 3, 5);
    }

    // Однократное расширение учебного каталога. Повторный запуск сохраняет правки оператора.
    private void expandCatalog() {
        if (jdbc.queryForObject("select count(*) from demo_version where code='catalog-32'", Integer.class) != 0) return;
        var file = new org.springframework.core.io.ClassPathResource("demo-catalog.tsv");
        try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                file.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
            for (String line : reader.lines().toList()) {
                String[] row = line.split("\\t");
                Product p = products.findBySku(row[0]).orElse(null);
                if (p == null) {
                    var c = category(row[2]);
                    p = products.save(new Product(c.id(), row[0], row[1], row[7], row[6],
                            new BigDecimal(row[4]), Integer.parseInt(row[5]), true, clock.instant()));
                    stock.save(new StockMovement(p.id(), null, p.createdAt(), p.stock(), MovementReason.INITIAL));
                }
                // В исходном демонаборе артикул и фотография рычагов по ошибке подписаны как щётка.
                // Исправляем только неизменённое описание образца, сохраняя цену, остаток и историю.
                if (p.sku().equals("BOS-SUS310") && p.brand().isBlank()
                        && p.name().equals("Щётка стеклоочистителя Bosch")
                        && p.image().equals(row[6])
                        && p.description().equals("Сменная щётка для очистки ветрового стекла. Подбирайте по размеру.")) {
                    p.update(category(row[2]).id(), p.sku(), row[1], row[7], p.image(), p.price());
                }
                if (p.brand().isBlank()) p.setBrand(row[3]);
            }
            jdbc.update("insert into demo_version(code) values ('catalog-32')");
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException("Не удалось прочитать каталог", ex);
        }
    }

    private Category category(String name) {
        return categories.findByName(name).orElseGet(() -> categories.save(new Category(name)));
    }

    private Product item(Category category, String sku, String name, String description, String image, String cost, int amount) {
        var time = clock.instant().minus(35, ChronoUnit.DAYS);
        Product item = products.save(new Product(category.id(), sku, name, description, image,
                new BigDecimal(cost), amount, true, time));
        stock.save(new StockMovement(item.id(), null, time, amount, MovementReason.INITIAL));
        return item;
    }

    private void previousSale(Account buyer, Product item, int count, int daysAgo) {
        var time = clock.instant().minus(daysAgo, ChronoUnit.DAYS);
        var order = orders.save(new Purchase(buyer.id(), time, time, PurchaseStatus.PAID,
                item.price().multiply(BigDecimal.valueOf(count))));
        lines.save(new OrderLine(order.id(), item.id(), item.sku(), item.name(), item.price(), count));
        payments.save(new PaymentAttempt(order.id(), time, PaymentOutcome.APPROVED));
        stock.save(new StockMovement(item.id(), order.id(), time, -count, MovementReason.SALE));
        item.changeStock(item.stock() - count);
    }
}

