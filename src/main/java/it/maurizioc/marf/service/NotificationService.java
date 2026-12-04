package it.maurizioc.marf.service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.NotificationRequest;
import it.maurizioc.marf.model.Product;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.NotificationRequestRepository;
import it.maurizioc.marf.repository.ProductRepository;
import it.maurizioc.marf.repository.StockRepository;
import it.maurizioc.marf.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRequestRepository notificationRequestRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final JavaMailSender mailSender;
    private final NotificationProperties notificationProperties;

    public NotificationService(
            NotificationRequestRepository notificationRequestRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            StockRepository stockRepository,
            JavaMailSender mailSender,
            NotificationProperties notificationProperties) {
        this.notificationRequestRepository = notificationRequestRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.stockRepository = stockRepository;
        this.mailSender = mailSender;
        this.notificationProperties = notificationProperties;
    }

    @Transactional
    public NotificationRequest subscribe(Long userId, Long productId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
        return notificationRequestRepository
                .findByUser_IdAndProduct_IdAndNotifiedFalse(userId, productId)
                .map(request -> {
                    if (request.getDeliveryAttempts() >= notificationProperties.getMaxAttempts()) {
                        request.setDeliveryAttempts(0);
                        request.setNextAttemptAt(null);
                        request.setLastError(null);
                        return notificationRequestRepository.save(request);
                    }
                    return request;
                })
                .orElseGet(() -> {
                    NotificationRequest request = new NotificationRequest();
                    request.setUser(user);
                    request.setProduct(product);
                    request.setCreatedAt(LocalDateTime.now());
                    request.setNotified(false);
                    return notificationRequestRepository.save(request);
                });
    }

    public List<NotificationRequest> findReadyForNotification() {
        return notificationRequestRepository.findReadyForNotification(
                notificationProperties.getMaxAttempts(), LocalDateTime.now());
    }

    @Transactional
    public int dispatchReadyNotifications() {
        return dispatch(notificationRequestRepository.findReadyForNotification(
                notificationProperties.getMaxAttempts(), LocalDateTime.now()));
    }

    @Transactional
    public int dispatchReadyNotifications(Long productId) {
        return dispatch(notificationRequestRepository.findReadyForNotificationByProduct(
                productId, notificationProperties.getMaxAttempts(), LocalDateTime.now()));
    }

    public List<NotificationRequest> findPendingForProduct(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new NoSuchElementException("Product not found: " + productId);
        }
        return notificationRequestRepository.findByProduct_IdAndNotifiedFalse(productId);
    }

    @Transactional
    public NotificationRequest markAsNotified(Long requestId) {
        NotificationRequest request = notificationRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Notification request not found: " + requestId));
        if (request.isNotified()) {
            return request;
        }
        if (stockRepository.countByStatusAndProduct_Id(
                StockService.AVAILABLE, request.getProduct().getId()) == 0) {
            throw new IllegalStateException("Notification request is not ready: product has no available stock");
        }
        request.setNotified(true);
        request.setNextAttemptAt(null);
        request.setLastError(null);
        return notificationRequestRepository.save(request);
    }

    private int dispatch(List<NotificationRequest> requests) {
        int delivered = 0;
        for (NotificationRequest request : requests) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(notificationProperties.getFromAddress());
                message.setTo(request.getUser().getEmail());
                message.setSubject("Di nuovo disponibile: " + request.getProduct().getName());
                message.setText("Ciao " + request.getUser().getName() + ",\n\n"
                        + "il prodotto \"" + request.getProduct().getName()
                        + "\" è di nuovo disponibile.\n\nMarf Shop");
                mailSender.send(message);

                request.setNotified(true);
                request.setNextAttemptAt(null);
                request.setLastError(null);
                notificationRequestRepository.save(request);
                delivered++;
            } catch (MailException exception) {
                recordDeliveryFailure(request, exception);
            }
        }
        return delivered;
    }

    private void recordDeliveryFailure(NotificationRequest request, MailException exception) {
        int attempts = request.getDeliveryAttempts() + 1;
        request.setDeliveryAttempts(attempts);
        request.setLastError(truncate(exception.getMessage(), 1000));
        if (attempts < notificationProperties.getMaxAttempts()) {
            request.setNextAttemptAt(LocalDateTime.now()
                    .plus(notificationProperties.getRetryIntervalMs(), ChronoUnit.MILLIS));
        } else {
            request.setNextAttemptAt(null);
            LOGGER.error("Restock notification {} reached the maximum delivery attempts ({})",
                    request.getId(), attempts, exception);
        }
        notificationRequestRepository.save(request);
        if (attempts < notificationProperties.getMaxAttempts()) {
            LOGGER.warn("Restock notification {} delivery attempt {} failed; it will be retried: {}",
                    request.getId(), attempts, exception.getMessage());
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "Email delivery failed";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
