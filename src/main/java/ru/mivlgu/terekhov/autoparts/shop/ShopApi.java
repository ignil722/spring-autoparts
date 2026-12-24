package ru.mivlgu.terekhov.autoparts.shop;

import java.net.URI;
import java.security.Principal;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

/** Принимает запросы к каталогу и заказам. Идентификатор покупателя выводится из сеанса. */
@RestController
@RequestMapping("/api/v1")
class ShopApi {
    private final CatalogService catalog;
    private final AccountService accounts;
    private final OrderService orders;

    ShopApi(CatalogService catalog, AccountService accounts, OrderService orders) {
        this.catalog = catalog;
        this.accounts = accounts;
        this.orders = orders;
    }

    @GetMapping("/products")
    List<ProductView> catalog(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long category) {
        return catalog.browse(q, category, false);
    }

    @GetMapping("/products/{id}")
    ProductView product(@PathVariable long id) {
        return catalog.detail(id, false);
    }

    @GetMapping("/csrf")
    CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @GetMapping("/orders")
    List<PurchaseView> orders(Principal principal) {
        return orders.history(user(principal));
    }

    @PostMapping("/orders")
    ResponseEntity<PurchaseView> create(Principal principal, @RequestBody(required = false) Checkout checkout) {
        var order = orders.checkout(user(principal), checkout == null ? Checkout.pickup() : checkout);
        return ResponseEntity.created(URI.create("/api/v1/orders/" + order.id())).body(order);
    }

    @GetMapping("/orders/{id}")
    PurchaseView order(Principal principal, @PathVariable long id) {
        return orders.detail(user(principal), id);
    }

    @PostMapping("/orders/{id}/payment")
    ResponseEntity<PaymentView> pay(Principal principal, @PathVariable long id,
                                    @Valid @RequestBody PaymentRequest request) {
        var outcome = orders.pay(user(principal), id, request);
        return "UNAVAILABLE".equals(outcome.outcome()) ? ResponseEntity.status(409).body(outcome)
                : ResponseEntity.ok(outcome);
    }

    private long user(Principal principal) {
        return accounts.byEmail(principal.getName()).id();
    }
}

