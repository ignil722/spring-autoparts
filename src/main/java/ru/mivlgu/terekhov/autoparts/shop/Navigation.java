package ru.mivlgu.terekhov.autoparts.shop;

import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/** Добавляет общие параметры шапки магазина в модель перед отображением HTML. */
@ControllerAdvice(assignableTypes = {StorefrontController.class, CommunityController.class, OrderController.class, AdminController.class})
class Navigation {
    private final AccountService users;
    private final CommunityService community;
    private final CartService cart;

    Navigation(AccountService users, CommunityService community, CartService cart) {
        this.users = users;
        this.community = community;
        this.cart = cart;
    }

    @ModelAttribute
    void navigation(Principal principal, Model model, HttpServletRequest request) {
        model.addAttribute("currentPath", request.getRequestURI());
        if (principal == null) return;
        Account user = users.byEmail(principal.getName());
        model.addAttribute("userName", user.fullName());
        if (user.role() == Role.CUSTOMER) {
            model.addAttribute("saved", community.saved(user.id()));
            model.addAttribute("cartCount", cart.count(user.id()));
        }
    }
}
