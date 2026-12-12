package ru.mivlgu.terekhov.autoparts.shop;

import java.security.Principal;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class OrderController {
    private final AccountService accounts;
    private final CartService carts;
    private final OrderService orders;

    OrderController(AccountService accounts, CartService carts, OrderService orders) {
        this.accounts = accounts;
        this.carts = carts;
        this.orders = orders;
    }

    @GetMapping("/cart")
    String cart(Principal principal, Model model) {
        model.addAttribute("cart", carts.view(user(principal)));
        return "cart";
    }

    @PostMapping("/cart/add/{id}")
    String add(Principal principal, @PathVariable long id) {
        carts.change(user(principal), id, 1, true);
        return "redirect:/cart";
    }

    @PostMapping("/cart/update/{id}")
    String update(Principal principal, @PathVariable long id, @Valid @ModelAttribute ShopDtos.Quantity quantity) {
        carts.change(user(principal), id, quantity.quantity(), false);
        return "redirect:/cart";
    }

    @PostMapping("/orders")
    String checkout(Principal principal) {
        return "redirect:/orders/" + orders.checkout(user(principal)).id();
    }

    @GetMapping("/orders")
    String orders(Principal principal, Model model) {
        model.addAttribute("orders", orders.history(user(principal)));
        return "orders";
    }

    @GetMapping("/orders/{id}")
    String order(Principal principal, @PathVariable long id, Model model) {
        model.addAttribute("purchase", orders.detail(user(principal), id));
        return "order";
    }

    @PostMapping("/orders/{id}/payment")
    String payment(Principal principal, @PathVariable long id, @Valid @ModelAttribute ShopDtos.PaymentRequest request,
                   RedirectAttributes redirect) {
        String outcome = orders.pay(user(principal), id, request).outcome();
        redirect.addFlashAttribute("feedback", switch (outcome) {
            case "APPROVED" -> "Оплата подтверждена";
            case "DECLINED" -> "Демонстрационная оплата отклонена. Можно повторить попытку.";
            default -> "Остаток изменился. Товаров для оплаты недостаточно.";
        });
        return "redirect:/orders/" + id;
    }

    private long user(Principal principal) {
        return accounts.byEmail(principal.getName()).id();
    }
}

