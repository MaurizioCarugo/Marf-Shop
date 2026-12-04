package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.maurizioc.marf.model.NotificationRequest;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.repository.NotificationRequestRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRequestRepository notificationRequestRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockRepository stockRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void onlyExposesPendingRequestsReadyForAvailableStock() {
        List<NotificationRequest> readyRequests = List.of(new NotificationRequest());
        when(notificationRequestRepository.findReadyForNotification()).thenReturn(readyRequests);

        assertEquals(readyRequests, notificationService.findReadyForNotification());

        verify(notificationRequestRepository).findReadyForNotification();
    }

    @Test
    void cannotMarkRequestNotifiedBeforeProductIsAvailable() {
        Product product = new Product();
        product.setId(2L);
        NotificationRequest request = new NotificationRequest();
        request.setProduct(product);
        when(notificationRequestRepository.findById(4L)).thenReturn(Optional.of(request));
        when(stockRepository.countByStatusAndProduct_Id(StockService.AVAILABLE, 2L)).thenReturn(0L);

        assertThrows(IllegalStateException.class, () -> notificationService.markAsNotified(4L));
    }
}
