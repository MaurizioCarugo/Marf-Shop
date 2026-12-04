package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.maurizioc.marf.model.Order;
import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.BasketRepository;
import it.maurizioc.marf.repository.OrderItemRepository;
import it.maurizioc.marf.repository.OrderRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class OrderLifecycleTest {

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
    void createsCommissionOrderAndDelegatesQueueCapacityCheck() {
        User user = new User();
        Product product = new Product();
        product.setId(5L);
        product.setPrice(12.50);
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(productRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(product));

        Order order = orderService.createCommissionOrder(2L, 5L, 2, "delivery");

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(0, new BigDecimal("25.00").compareTo(order.getTotal()));
        assertEquals(2, order.getItems().get(0).getQuantity());
        verify(stockService).createCommissionedForOrder(product, order.getItems().get(0), 2);
    }

    @Test
    void cancellationReleasesTheOrderStock() {
        Order order = new Order();
        order.setStatus(OrderStatus.IN_PROGRESS);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));

        orderService.updateStatus(9L, OrderStatus.CANCELLED);

        verify(stockService).releaseForCancelledOrder(9L);
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void rejectsSkippingOrderLifecycleSteps() {
        Order order = new Order();
        order.setStatus(OrderStatus.PENDING);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));

        assertThrows(IllegalStateException.class, () -> orderService.updateStatus(9L, OrderStatus.COMPLETED));
    }
}
