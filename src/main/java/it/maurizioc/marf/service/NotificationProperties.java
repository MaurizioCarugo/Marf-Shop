package it.maurizioc.marf.service;

import jakarta.validation.constraints.Min;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import lombok.Getter;
import lombok.Setter;

@Component
@Validated
@Getter
@Setter
@ConfigurationProperties(prefix = "marf.notifications")
public class NotificationProperties {

    private String fromAddress = "no-reply@marf-shop.local";

    @Min(1)
    private int maxAttempts = 5;

    @Min(1)
    private long retryIntervalMs = 60000;
}
