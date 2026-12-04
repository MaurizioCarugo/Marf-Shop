package it.maurizioc.marf.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.WishlistService;

@Controller
@RequestMapping("/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;
    private final AuthenticatedUserService authenticatedUserService;

    public WishlistController(WishlistService wishlistService, AuthenticatedUserService authenticatedUserService) {
        this.wishlistService = wishlistService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping
    public String wishlist(Principal principal, Model model) {
        Long userId = authenticatedUserService.requireUserId(principal);
        model.addAttribute("items", wishlistService.getWishlist(userId));
        return "wishlist/index";
    }

    @PostMapping("/{productId}")
    public String addProduct(
            @PathVariable Long productId,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Long userId = authenticatedUserService.requireUserId(principal);
        wishlistService.addProduct(userId, productId);
        redirectAttributes.addFlashAttribute("wishlistUpdated", true);
        return "redirect:/wishlist";
    }

    @PostMapping("/{productId}/remove")
    public String removeProduct(
            @PathVariable Long productId,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Long userId = authenticatedUserService.requireUserId(principal);
        wishlistService.removeProduct(userId, productId);
        redirectAttributes.addFlashAttribute("wishlistUpdated", true);
        return "redirect:/wishlist";
    }
}
