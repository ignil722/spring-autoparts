package ru.mivlgu.terekhov.autoparts.shop;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Агрегирует оплаченные позиции и восстанавливает остаток из журнала на конец выбранных суток. */
@Service
@Transactional(readOnly = true)
class ReportService {
    private final ProductRepository products;
    private final OrderLineRepository orders;
    private final StockMovementRepository stock;
    private final Clock clock;

    ReportService(ProductRepository products, OrderLineRepository orders, StockMovementRepository stock, Clock clock) {
        this.products = products;
        this.orders = orders;
        this.stock = stock;
        this.clock = clock;
    }

    Filters filters(LocalDate from, LocalDate to, LocalDate asOf) {
        LocalDate today = LocalDate.now(clock.withZone(ShopConfiguration.REPORT_ZONE));
        return new Filters(from == null ? today.minusDays(30) : from, to == null ? today : to,
                asOf == null ? today : asOf);
    }

    Report report(Filters f) {
        validate(f);
        Instant start = start(f.from());
        // Правая граница не входит в интервал. Полночь относится к следующим суткам.
        Instant end = start(f.to().plusDays(1));
        Instant balanceEnd = start(f.asOf().plusDays(1));
        Map<Long, SalesCount> sold = new HashMap<>();
        orders.sales(start, end).forEach(row -> sold.put((Long) row[0],
                new SalesCount(((Number) row[1]).longValue(), (BigDecimal) row[2])));
        Map<Long, Long> balances = new HashMap<>();
        stock.balancesBefore(balanceEnd).forEach(row -> balances.put((Long) row[0], ((Number) row[1]).longValue()));

        List<Product> catalog = products.findAllByOrderByName();
        List<Row> sales = catalog.stream().filter(p -> sold.containsKey(p.id()))
                .map(p -> saleRow(p, sold)).sorted(byQuantity(true)).toList();
        // Для прошлой даты важен момент создания карточки, а не её текущая видимость.
        List<Row> historical = catalog.stream().filter(p -> p.createdAt().isBefore(balanceEnd))
                .map(p -> row(p, balances.getOrDefault(p.id(), 0L), null)).toList();
        List<Row> most = sales.stream().limit(10).toList();
        // Начинаем с каталога, чтобы учесть и товары без оплаченных продаж.
        List<Row> least = catalog.stream().filter(Product::active).map(p -> saleRow(p, sold))
                .sorted(byQuantity(false)).limit(10).toList();
        return new Report(f, List.of(
                new Table("Продажи", sales, true),
                new Table("Остатки", historical, false),
                new Table("Наибольший спрос", most, true),
                new Table("Наименьший спрос", least, true)));
    }

    private Row saleRow(Product p, Map<Long, SalesCount> sold) {
        SalesCount total = sold.getOrDefault(p.id(), new SalesCount(0, BigDecimal.ZERO));
        return row(p, total.quantity(), total.amount());
    }

    private Row row(Product p, long quantity, BigDecimal amount) {
        return new Row(p.sku(), p.name(), quantity, amount, !p.active());
    }

    private Comparator<Row> byQuantity(boolean decreasing) {
        Comparator<Row> quantity = Comparator.comparingLong(Row::quantity);
        return (decreasing ? quantity.reversed() : quantity).thenComparing(Row::sku);
    }

    private Instant start(LocalDate day) {
        return day.atStartOfDay(ShopConfiguration.REPORT_ZONE).toInstant();
    }

    private void validate(Filters f) {
        LocalDate min = LocalDate.of(1900, 1, 1);
        LocalDate max = LocalDate.of(9999, 12, 30);
        if (f.from().isAfter(f.to()) || f.from().isBefore(min) || f.to().isAfter(max)
                || f.asOf().isBefore(min) || f.asOf().isAfter(max)) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Проверьте границы периода и дату остатка");
        }
    }

    record Filters(LocalDate from, LocalDate to, LocalDate asOf) {
    }
    record Row(String sku, String name, long quantity, BigDecimal amount, boolean archived) {
    }
    record Table(String title, List<Row> rows, boolean showAmount) {
    }
    record Report(Filters filters, List<Table> tables) {
    }
    private record SalesCount(long quantity, BigDecimal amount) {
    }
}

