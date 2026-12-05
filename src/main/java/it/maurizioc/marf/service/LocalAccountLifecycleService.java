package it.maurizioc.marf.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.AccountActionToken;
import it.maurizioc.marf.model.AccountActionTokenPurpose;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.AccountActionTokenRepository;
import it.maurizioc.marf.repository.UserRepository;

@Service
public class LocalAccountLifecycleService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocalAccountLifecycleService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final AccountActionTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final NotificationProperties notificationProperties;
    private final AuthFlowProperties authFlowProperties;

    public LocalAccountLifecycleService(
            UserRepository userRepository,
            AccountActionTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            NotificationProperties notificationProperties,
            AuthFlowProperties authFlowProperties) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.notificationProperties = notificationProperties;
        this.authFlowProperties = authFlowProperties;
    }

    @Transactional
    public void register(String name, String email, String rawPassword) {
        validateBcryptPasswordLength(rawPassword);
        String normalizedEmail = normalizeEmail(email);
        Optional<User> existingUser = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existingUser.isPresent()) {
            User user = existingUser.get();
            if ("LOCAL".equals(user.getProvider()) && !user.isEmailVerified()) {
                issueToken(user, AccountActionTokenPurpose.EMAIL_VERIFICATION);
            }
            return;
        }

        User user = new User();
        user.setName(name.trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setProvider("LOCAL");
        user.setRole("ROLE_USER");
        user.setEmailVerified(false);
        user.setCreatedAt(LocalDateTime.now());
        issueToken(userRepository.save(user), AccountActionTokenPurpose.EMAIL_VERIFICATION);
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AccountActionToken token = findValidToken(rawToken, AccountActionTokenPurpose.EMAIL_VERIFICATION);
        User user = token.getUser();
        if (!"LOCAL".equals(user.getProvider()) || user.isEmailVerified()) {
            throw new InvalidAccountActionTokenException();
        }

        user.setEmailVerified(true);
        userRepository.save(user);
        consumeOutstandingTokens(user, AccountActionTokenPurpose.EMAIL_VERIFICATION);
    }

    @Transactional
    public void requestPasswordReset(String email) {
        userRepository.findByEmailIgnoreCase(normalizeEmail(email))
                .filter(user -> "LOCAL".equals(user.getProvider()) && user.isEmailVerified())
                .ifPresent(user -> issueToken(user, AccountActionTokenPurpose.PASSWORD_RESET));
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        validateBcryptPasswordLength(newPassword);
        AccountActionToken token = findValidToken(rawToken, AccountActionTokenPurpose.PASSWORD_RESET);
        User user = token.getUser();
        if (!"LOCAL".equals(user.getProvider()) || !user.isEmailVerified()) {
            throw new InvalidAccountActionTokenException();
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        consumeOutstandingTokens(user, AccountActionTokenPurpose.PASSWORD_RESET);
    }

    private void issueToken(User user, AccountActionTokenPurpose purpose) {
        LocalDateTime now = LocalDateTime.now();
        if (isInCooldown(user, purpose, now)) {
            return;
        }

        consumeOutstandingTokens(user, purpose);
        String rawToken = generateToken();
        AccountActionToken token = new AccountActionToken();
        token.setUser(user);
        token.setPurpose(purpose);
        token.setTokenHash(hashToken(rawToken));
        token.setCreatedAt(now);
        token.setExpiresAt(expirationFor(purpose, now));
        tokenRepository.save(token);
        sendTokenEmail(user, purpose, rawToken);
    }

    private boolean isInCooldown(User user, AccountActionTokenPurpose purpose, LocalDateTime now) {
        return tokenRepository.findFirstByUser_IdAndPurposeOrderByCreatedAtDesc(user.getId(), purpose)
                .map(lastToken -> lastToken.getCreatedAt()
                        .plusSeconds(authFlowProperties.getEmailCooldownSeconds())
                        .isAfter(now))
                .orElse(false);
    }

    private LocalDateTime expirationFor(AccountActionTokenPurpose purpose, LocalDateTime createdAt) {
        if (purpose == AccountActionTokenPurpose.EMAIL_VERIFICATION) {
            return createdAt.plusHours(authFlowProperties.getVerificationTokenTtlHours());
        }
        return createdAt.plusMinutes(authFlowProperties.getPasswordResetTokenTtlMinutes());
    }

    private AccountActionToken findValidToken(String rawToken, AccountActionTokenPurpose purpose) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidAccountActionTokenException();
        }
        AccountActionToken token = tokenRepository
                .findByTokenHashAndPurposeAndConsumedAtIsNull(hashToken(rawToken), purpose)
                .orElseThrow(InvalidAccountActionTokenException::new);
        if (!token.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new InvalidAccountActionTokenException();
        }
        return token;
    }

    private void consumeOutstandingTokens(User user, AccountActionTokenPurpose purpose) {
        List<AccountActionToken> outstandingTokens = tokenRepository
                .findByUser_IdAndPurposeAndConsumedAtIsNull(user.getId(), purpose);
        if (outstandingTokens.isEmpty()) {
            return;
        }
        LocalDateTime consumedAt = LocalDateTime.now();
        outstandingTokens.forEach(token -> token.setConsumedAt(consumedAt));
        tokenRepository.saveAll(outstandingTokens);
    }

    private void sendTokenEmail(User user, AccountActionTokenPurpose purpose, String rawToken) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(notificationProperties.getFromAddress());
        message.setTo(user.getEmail());
        if (purpose == AccountActionTokenPurpose.EMAIL_VERIFICATION) {
            message.setSubject("Conferma il tuo account Marf Shop");
            message.setText("Per confermare l'indirizzo email, apri questo link:\n\n"
                    + accountActionUrl("/account/verify", rawToken));
        } else {
            message.setSubject("Reimposta la password Marf Shop");
            message.setText("Per reimpostare la password, apri questo link:\n\n"
                    + accountActionUrl("/password-reset", rawToken));
        }
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            LOGGER.error("Could not send {} email for local account id {}",
                    purpose, user.getId(), exception);
        }
    }

    private String accountActionUrl(String path, String token) {
        String baseUrl = authFlowProperties.getPublicBaseUrl().replaceAll("/+$", "");
        return baseUrl + path + "?token=" + token;
    }

    private String generateToken() {
        byte[] tokenBytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required to hash account tokens", exception);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void validateBcryptPasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new IllegalArgumentException("Password must not exceed 72 UTF-8 bytes");
        }
    }
}
