package it.maurizioc.marf.service;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import lombok.Getter;
import lombok.Setter;

@Component
@Validated
@Getter
@Setter
@ConfigurationProperties(prefix = "marf.auth")
public class AuthFlowProperties {

    @NotBlank
    private String publicBaseUrl = "http://localhost:8080";

    @Min(1)
    private long verificationTokenTtlHours = 24;

    @Min(1)
    private long passwordResetTokenTtlMinutes = 30;

    @Min(1)
    private long emailCooldownSeconds = 60;
}
