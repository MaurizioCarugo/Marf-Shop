package it.maurizioc.marf.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.OrderService;

@Controller
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;
    private final AuthenticatedUserService authenticatedUserService;

    public OrderController(OrderService orderService, AuthenticatedUserService authenticatedUserService) {
        this.orderService = orderService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping
    public String orderHistory(Principal principal, Model model) {
        Long userId = authenticatedUserService.requireUserId(principal);
        model.addAttribute("orders", orderService.getOrderHistory(userId));
        return "orders/index";
    }

    @GetMapping("/{orderId}")
    public String orderDetails(@PathVariable Long orderId, Principal principal, Model model) {
        Long userId = authenticatedUserService.requireUserId(principal);
        model.addAttribute("orderItems", orderService.getOrderItems(userId, orderId));
        model.addAttribute("order", orderService.getOrder(userId, orderId));
        return "orders/detail";
    }

    @PostMapping
    public String checkout(
            @RequestParam String deliveryType,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Long userId = authenticatedUserService.requireUserId(principal);
        var result = orderService.createFromBasket(userId, deliveryType);
        redirectAttributes.addFlashAttribute("orderLines", result.lines());
        return "redirect:/orders/" + result.order().getId();
    }
}
