package it.maurizioc.marf.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import it.maurizioc.marf.config.SecurityConfig;
import it.maurizioc.marf.model.Basket;
import it.maurizioc.marf.model.Order;
import it.maurizioc.marf.model.OrderItem;
import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.Wishlist;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.BasketService;
import it.maurizioc.marf.service.LocalUserDetailsService;
import it.maurizioc.marf.service.NotificationService;
import it.maurizioc.marf.service.OrderService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;
import it.maurizioc.marf.service.WishlistService;

@WebMvcTest(controllers = {
        HomeController.class,
        CatalogController.class,
        BasketController.class,
        CommissionController.class,
        OrderController.class,
        WishlistController.class
})
@Import({ SecurityConfig.class, LocalUserDetailsService.class, StorefrontViewTest.Dependencies.class })
class StorefrontViewTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductService productService;

    @Autowired
    private StockService stockService;

    @Autowired
    private BasketService basketService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private WishlistService wishlistService;

    @Autowired
    private AuthenticatedUserService authenticatedUserService;

    @Test
    void homeRedirectsToCatalog() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/catalog"));
    }

    @Test
    void catalogIndexAndProductDetailRender() throws Exception {
        Product product = product();
        when(productService.getCatalog()).thenReturn(List.of(product));
        when(productService.getProduct(5L)).thenReturn(product);
        when(stockService.countAvailable(5L)).thenReturn(2L);

        mockMvc.perform(get("/catalog"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Borsa")));

        mockMvc.perform(get("/catalog/5"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Borsa")));
    }

    @Test
    void basketPageRenders() throws Exception {
        Product product = product();
        Basket item = new Basket();
        item.setId(8L);
        item.setProduct(product);
        item.setQuantity(2);
        when(basketService.getBasket(7L)).thenReturn(List.of(item));
        stubAuthenticatedUser();

        mockMvc.perform(get("/basket").with(user("shopper").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Borsa")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Totale richiesto")));
    }

    @Test
    void commissionPageRendersForNonCustomizableProduct() throws Exception {
        Product product = product();
        product.setCustomizable(false);
        when(productService.getProduct(5L)).thenReturn(product);
        when(stockService.countCommissionedSlots()).thenReturn(1L);
        stubAuthenticatedUser();

        mockMvc.perform(get("/commissions/new")
                        .param("productId", "5")
                        .with(user("shopper").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Invia la richiesta")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PICKUP")));
    }

    @Test
    void orderHistoryAndDetailRender() throws Exception {
        Product product = product();
        Order order = order(product);
        OrderItem item = order.getItems().get(0);
        when(orderService.getOrderHistory(7L)).thenReturn(List.of(order));
        when(orderService.getOrderItems(7L, 11L)).thenReturn(List.of(item));
        when(orderService.getOrder(7L, 11L)).thenReturn(order);
        stubAuthenticatedUser();

        mockMvc.perform(get("/orders").with(user("shopper").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ritiro")));

        mockMvc.perform(get("/orders/11").with(user("shopper").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ordine n. 11")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Borsa")));
    }

    @Test
    void wishlistPageRenders() throws Exception {
        Product product = product();
        Wishlist item = new Wishlist();
        item.setId(4L);
        item.setProduct(product);
        item.setDateAdded(LocalDateTime.of(2026, 3, 1, 10, 0));
        when(wishlistService.getWishlist(7L)).thenReturn(List.of(item));
        stubAuthenticatedUser();

        mockMvc.perform(get("/wishlist").with(user("shopper").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Borsa")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("01/03/2026")));
    }

    private void stubAuthenticatedUser() {
        when(authenticatedUserService.requireUserId(any(Principal.class))).thenReturn(7L);
    }

    private Product product() {
        Product product = new Product();
        product.setId(5L);
        product.setName("Borsa");
        product.setVariant("Blu");
        product.setCategory("Accessori");
        product.setDescription("Borsa fatta a mano");
        product.setPrice(19.90);
        return product;
    }

    private Order order(Product product) {
        Order order = new Order();
        order.setId(11L);
        order.setDate(LocalDateTime.of(2026, 3, 1, 10, 0));
        order.setDeliveryType("PICKUP");
        order.setTotal(BigDecimal.valueOf(19.90));
        order.setStatus(OrderStatus.PENDING);

        OrderItem item = new OrderItem();
        item.setId(12L);
        item.setOrder(order);
        item.setProduct(product);
        item.setQuantity(1);
        item.setUnitPrice(BigDecimal.valueOf(19.90));
        order.setItems(List.of(item));
        return order;
    }

    @TestConfiguration
    static class Dependencies {

        @Bean
        ProductService productService() {
            return mock(ProductService.class);
        }

        @Bean
        StockService stockService() {
            return mock(StockService.class);
        }

        @Bean
        BasketService basketService() {
            return mock(BasketService.class);
        }

        @Bean
        OrderService orderService() {
            return mock(OrderService.class);
        }

        @Bean
        WishlistService wishlistService() {
            return mock(WishlistService.class);
        }

        @Bean
        NotificationService notificationService() {
            return mock(NotificationService.class);
        }

        @Bean
        AuthenticatedUserService authenticatedUserService() {
            return mock(AuthenticatedUserService.class);
        }

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }
    }
}
