package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import it.maurizioc.marf.model.NotificationRequest;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.User;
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

    @Mock
    private JavaMailSender mailSender;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        NotificationProperties properties = new NotificationProperties();
        properties.setFromAddress("shop@example.test");
        properties.setMaxAttempts(5);
        properties.setRetryIntervalMs(60000L);
        notificationService = new NotificationService(
                notificationRequestRepository,
                userRepository,
                productRepository,
                stockRepository,
                mailSender,
                properties);
    }

    @Test
    void onlyExposesPendingRequestsReadyForAvailableStock() {
        List<NotificationRequest> readyRequests = List.of(new NotificationRequest());
        when(notificationRequestRepository.findReadyForNotification(eq(5), any(LocalDateTime.class)))
                .thenReturn(readyRequests);

        assertEquals(readyRequests, notificationService.findReadyForNotification());

        verify(notificationRequestRepository).findReadyForNotification(eq(5), any(LocalDateTime.class));
    }

    @Test
    void dispatchesEmailAndMarksRequestNotifiedAfterSuccessfulSend() {
        NotificationRequest request = notificationRequest();
        when(notificationRequestRepository.findReadyForNotificationByProduct(
                eq(2L), eq(5), any(LocalDateTime.class))).thenReturn(List.of(request));

        assertEquals(1, notificationService.dispatchReadyNotifications(2L));

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        assertEquals("shop@example.test", messageCaptor.getValue().getFrom());
        assertEquals("customer@example.test", messageCaptor.getValue().getTo()[0]);
        assertEquals("Di nuovo disponibile: Borsa", messageCaptor.getValue().getSubject());
        assertTrue(request.isNotified());
        assertEquals(0, request.getDeliveryAttempts());
        verify(notificationRequestRepository).save(request);
    }

    @Test
    void leavesFailedEmailPendingAndSchedulesRetry() {
        NotificationRequest request = notificationRequest();
        when(notificationRequestRepository.findReadyForNotificationByProduct(
                eq(2L), eq(5), any(LocalDateTime.class))).thenReturn(List.of(request));
        doThrow(new MailSendException("SMTP unavailable")).when(mailSender).send(any(SimpleMailMessage.class));

        assertEquals(0, notificationService.dispatchReadyNotifications(2L));

        assertFalse(request.isNotified());
        assertEquals(1, request.getDeliveryAttempts());
        assertNotNull(request.getNextAttemptAt());
        assertEquals("SMTP unavailable", request.getLastError());
        verify(notificationRequestRepository).save(request);
    }

    @Test
    void stopsSchedulingRetriesAfterMaximumAttempts() {
        NotificationRequest request = notificationRequest();
        request.setDeliveryAttempts(4);
        when(notificationRequestRepository.findReadyForNotificationByProduct(
                eq(2L), eq(5), any(LocalDateTime.class))).thenReturn(List.of(request));
        doThrow(new MailSendException("SMTP unavailable")).when(mailSender).send(any(SimpleMailMessage.class));

        notificationService.dispatchReadyNotifications(2L);

        assertEquals(5, request.getDeliveryAttempts());
        assertNull(request.getNextAttemptAt());
        assertFalse(request.isNotified());
        verify(notificationRequestRepository).save(request);
    }

    @Test
    void resubscriptionReactivatesRequestAfterRetryLimit() {
        NotificationRequest request = notificationRequest();
        request.setDeliveryAttempts(5);
        when(userRepository.findById(1L)).thenReturn(Optional.of(request.getUser()));
        when(productRepository.findById(2L)).thenReturn(Optional.of(request.getProduct()));
        when(notificationRequestRepository.findByUser_IdAndProduct_IdAndNotifiedFalse(1L, 2L))
                .thenReturn(Optional.of(request));
        when(notificationRequestRepository.save(request)).thenReturn(request);

        assertEquals(request, notificationService.subscribe(1L, 2L));

        assertEquals(0, request.getDeliveryAttempts());
        assertNull(request.getNextAttemptAt());
        assertNull(request.getLastError());
        verify(notificationRequestRepository).save(request);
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

    private NotificationRequest notificationRequest() {
        User user = new User();
        user.setName("Customer");
        user.setEmail("customer@example.test");
        Product product = new Product();
        product.setId(2L);
        product.setName("Borsa");
        NotificationRequest request = new NotificationRequest();
        request.setId(8L);
        request.setUser(user);
        request.setProduct(product);
        return request;
    }
}
