package it.maurizioc.marf.controller.auth;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import it.maurizioc.marf.service.LocalAccountLifecycleService;

@RestController
@RequestMapping("/api/auth")
public class AccountAuthController {

    private static final AuthMessageResponse REGISTRATION_MESSAGE = new AuthMessageResponse(
            "If the address can be registered, verification instructions will be sent.");
    private static final AuthMessageResponse RESET_REQUEST_MESSAGE = new AuthMessageResponse(
            "If a local account exists for the address, reset instructions will be sent.");

    private final LocalAccountLifecycleService accountLifecycleService;

    public AccountAuthController(LocalAccountLifecycleService accountLifecycleService) {
        this.accountLifecycleService = accountLifecycleService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthMessageResponse> register(@Valid @RequestBody RegistrationRequest request) {
        accountLifecycleService.register(request.name(), request.email(), request.password());
        return ResponseEntity.accepted().body(REGISTRATION_MESSAGE);
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody TokenRequest request) {
        accountLifecycleService.verifyEmail(request.token());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<AuthMessageResponse> requestPasswordReset(
            @Valid @RequestBody PasswordResetRequest request) {
        accountLifecycleService.requestPasswordReset(request.email());
        return ResponseEntity.accepted().body(RESET_REQUEST_MESSAGE);
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Void> confirmPasswordReset(
            @Valid @RequestBody PasswordResetCompletionRequest request) {
        accountLifecycleService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
