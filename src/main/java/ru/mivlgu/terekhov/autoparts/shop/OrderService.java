package ru.mivlgu.terekhov.autoparts.shop;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

/** Оформляет заказ по ценам каталога. На складе товар списывается только после подтверждения оплаты. */
@Service
@Transactional(readOnly = true)
class OrderService {
    private static final BigDecimal MAX_ORDER_TOTAL = new BigDecimal("9999999999999.99");
    private final PurchaseRepository orders;
    private final OrderLineRepository orderLines;
    private final CartLineRepository cartLines;
    private final ProductRepository products;
    private final StockMovementRepository stock;
    private final PaymentAttemptRepository payments;
    private final CartService cartService;
    private final AccountRepository accounts;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    OrderService(PurchaseRepository orders, OrderLineRepository orderLines, CartLineRepository cartLines,
                 ProductRepository products, StockMovementRepository stock, PaymentAttemptRepository payments,
                 CartService cartService, AccountRepository accounts, ApplicationEventPublisher events, Clock clock) {
        this.orders = orders;
        this.orderLines = orderLines;
        this.cartLines = cartLines;
        this.products = products;
        this.stock = stock;
        this.payments = payments;
        this.cartService = cartService;
        this.accounts = accounts;
        this.events = events;
        this.clock = clock;
    }

    List<PurchaseView> history(long userId) {
        return orders.findByUserIdOrderByIdDesc(userId).stream().map(this::view).toList();
    }

    PurchaseView detail(long userId, long id) {
        return view(orders.findByIdAndUserId(id, userId).orElseThrow(() -> ShopException.missing("Заказ не найден")));
    }

    @Transactional
    PurchaseView checkout(long userId) {
        return checkout(userId, Checkout.pickup());
    }

    @Transactional
    PurchaseView checkout(long userId, Checkout form) {
        // Сначала проверяем адрес. Ошибка не должна очистить корзину.
        String destination = form.destination();
        Cart cart = cartService.lock(userId);
        List<CartLine> lines = cartLines.findByCartIdOrderById(cart.id());
        if (lines.isEmpty()) {
            throw ShopException.conflict("Добавьте товары в корзину");
        }
        Map<Long, Product> available = lockedProducts(lines.stream().map(CartLine::productId).toList());
        if (lines.stream().anyMatch(line -> !available(available.get(line.productId()), line.quantity()))) {
            throw ShopException.conflict("Проверьте наличие товаров в корзине");
        }
        BigDecimal total = lines.stream().map(line -> subtotal(available.get(line.productId()).price(), line.quantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(MAX_ORDER_TOTAL) > 0) {
            throw ShopException.conflict("Сумма превышает лимит заказа. Разделите товары на несколько заказов.");
        }
        Purchase order = orders.save(new Purchase(userId, clock.instant(), null, PurchaseStatus.PENDING, total));
        order.sendTo(destination);
        for (CartLine line : lines) {
            Product p = available.get(line.productId());
            // Копия названия, артикула и цены останется в чеке после правки каталога.
            orderLines.save(new OrderLine(order.id(), p.id(), p.sku(), p.name(), p.price(), line.quantity()));
        }
        cartLines.deleteAll(lines);
        return view(order);
    }

    @Transactional
    PaymentView pay(long userId, long id, PaymentRequest request) {
        Purchase order = orders.lockOwned(id, userId).orElseThrow(() -> ShopException.missing("Заказ не найден"));
        if ("CANCELLED".equals(order.stage())) throw ShopException.conflict("Заказ уже отменён");
        // Повторный запрос возвращает прежний результат без второго списания.
        if (order.status() == PurchaseStatus.PAID) {
            return new PaymentView(PaymentOutcome.APPROVED.name(), view(order));
        }
        Instant time = clock.instant();
        PaymentOutcome outcome = "decline".equals(request.result()) ? PaymentOutcome.DECLINED : approve(order, time);
        payments.save(new PaymentAttempt(id, time, outcome));
        PurchaseView result = view(order);
        if (outcome == PaymentOutcome.APPROVED) {
            Account owner = accounts.findById(userId).orElseThrow();
            // Обработчик отправит письмо только после успешного завершения транзакции.
            events.publishEvent(new OrderPaid(owner.email(), result));
        }
        return new PaymentView(outcome.name(), result);
    }

    private PaymentOutcome approve(Purchase order, Instant time) {
        List<OrderLine> items = orderLines.findByOrderIdOrderById(order.id());
        Map<Long, Product> available = lockedProducts(items.stream().map(OrderLine::productId).toList());
        // До изменения первой позиции проверяем весь заказ под блокировками.
        if (items.stream().anyMatch(line -> !available(available.get(line.productId()), line.quantity()))) {
            return PaymentOutcome.UNAVAILABLE;
        }
        for (OrderLine line : items) {
            Product p = available.get(line.productId());
            p.changeStock(p.stock() - line.quantity());
            stock.save(new StockMovement(p.id(), order.id(), time, -line.quantity(), MovementReason.SALE));
        }
        order.markPaid(time);
        return PaymentOutcome.APPROVED;
    }

    @Transactional
    void cancel(long userId, long id) {
        orders.lockOwned(id, userId).orElseThrow(() -> ShopException.missing("Заказ не найден")).advance("CANCELLED");
    }

    @Transactional
    void advance(long id, String stage) {
        orders.lockOrder(id).orElseThrow(() -> ShopException.missing("Заказ не найден")).advance(stage);
    }

    List<PurchaseView> allOrders() {
        return orders.findAllByOrderByIdDesc().stream().map(this::view).toList();
    }

    private Map<Long, Product> lockedProducts(List<Long> ids) {
        return products.lockByIds(ids).stream().collect(Collectors.toMap(Product::id, Function.identity()));
    }

    private boolean available(Product product, int quantity) {
        return product != null && product.active() && product.stock() >= quantity;
    }

    private PurchaseView view(Purchase order) {
        List<PurchaseRow> items = orderLines.findByOrderIdOrderById(order.id()).stream()
                .map(line -> new PurchaseRow(line.sku(), line.name(), line.price(), line.quantity(),
                        subtotal(line.price(), line.quantity()))).toList();
        var operations = payments.findByOrderIdOrderByIdDesc(order.id());
        Long operation = operations.stream().filter(p -> p.outcome()==PaymentOutcome.APPROVED)
                .map(PaymentAttempt::id).findFirst().orElse(null);
        List<String> attempts = operations.stream()
                .map(p -> CatalogService.format(p.attemptedAt()) + " · " + switch (p.outcome()) {
                    case APPROVED -> "Оплата подтверждена";
                    case DECLINED -> "Демонстрационная оплата отклонена";
                    case UNAVAILABLE -> "Остаток изменился";
                }).toList();
        boolean paid = order.status() == PurchaseStatus.PAID;
        return new PurchaseView(order.id(), CatalogService.format(order.createdAt()), CatalogService.format(order.paidAt()),
                order.label(), paid, order.total(), items, attempts, order.destination(), order.stage(), operation);
    }

    private BigDecimal subtotal(BigDecimal price, int quantity) {
        return price.multiply(BigDecimal.valueOf(quantity));
    }

    record OrderPaid(String recipient, PurchaseView order) {
    }
}

