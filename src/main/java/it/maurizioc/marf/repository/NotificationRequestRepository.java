package it.maurizioc.marf.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import it.maurizioc.marf.model.NotificationRequest;

public interface NotificationRequestRepository extends JpaRepository<NotificationRequest, Long> {

    List<NotificationRequest> findByNotifiedFalseOrderByCreatedAtAsc();

    List<NotificationRequest> findByProduct_IdAndNotifiedFalse(Long productId);

    long countByProduct_IdAndNotifiedFalse(Long productId);
}
