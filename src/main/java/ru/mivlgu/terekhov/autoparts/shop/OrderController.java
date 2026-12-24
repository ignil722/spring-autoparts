package ru.mivlgu.terekhov.autoparts.shop;

import java.security.Principal;
import org.springframework.http.*;
import java.io.IOException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Обрабатывает корзину, выбор адреса и учебную оплату от имени вошедшего покупателя. */
@Controller
class OrderController {
    private final AccountService accounts;
    private final CartService carts;
    private final OrderService orders;

    private final Receipt receipt;

    OrderController(AccountService accounts, CartService carts, OrderService orders, Receipt receipt) {
        this.receipt = receipt;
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

    @GetMapping("/orders/checkout")
    String checkoutForm(Principal principal, Model model) {
        var cart = carts.view(user(principal));
        if (cart.rows().isEmpty()) return "redirect:/cart";
        model.addAttribute("cart",cart);
        model.addAttribute("checkout",new Checkout("delivery","","","",false));
        return "checkout";
    }

    @PostMapping("/orders")
    String checkout(Principal principal, Model model, @RequestParam String method,
                    @RequestParam(defaultValue = "") String address,
                    @RequestParam(defaultValue = "") String house,
                    @RequestParam(defaultValue = "") String apartment,
                    @RequestParam(defaultValue = "false") boolean privateHouse) {
        // При самовывозе браузер не отправляет отключённые поля доставки.
        var checkout = new Checkout(method, address, house, apartment, privateHouse);
        try {
            return "redirect:/orders/" + orders.checkout(user(principal), checkout).id();
        } catch (ShopException error) {
            model.addAttribute("checkout", checkout);
            model.addAttribute("error",error.getMessage());
            model.addAttribute("cart",carts.view(user(principal)));
            return "checkout";
        }
    }

    @PostMapping("/orders/{id}/cancel")
    String cancel(Principal principal, @PathVariable long id) {
        orders.cancel(user(principal),id);
        return "redirect:/orders/" + id;
    }

    @GetMapping("/orders/{id}/receipt.pdf")
    ResponseEntity<byte[]> download(Principal principal, @PathVariable long id) throws IOException {
        var order = orders.detail(user(principal),id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=receipt-" + order.number() + ".pdf")
                .cacheControl(CacheControl.noStore()).body(receipt.build(order));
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
    String payment(Principal principal, @PathVariable long id, @ModelAttribute DemoCard card,
                   RedirectAttributes redirect) {
        String outcome;
        try {
            outcome = orders.pay(user(principal), id, card.verify()).outcome();
        } catch (ShopException error) {
            redirect.addFlashAttribute("feedback",error.getMessage());
            return "redirect:/orders/" + id;
        }
        if ("APPROVED".equals(outcome)) redirect.addFlashAttribute("downloadReceipt",true);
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

