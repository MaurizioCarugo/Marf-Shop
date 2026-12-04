package it.maurizioc.marf.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationRetryScheduler {

    private final NotificationService notificationService;

    public NotificationRetryScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${marf.notifications.retry-interval-ms:60000}")
    public void retryReadyNotifications() {
        notificationService.dispatchReadyNotifications();
    }
}
