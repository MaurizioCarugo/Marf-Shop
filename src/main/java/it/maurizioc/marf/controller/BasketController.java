package it.maurizioc.marf.controller;

import java.security.Principal;

import jakarta.validation.constraints.Min;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.BasketService;

@Controller
@Validated
@RequestMapping("/basket")
public class BasketController {

    private final BasketService basketService;
    private final AuthenticatedUserService authenticatedUserService;

    public BasketController(BasketService basketService, AuthenticatedUserService authenticatedUserService) {
        this.basketService = basketService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping
    public String basket(Principal principal, Model model) {
        Long userId = authenticatedUserService.requireUserId(principal);
        model.addAttribute("items", basketService.getBasket(userId));
        return "basket/index";
    }

    @PostMapping("/{productId}")
    public String addProduct(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "1") @Min(1) int quantity,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Long userId = authenticatedUserService.requireUserId(principal);
        basketService.addProduct(userId, productId, quantity);
        redirectAttributes.addFlashAttribute("basketUpdated", true);
        return "redirect:/basket";
    }

    @PostMapping("/{productId}/quantity")
    public String updateQuantity(
            @PathVariable Long productId,
            @RequestParam @Min(1) int quantity,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Long userId = authenticatedUserService.requireUserId(principal);
        basketService.updateQuantity(userId, productId, quantity);
        redirectAttributes.addFlashAttribute("basketUpdated", true);
        return "redirect:/basket";
    }

    @PostMapping("/{productId}/remove")
    public String removeProduct(
            @PathVariable Long productId,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Long userId = authenticatedUserService.requireUserId(principal);
        basketService.removeProduct(userId, productId);
        redirectAttributes.addFlashAttribute("basketUpdated", true);
        return "redirect:/basket";
    }

    @PostMapping("/clear")
    public String clearBasket(Principal principal) {
        basketService.clearBasket(authenticatedUserService.requireUserId(principal));
        return "redirect:/basket";
    }
}
