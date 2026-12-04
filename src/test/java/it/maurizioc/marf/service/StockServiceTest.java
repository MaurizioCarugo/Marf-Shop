package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    @InjectMocks
    private StockService stockService;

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
