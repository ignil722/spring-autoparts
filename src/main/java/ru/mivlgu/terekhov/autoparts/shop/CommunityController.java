package ru.mivlgu.terekhov.autoparts.shop;

import java.security.Principal;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/** Связывает действия покупателя с избранным и сообщениями, а ответ сотрудника передаёт на модерацию. */
@Controller
class CommunityController {
    private final AccountService users;
    private final CommunityService community;
    private final CartService cart;

    CommunityController(AccountService users, CommunityService community, CartService cart) {
        this.users = users;
        this.community = community;
        this.cart = cart;
    }

    @PostMapping("/wishlist/{id}")
    org.springframework.http.ResponseEntity<?> toggle(Principal principal, @PathVariable long id,
                  @RequestHeader(value="X-Shop", defaultValue="") String origin) {
        long user = users.byEmail(principal.getName()).id();
        boolean selected = community.toggle(user, id);
        if ("inline".equals(origin)) {
            return org.springframework.http.ResponseEntity.ok(Map.of("saved",selected,"count",community.saved(user).size()));
        }
        return org.springframework.http.ResponseEntity.status(303).location(java.net.URI.create("/wishlist")).build();
    }

    @PostMapping("/cart/quick/{id}")
    @ResponseBody
    Map<String,Integer> quick(Principal principal, @PathVariable long id) {
        long user = users.byEmail(principal.getName()).id();
        cart.change(user, id, 1, true);
        return Map.of("count", cart.count(user));
    }

    @PostMapping("/feedback/{id}")
    String post(Principal principal, @PathVariable long id, @RequestParam(required=false) Integer rating,
                @RequestParam String body) {
        community.write(users.byEmail(principal.getName()).id(), id, rating, body);
        return "redirect:/catalog/item/" + id + "#comments";
    }

    @GetMapping("/admin/feedback")
    String inbox(Model model) {
        model.addAttribute("comments", community.comments(null));
        return "feedback";
    }

    @PostMapping("/admin/feedback/{id}")
    String reply(@PathVariable long id, @RequestParam String reply,
                 @RequestParam(defaultValue="false") boolean published) {
        community.answer(id, reply, published);
        return "redirect:/admin/feedback";
    }
}
