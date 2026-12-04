package it.maurizioc.marf.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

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

    private final NotificationRequestRepository notificationRequestRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;

    public NotificationService(
            NotificationRequestRepository notificationRequestRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            StockRepository stockRepository) {
        this.notificationRequestRepository = notificationRequestRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.stockRepository = stockRepository;
    }

    @Transactional
    public NotificationRequest subscribe(Long userId, Long productId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Product not found: " + productId));
        return notificationRequestRepository
                .findByUser_IdAndProduct_IdAndNotifiedFalse(userId, productId)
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
        return notificationRequestRepository.findReadyForNotification();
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
        return notificationRequestRepository.save(request);
    }
}
