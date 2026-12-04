package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import it.maurizioc.marf.model.Stock;
import it.maurizioc.marf.model.CommissionQueueLock;
import it.maurizioc.marf.model.OrderItem;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.repository.CommissionQueueLockRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {

    @Mock
    private StockRepository stockRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CommissionQueueLockRepository queueLockRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private StockService stockService;

    @Test
    void publishesAvailabilityEventAfterAddingStock() {
        Product product = new Product();
        product.setId(3L);
        when(productRepository.findById(3L)).thenReturn(Optional.of(product));
        when(stockRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(2, stockService.addAvailableStock(3L, 2).size());

        InOrder inOrder = inOrder(stockRepository, eventPublisher);
        inOrder.verify(stockRepository).saveAll(anyList());
        inOrder.verify(eventPublisher).publishEvent(new StockAvailabilityEvent(3L));
    }

    @Test
    void publishesAvailabilityEventWhenOrderCancellationReleasesStock() {
        Product product = new Product();
        product.setId(3L);
        Stock soldStock = new Stock();
        soldStock.setProduct(product);
        soldStock.setStatus(StockService.SOLD);
        when(queueLockRepository.findSingletonForUpdate())
                .thenReturn(Optional.of(new CommissionQueueLock(1L)));
        when(stockRepository.findByOrderItem_Order_Id(9L)).thenReturn(List.of(soldStock));

        stockService.releaseForCancelledOrder(9L);

        assertEquals(StockService.AVAILABLE, soldStock.getStatus());
        verify(eventPublisher).publishEvent(new StockAvailabilityEvent(3L));
    }

    @Test
    void doesNotAllowTerminalStockToBeReopened() {
        Stock soldStock = new Stock();
        soldStock.setStatus(StockService.SOLD);
        when(queueLockRepository.findSingletonForUpdate())
                .thenReturn(Optional.of(new CommissionQueueLock(1L)));
        when(stockRepository.findById(7L)).thenReturn(Optional.of(soldStock));

        assertThrows(IllegalStateException.class,
                () -> stockService.updateStatus(7L, StockService.REMOVED));

        verify(queueLockRepository).ensureSingletonExists();
        verify(queueLockRepository).findSingletonForUpdate();
        verify(stockRepository).findById(7L);
        verifyNoMoreInteractions(stockRepository);
    }

    @Test
    void doesNotAllowCommissionQueueToExceedGlobalLimit() {
        Product product = new Product();
        product.setId(5L);
        OrderItem orderItem = new OrderItem();
        orderItem.setProduct(product);
        when(queueLockRepository.findSingletonForUpdate())
                .thenReturn(Optional.of(new CommissionQueueLock(1L)));
        when(stockRepository.countByStatus(StockService.COMMISSIONED))
                .thenReturn((long) StockService.MAX_ACTIVE_COMMISSIONS);

        assertThrows(IllegalStateException.class,
                () -> stockService.createCommissionedForOrder(product, orderItem, 1));

        verify(stockRepository).countByStatus(StockService.COMMISSIONED);
        verifyNoMoreInteractions(stockRepository);
    }
}
