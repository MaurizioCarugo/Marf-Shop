package it.maurizioc.marf.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;

import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.service.AuthenticatedUserService;
import it.maurizioc.marf.service.NotificationService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;

@ExtendWith(MockitoExtension.class)
class CatalogControllerTest {

    @Mock
    private ProductService productService;

    @Mock
    private StockService stockService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private AuthenticatedUserService authenticatedUserService;

    @InjectMocks
    private CatalogController catalogController;

    @Test
    void catalogShowsLiveAvailabilityPerProduct() {
        Product product = new Product();
        product.setId(4L);
        when(productService.getCatalog()).thenReturn(List.of(product));
        when(stockService.countAvailable(4L)).thenReturn(3L);
        ExtendedModelMap model = new ExtendedModelMap();

        String view = catalogController.catalog(model);

        assertEquals("catalog/index", view);
        assertEquals(Map.of(4L, 3L), model.get("availableByProduct"));
    }

    @Test
    void availabilityNotificationUsesTheAuthenticatedUser() {
        Principal principal = () -> "shopper@example.test";
        when(authenticatedUserService.requireUserId(principal)).thenReturn(8L);

        String view = catalogController.notifyWhenAvailable(4L, principal);

        assertEquals("redirect:/catalog/4", view);
        verify(notificationService).subscribe(8L, 4L);
    }
}
