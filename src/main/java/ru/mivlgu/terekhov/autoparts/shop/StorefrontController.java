package ru.mivlgu.terekhov.autoparts.shop;

import java.security.Principal;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

@Controller
class StorefrontController {
    private final CatalogService catalog;
    private final AccountService accounts;

    StorefrontController(CatalogService catalog, AccountService accounts) {
        this.catalog = catalog;
        this.accounts = accounts;
    }

    @GetMapping("/")
    String catalog(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long category, Model model) {
        model.addAttribute("products", catalog.browse(q, category, false));
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("q", q);
        model.addAttribute("selected", category);
        return "catalog";
    }

    @GetMapping("/catalog/item/{id}")
    String product(@PathVariable long id, Model model) {
        model.addAttribute("product", catalog.detail(id, false));
        return "product";
    }

    @GetMapping("/catalog/{sku}")
    String existingCard(@PathVariable String sku, Model model) {
        model.addAttribute("product", catalog.bySku(sku));
        return "product";
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/register")
    String register(Principal principal, Model model) {
        if (principal != null) {
            return "redirect:/";
        }
        model.addAttribute("registration", new Registration("", "", ""));
        return "register";
    }

    @PostMapping("/register")
    String save(@Valid @ModelAttribute Registration registration, BindingResult errors, Principal principal) {
        if (principal != null) {
            return "redirect:/";
        }
        if (errors.hasErrors()) {
            return "register";
        }
        try {
            accounts.register(registration);
        } catch (ShopException error) {
            errors.reject("registration", error.getMessage());
            return "register";
        }
        return "redirect:/login?registered";
    }
}

