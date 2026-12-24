package ru.mivlgu.terekhov.autoparts.shop;

import java.security.Principal;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import static ru.mivlgu.terekhov.autoparts.shop.ShopDtos.*;

/** Готовит витрину, карточку товара и формы учётной записи для шаблонов Thymeleaf. */
@Controller
class StorefrontController {
    private final CatalogService catalog;
    private final AccountService accounts;

    private final OrderLineRepository lines;
    private final CommunityService community;

    StorefrontController(CatalogService catalog, AccountService accounts, OrderLineRepository lines, CommunityService community) {
        this.lines = lines;
        this.community = community;
        this.catalog = catalog;
        this.accounts = accounts;
    }

    @GetMapping({"/", "/wishlist"})
    String catalog(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long category,
                   @RequestParam(defaultValue = "") String brand, @RequestParam(defaultValue = "popular") String sort,
                   @RequestParam(required = false) BigDecimal min, @RequestParam(required = false) BigDecimal max,
                   @RequestParam(defaultValue = "1") int page, Model model, jakarta.servlet.http.HttpServletRequest request) {
        boolean wishlist = request.getServletPath().equals("/wishlist");
        if ((min != null && min.signum()<0) || (max != null && max.signum()<0) ||
                (min != null && max != null && min.compareTo(max)>0)) {
            throw new ShopException(HttpStatus.BAD_REQUEST, "Проверьте диапазон цен");
        }
        var sold = new HashMap<Long,Long>();
        lines.popularity().forEach(row -> sold.put((Long)row[0], (Long)row[1]));
        Comparator<ProductView> order = switch (sort) {
            case "low" -> Comparator.comparing(ProductView::price);
            case "high" -> Comparator.comparing(ProductView::price).reversed();
            case "new" -> Comparator.comparingLong(ProductView::id).reversed();
            default -> Comparator.<ProductView>comparingLong(p -> sold.getOrDefault(p.id(),0L)).reversed()
                    .thenComparingLong(ProductView::id);
        };
        var favorites = (List<?>) model.getAttribute("saved");
        var items = catalog.browse(q, category, false).stream()
                .filter(p -> !wishlist || favorites != null && favorites.contains(p.id()))
                .filter(p -> brand.isBlank() || p.brand().equalsIgnoreCase(brand))
                .filter(p -> min == null || p.price().compareTo(min)>=0)
                .filter(p -> max == null || p.price().compareTo(max)<=0)
                .sorted(order).toList();
        int pages = Math.max(1,(items.size()+11)/12);
        int current = Math.max(1,Math.min(pages,page));
        model.addAttribute("products", items.subList((current-1)*12, Math.min(items.size(),current*12)));
        model.addAttribute("count",items.size());
        model.addAttribute("pages",pages);
        model.addAttribute("page",current);
        model.addAttribute("wishlist",wishlist);
        model.addAttribute("sort",sort);
        model.addAttribute("brand",brand);
        model.addAttribute("brands",catalog.browse(null,null,false).stream().map(ProductView::brand)
                .filter(b -> !b.isBlank()).distinct().sorted().toList());
        model.addAttribute("min",min);
        model.addAttribute("max",max);
        model.addAttribute("sold",sold);
        model.addAttribute("scores",community.scores());
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("q", q);
        model.addAttribute("selected", category);
        return "catalog";
    }

    @GetMapping("/catalog/item/{id}")
    String product(@PathVariable long id, Model model) {
        ProductView item = catalog.detail(id, false);
        model.addAttribute("product", item);
        model.addAttribute("comments", community.comments(id));
        model.addAttribute("related", catalog.browse("",item.categoryId(),false).stream()
                .filter(p -> p.id()!=id).limit(4).toList());
        model.addAttribute("scores",community.scores());
        return "product";
    }

    @GetMapping("/catalog/{sku}")
    String existingCard(@PathVariable String sku, Model model) {
        return product(catalog.bySku(sku).id(), model);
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

