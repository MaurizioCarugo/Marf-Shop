package it.maurizioc.marf.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class StockAvailabilityNotificationListener {

    private final NotificationService notificationService;

    public StockAvailabilityNotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStockAvailabilityChanged(StockAvailabilityEvent event) {
        notificationService.dispatchReadyNotifications(event.productId());
    }
}
