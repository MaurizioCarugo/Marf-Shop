package it.maurizioc.marf.controller;

import java.security.Principal;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.NotificationService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;

@Controller
@RequestMapping("/catalog")
public class CatalogController {

    private final ProductService productService;
    private final StockService stockService;
    private final NotificationService notificationService;
    private final AuthenticatedUserService authenticatedUserService;

    public CatalogController(
            ProductService productService,
            StockService stockService,
            NotificationService notificationService,
            AuthenticatedUserService authenticatedUserService) {
        this.productService = productService;
        this.stockService = stockService;
        this.notificationService = notificationService;
        this.authenticatedUserService = authenticatedUserService;
    }

    @GetMapping({"", "/"})
    public String catalog(Model model) {
        var products = productService.getCatalog();
        Map<Long, Long> availableByProduct = products.stream()
                .collect(Collectors.toMap(Product::getId, product -> stockService.countAvailable(product.getId())));
        model.addAttribute("products", products);
        model.addAttribute("availableByProduct", availableByProduct);
        return "catalog/index";
    }

    @GetMapping("/{productId}")
    public String productDetails(@PathVariable Long productId, Model model) {
        Product product = productService.getProduct(productId);
        model.addAttribute("product", product);
        model.addAttribute("availableQuantity", stockService.countAvailable(productId));
        return "catalog/detail";
    }

    @PostMapping("/{productId}/notifications")
    public String notifyWhenAvailable(@PathVariable Long productId, Principal principal) {
        Long userId = authenticatedUserService.requireUserId(principal);
        notificationService.subscribe(userId, productId);
        return "redirect:/catalog/" + productId;
    }
}
