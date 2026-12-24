package ru.mivlgu.terekhov.autoparts.shop;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

/** Пересчитывает сумму по текущим ценам и проверяет количество до записи строки корзины. */
@Service
@Transactional(readOnly = true)
class CartService {
    private final CartRepository carts;
    private final CartLineRepository lines;
    private final CatalogService catalog;

    CartService(CartRepository carts, CartLineRepository lines, CatalogService catalog) {
        this.carts = carts;
        this.lines = lines;
        this.catalog = catalog;
    }

    int count(long userId) {
        return carts.findByUserId(userId).map(cart -> lines.findByCartIdOrderById(cart.id()).stream()
                .mapToInt(CartLine::quantity).sum()).orElse(0);
    }

    CartView view(long userId) {
        Cart cart = carts.findByUserId(userId).orElseThrow(() -> ShopException.missing("Корзина не найдена"));
        Map<Long, String> labels = catalog.categoryNames();
        List<CartRow> rows = lines.findByCartIdOrderById(cart.id()).stream().map(line -> {
            Product product = catalog.product(line.productId());
            return new CartRow(catalog.view(product, labels), line.quantity(),
                    product.price().multiply(BigDecimal.valueOf(line.quantity())));
        }).toList();
        return new CartView(rows, rows.stream().map(CartRow::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Transactional
    void change(long userId, long productId, int quantity, boolean add) {
        Cart cart = lock(userId);
        CartLine existing = lines.findByCartIdOrderById(cart.id()).stream()
                .filter(row -> row.productId().equals(productId)).findFirst().orElse(null);
        int target = add && existing != null ? existing.quantity() + quantity : quantity;
        // Нулевое количество означает удаление строки. В БД допустимы количества от 1 до 99.
        if (target == 0) {
            if (existing != null) {
                lines.delete(existing);
            }
            return;
        }
        Product product = catalog.product(productId);
        if (!product.active() || target > 99 || product.stock() < target) {
            throw ShopException.conflict("Запрошенное количество товара недоступно");
        }
        if (existing == null) {
            lines.save(new CartLine(cart.id(), productId, target));
        } else {
            existing.changeQuantity(target);
        }
    }

    Cart lock(long userId) {
        return carts.lockByUserId(userId).orElseThrow(() -> ShopException.missing("Корзина не найдена"));
    }
}

