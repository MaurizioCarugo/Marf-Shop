package it.maurizioc.marf.controller;

import java.security.Principal;

import jakarta.validation.constraints.Min;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.OrderService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;

@Controller
@Validated
@RequestMapping("/commissions")
public class CommissionController {

    private final ProductService productService;
    private final StockService stockService;
    private final OrderService orderService;
    private final AuthenticatedUserService authenticatedUserService;

    public CommissionController(
            ProductService productService,
            StockService stockService,
            OrderService orderService,
            AuthenticatedUserService authenticatedUserService) {
        this.productService = productService;
        this.stockService = stockService;
        this.orderService = orderService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping("/new")
    public String newCommission(@RequestParam Long productId, Model model) {
        Product product = productService.getProduct(productId);
        model.addAttribute("product", product);
        model.addAttribute("activeCommissions", stockService.countCommissionedSlots());
        model.addAttribute("commissionLimit", StockService.MAX_ACTIVE_COMMISSIONS);
        return "commissions/new";
    }

    @PostMapping
    public String placeCommission(
            @RequestParam Long productId,
            @RequestParam @Min(1) int quantity,
            @RequestParam String deliveryType,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Long userId = authenticatedUserService.requireUserId(principal);
        var order = orderService.createCommissionOrder(userId, productId, quantity, deliveryType);
        redirectAttributes.addFlashAttribute("commissionRequested", true);
        return "redirect:/orders/" + order.getId();
    }
}
