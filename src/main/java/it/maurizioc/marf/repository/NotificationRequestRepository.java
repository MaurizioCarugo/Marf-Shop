package it.maurizioc.marf.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.maurizioc.marf.model.NotificationRequest;

public interface NotificationRequestRepository extends JpaRepository<NotificationRequest, Long> {

    List<NotificationRequest> findByNotifiedFalseOrderByCreatedAtAsc();

    List<NotificationRequest> findByProduct_IdAndNotifiedFalse(Long productId);

    long countByProduct_IdAndNotifiedFalse(Long productId);

    Optional<NotificationRequest> findByUser_IdAndProduct_IdAndNotifiedFalse(Long userId, Long productId);

    @Query("select request from NotificationRequest request where request.notified = false "
            + "and request.deliveryAttempts < :maxAttempts "
            + "and (request.nextAttemptAt is null or request.nextAttemptAt <= :now) "
            + "and exists (select stock.id from Stock stock "
            + "where stock.product = request.product and stock.status = 'available') "
            + "order by request.createdAt asc")
    List<NotificationRequest> findReadyForNotification(
            @Param("maxAttempts") int maxAttempts,
            @Param("now") LocalDateTime now);

    @Query("select request from NotificationRequest request where request.notified = false "
            + "and request.product.id = :productId "
            + "and request.deliveryAttempts < :maxAttempts "
            + "and (request.nextAttemptAt is null or request.nextAttemptAt <= :now) "
            + "and exists (select stock.id from Stock stock "
            + "where stock.product = request.product and stock.status = 'available') "
            + "order by request.createdAt asc")
    List<NotificationRequest> findReadyForNotificationByProduct(
            @Param("productId") Long productId,
            @Param("maxAttempts") int maxAttempts,
            @Param("now") LocalDateTime now);
}
