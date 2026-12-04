package it.maurizioc.marf.controller;

import jakarta.validation.constraints.Min;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.service.OrderService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;

@Controller
@Validated
@RequestMapping("/admin")
public class AdminController {

    private final ProductService productService;
    private final StockService stockService;
    private final OrderService orderService;

    public AdminController(ProductService productService, StockService stockService, OrderService orderService) {
        this.productService = productService;
        this.stockService = stockService;
        this.orderService = orderService;
    }

    @GetMapping({"", "/"})
    public String dashboard(Model model) {
        model.addAttribute("products", productService.getCatalog());
        model.addAttribute("orders", orderService.getAllOrders());
        model.addAttribute("availableStock", stockService.getAvailableStock());
        model.addAttribute("commissionedStock", stockService.getCommissionedStock());
        model.addAttribute("commissionLimit", StockService.MAX_ACTIVE_COMMISSIONS);
        return "admin/index";
    }

    @GetMapping("/products")
    public String products(Model model) {
        model.addAttribute("products", productService.getCatalog());
        model.addAttribute("productForm", new Product());
        return "admin/products";
    }

    @PostMapping("/products")
    public String createProduct(
            @ModelAttribute("productForm") Product product,
            RedirectAttributes redirectAttributes) {
        productService.createProduct(product);
        redirectAttributes.addFlashAttribute("productSaved", true);
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{productId}")
    public String updateProduct(
            @PathVariable Long productId,
            @ModelAttribute("productForm") Product product,
            RedirectAttributes redirectAttributes) {
        productService.updateProduct(productId, product);
        redirectAttributes.addFlashAttribute("productSaved", true);
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{productId}/delete")
    public String deleteProduct(@PathVariable Long productId, RedirectAttributes redirectAttributes) {
        productService.deleteProduct(productId);
        redirectAttributes.addFlashAttribute("productDeleted", true);
        return "redirect:/admin/products";
    }

    @GetMapping("/stock")
    public String stock(Model model) {
        model.addAttribute("stock", stockService.getAllStock());
        model.addAttribute("products", productService.getCatalog());
        model.addAttribute("activeCommissions", stockService.countCommissionedSlots());
        model.addAttribute("commissionLimit", StockService.MAX_ACTIVE_COMMISSIONS);
        return "admin/stock";
    }

    @PostMapping("/stock/{productId}")
    public String addStock(
            @PathVariable Long productId,
            @RequestParam @Min(1) int quantity,
            RedirectAttributes redirectAttributes) {
        stockService.addAvailableStock(productId, quantity);
        redirectAttributes.addFlashAttribute("stockUpdated", true);
        return "redirect:/admin/stock";
    }

    @PostMapping("/stock/items/{stockId}/status")
    public String updateStockStatus(
            @PathVariable Long stockId,
            @RequestParam String status,
            RedirectAttributes redirectAttributes) {
        stockService.updateStatus(stockId, status);
        redirectAttributes.addFlashAttribute("stockUpdated", true);
        return "redirect:/admin/stock";
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        model.addAttribute("orders", orderService.getAllOrders());
        model.addAttribute("statuses", OrderStatus.values());
        return "admin/orders";
    }

    @PostMapping("/orders/{orderId}/status")
    public String updateOrderStatus(
            @PathVariable Long orderId,
            @RequestParam OrderStatus status,
            RedirectAttributes redirectAttributes) {
        orderService.updateStatus(orderId, status);
        redirectAttributes.addFlashAttribute("orderUpdated", true);
        return "redirect:/admin/orders";
    }
}
