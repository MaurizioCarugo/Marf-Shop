package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.maurizioc.marf.model.Basket;
import it.maurizioc.marf.model.Order;
import it.maurizioc.marf.model.OrderItem;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.Stock;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.BasketRepository;
import it.maurizioc.marf.repository.OrderItemRepository;
import it.maurizioc.marf.repository.OrderRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private BasketRepository basketRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private StockRepository stockRepository;

    @Mock
    private StockService stockService;

    @InjectMocks
    private OrderService orderService;

    @Test
    void createsPartialOrderUsingAvailableStockThenCommissionCapacity() {
        User user = new User();
        Product basketProduct = new Product();
        basketProduct.setId(12L);
        basketProduct.setPrice(19.95);
        Basket basketItem = new Basket();
        basketItem.setProduct(basketProduct);
        basketItem.setQuantity(4);
        Stock availableUnit = new Stock();

        when(userRepository.findById(3L)).thenReturn(Optional.of(user));
        when(basketRepository.findForCheckoutByUserId(3L)).thenReturn(List.of(basketItem));
        when(productRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(basketProduct));
        when(stockService.countCommissionedSlots()).thenReturn(4L);
        when(stockService.lockAvailableStockForOrder(12L)).thenReturn(List.of(availableUnit));

        OrderPlacementResult result = orderService.createFromBasket(3L, "delivery");

        assertEquals(2, result.lines().get(0).acceptedQuantity());
        assertEquals(4, result.lines().get(0).requestedQuantity());
        assertEquals(new BigDecimal("39.90"), result.order().getTotal());
        assertEquals(2, result.order().getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("19.95"), result.order().getItems().get(0).getUnitPrice());
        assertEquals(2, basketItem.getQuantity());

        verify(stockService).markSoldForOrder(List.of(availableUnit), result.order().getItems().get(0));
        verify(stockService).createCommissionedForOrder(
                basketProduct, result.order().getItems().get(0), 1);
        verify(basketRepository).save(basketItem);
    }

    @Test
    void rejectsOrderWhenNoStockOrCommissionCapacityCanBeAccepted() {
        User user = new User();
        Product product = new Product();
        product.setId(12L);
        product.setPrice(19.95);
        Basket basketItem = new Basket();
        basketItem.setProduct(product);
        basketItem.setQuantity(1);

        when(userRepository.findById(3L)).thenReturn(Optional.of(user));
        when(basketRepository.findForCheckoutByUserId(3L)).thenReturn(List.of(basketItem));
        when(productRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(product));
        when(stockService.countCommissionedSlots()).thenReturn(StockService.MAX_ACTIVE_COMMISSIONS * 1L);
        when(stockService.lockAvailableStockForOrder(12L)).thenReturn(List.of());

        assertThrows(IllegalStateException.class, () -> orderService.createFromBasket(3L, "delivery"));
    }
}
