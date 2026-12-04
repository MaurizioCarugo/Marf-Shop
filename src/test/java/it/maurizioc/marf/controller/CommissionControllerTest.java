package it.maurizioc.marf.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import it.maurizioc.marf.model.Order;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.OrderService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;

@ExtendWith(MockitoExtension.class)
class CommissionControllerTest {

    @Mock
    private ProductService productService;

    @Mock
    private StockService stockService;

    @Mock
    private OrderService orderService;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @InjectMocks
    private CommissionController commissionController;

    @Test
    void commissionPageShowsCurrentQueueCapacity() {
        Product product = new Product();
        product.setId(7L);
        when(productService.getProduct(7L)).thenReturn(product);
        when(stockService.countCommissionedSlots()).thenReturn(2L);
        ExtendedModelMap model = new ExtendedModelMap();

        String view = commissionController.newCommission(7L, model);

        assertEquals("commissions/new", view);
        assertEquals(2L, model.get("activeCommissions"));
        assertEquals(StockService.MAX_ACTIVE_COMMISSIONS, model.get("commissionLimit"));
    }

    @Test
    void commissionRequestRedirectsToTheCreatedOrder() {
        Principal principal = () -> "shopper@example.test";
        Order order = new Order();
        order.setId(12L);
        when(authenticatedUserService.requireUserId(principal)).thenReturn(3L);
        when(orderService.createCommissionOrder(3L, 7L, 2, "delivery")).thenReturn(order);

        String view = commissionController.placeCommission(
                7L, 2, "delivery", principal, new RedirectAttributesModelMap());

        assertEquals("redirect:/orders/12", view);
        verify(orderService).createCommissionOrder(3L, 7L, 2, "delivery");
    }
}
