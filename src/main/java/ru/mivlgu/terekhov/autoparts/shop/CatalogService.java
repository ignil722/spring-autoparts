package ru.mivlgu.terekhov.autoparts.shop;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

/** Отбирает карточки для витрины и согласует ручные изменения остатка с журналом склада. */
@Service
@Transactional(readOnly = true)
class CatalogService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(ShopConfiguration.REPORT_ZONE);
    static final Set<String> PHOTOS = Set.of("placeholder.png", "brm-p06072.png", "den-4704.png",
            "den-ik20.png", "var-a7-70.png", "cas-15b2f3.png", "bos-sus310.png",
            "bos-bd1808.png", "man-c35154.png", "bos-p3274.png", "ngk-3199.png", "bil-24186742.png",
            "bos-0221604.png", "brm-l04010.png");
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final StockMovementRepository stock;
    private final Clock clock;

    CatalogService(ProductRepository products, CategoryRepository categories, StockMovementRepository stock, Clock clock) {
        this.products = products;
        this.categories = categories;
        this.stock = stock;
        this.clock = clock;
    }

    List<CategoryView> categories() {
        return categories.findAllByOrderByName().stream().map(c -> new CategoryView(c.id(), c.name())).toList();
    }

    List<ProductView> browse(String query, Long categoryId, boolean all) {
        String filter = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        List<Product> source = all ? products.findAllByOrderByName() : products.findByActiveTrueOrderByName();
        Map<Long, String> labels = categoryNames();
        return source.stream()
                .filter(p -> categoryId == null || p.categoryId().equals(categoryId))
                .filter(p -> p.name().toLowerCase(Locale.ROOT).contains(filter) || p.sku().toLowerCase(Locale.ROOT).contains(filter)
                        || p.brand().toLowerCase(Locale.ROOT).contains(filter))
                .map(p -> view(p, labels)).toList();
    }

    ProductView detail(long id, boolean all) {
        Product item = product(id);
        if (!all && !item.active()) {
            throw ShopException.missing("Товар не найден");
        }
        return view(item, categoryNames());
    }

    ProductView bySku(String sku) {
        Product item = products.findBySku(sku.toUpperCase(Locale.ROOT)).filter(Product::active)
                .orElseThrow(() -> ShopException.missing("Товар не найден"));
        return view(item, categoryNames());
    }

    @Transactional
    long create(ProductForm form) {
        verifyCategory(form.categoryId());
        verifyPhoto(form.image());
        Product p = new Product(form.categoryId(), sku(form), form.name().strip(), form.description().strip(),
                form.image(), form.price(), 0, true, clock.instant());
        p.setBrand(form.brand());
        return save(p).id();
    }

    @Transactional
    void edit(long id, ProductForm form) {
        verifyCategory(form.categoryId());
        verifyPhoto(form.image());
        Product p = lock(id);
        if (!p.active()) {
            throw ShopException.conflict("Товар в архиве");
        }
        p.update(form.categoryId(), sku(form), form.name().strip(), form.description().strip(), form.image(), form.price());
        if (form.brand() != null) p.setBrand(form.brand());
        save(p);
    }

    @Transactional
    void restore(long id) { lock(id).restore(); }

    @Transactional
    void addCategory(String name) {
        String label = name.strip();
        if (label.isEmpty() || label.length() > 80) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Введите название категории до 80 символов");
        }
        if (categories.findAll().stream().anyMatch(c -> c.name().equalsIgnoreCase(label))) {
            throw ShopException.conflict("Такая категория уже есть");
        }
        categories.save(new Category(label));
    }

    @Transactional
    void archive(long id) {
        lock(id).archive();
    }

    @Transactional
    void adjust(long id, int delta) {
        if (delta == 0) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Укажите ненулевое изменение остатка");
        }
        Product p = lock(id);
        long balance = (long) p.stock() + delta;
        if (balance < 0 || balance > Integer.MAX_VALUE) {
            throw ShopException.conflict("Недопустимый остаток на складе");
        }
        p.changeStock((int) balance);
        // У первой записи нет предыдущего движения. Для следующих изменений нужна корректировка.
        MovementReason reason = stock.existsByProductId(id) ? MovementReason.CORRECTION : MovementReason.INITIAL;
        stock.save(new StockMovement(id, null, clock.instant(), delta, reason));
    }

    List<MovementView> movements(long id) {
        product(id);
        return stock.findTop100ByProductIdOrderByOccurredAtDescIdDesc(id).stream()
                .map(m -> new MovementView(format(m.occurredAt()), m.delta(), m.reason().name(), m.orderId())).toList();
    }

    Product product(long id) {
        return products.findById(id).orElseThrow(() -> ShopException.missing("Товар не найден"));
    }

    ProductView view(Product p, Map<Long, String> labels) {
        return new ProductView(p.id(), p.categoryId(), labels.get(p.categoryId()), p.sku(), p.name(), p.description(),
                p.image(), p.price(), p.stock(), p.active(), p.brand());
    }

    Map<Long, String> categoryNames() {
        Map<Long, String> labels = new HashMap<>();
        categories.findAll().forEach(c -> labels.put(c.id(), c.name()));
        return labels;
    }

    static String format(Instant time) {
        return time == null ? null : DATE.format(time);
    }

    private Product lock(long id) {
        return products.lockByIds(List.of(id)).stream().findFirst()
                .orElseThrow(() -> ShopException.missing("Товар не найден"));
    }

    private void verifyCategory(Long id) {
        if (!categories.existsById(id)) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Выберите категорию из списка");
        }
    }

    private void verifyPhoto(String image) {
        if (!PHOTOS.contains(image)) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Выберите фотографию из списка");
        }
    }

    private String sku(ProductForm form) {
        return form.sku().toUpperCase(Locale.ROOT);
    }

    private Product save(Product product) {
        try {
            return products.saveAndFlush(product);
        } catch (DataIntegrityViolationException e) {
            throw ShopException.conflict("Товар с этим артикулом уже существует");
        }
    }
}

