package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import it.maurizioc.marf.model.AccountActionToken;
import it.maurizioc.marf.model.AccountActionTokenPurpose;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.AccountActionTokenRepository;
import it.maurizioc.marf.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class LocalAccountLifecycleServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountActionTokenRepository tokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JavaMailSender mailSender;

    private LocalAccountLifecycleService accountLifecycleService;

    @BeforeEach
    void setUp() {
        NotificationProperties notificationProperties = new NotificationProperties();
        notificationProperties.setFromAddress("shop@example.test");
        AuthFlowProperties authFlowProperties = new AuthFlowProperties();
        accountLifecycleService = new LocalAccountLifecycleService(
                userRepository,
                tokenRepository,
                passwordEncoder,
                mailSender,
                notificationProperties,
                authFlowProperties);
    }

    @Test
    void registersUnverifiedLocalUserWithOnlyUserRoleAndEmailsHashedToken() throws Exception {
        when(userRepository.findByEmailIgnoreCase("person@example.test")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("correct horse battery")).thenReturn("$2a$10$encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        accountLifecycleService.register(" Person ", " PERSON@EXAMPLE.TEST ", "correct horse battery");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User createdUser = userCaptor.getValue();
        assertEquals("Person", createdUser.getName());
        assertEquals("person@example.test", createdUser.getEmail());
        assertEquals("LOCAL", createdUser.getProvider());
        assertEquals("ROLE_USER", createdUser.getRole());
        assertFalse(createdUser.isEmailVerified());
        assertEquals("$2a$10$encoded-password", createdUser.getPassword());

        ArgumentCaptor<AccountActionToken> tokenCaptor = ArgumentCaptor.forClass(AccountActionToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        AccountActionToken savedToken = tokenCaptor.getValue();
        assertEquals(AccountActionTokenPurpose.EMAIL_VERIFICATION, savedToken.getPurpose());
        assertEquals(64, savedToken.getTokenHash().length());

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertEquals("person@example.test", mailCaptor.getValue().getTo()[0]);
        String mailText = mailCaptor.getValue().getText();
        assertTrue(mailText.contains("http://localhost:8080/account/verify?token="));
        String rawToken = mailText.substring(mailText.lastIndexOf("?token=") + "?token=".length()).trim();
        assertNotEquals(rawToken, savedToken.getTokenHash());
        assertEquals(hash(rawToken), savedToken.getTokenHash());
        assertTrue(savedToken.getExpiresAt().isAfter(savedToken.getCreatedAt()));
    }

    @Test
    void duplicateGoogleEmailDoesNotCreateLocalAccountOrSendVerificationMail() {
        User googleAccount = user(4L, "google@example.test", "GOOGLE", true);
        when(userRepository.findByEmailIgnoreCase("google@example.test")).thenReturn(Optional.of(googleAccount));

        accountLifecycleService.register("Person", "google@example.test", "correct horse battery");

        verify(userRepository, never()).save(any(User.class));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void resendsVerificationOnlyAfterEmailCooldown() {
        User pendingUser = user(9L, "person@example.test", "LOCAL", false);
        AccountActionToken recentToken = token(
                pendingUser, AccountActionTokenPurpose.EMAIL_VERIFICATION, LocalDateTime.now().minusSeconds(10));
        when(userRepository.findByEmailIgnoreCase("person@example.test")).thenReturn(Optional.of(pendingUser));
        when(tokenRepository.findFirstByUser_IdAndPurposeOrderByCreatedAtDesc(
                9L, AccountActionTokenPurpose.EMAIL_VERIFICATION)).thenReturn(Optional.of(recentToken));

        accountLifecycleService.register("Person", "person@example.test", "correct horse battery");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(tokenRepository, never()).save(any(AccountActionToken.class));
    }

    @Test
    void verifiesEmailAndConsumesOutstandingTokens() throws Exception {
        User pendingUser = user(10L, "person@example.test", "LOCAL", false);
        AccountActionToken token = token(
                pendingUser, AccountActionTokenPurpose.EMAIL_VERIFICATION, LocalDateTime.now());
        when(tokenRepository.findByTokenHashAndPurposeAndConsumedAtIsNull(
                hash("verification-token"), AccountActionTokenPurpose.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));
        when(tokenRepository.findByUser_IdAndPurposeAndConsumedAtIsNull(
                10L, AccountActionTokenPurpose.EMAIL_VERIFICATION)).thenReturn(List.of(token));

        accountLifecycleService.verifyEmail("verification-token");

        assertTrue(pendingUser.isEmailVerified());
        assertTrue(token.getConsumedAt() != null);
        verify(userRepository).save(pendingUser);
        verify(tokenRepository).saveAll(List.of(token));
    }

    @Test
    void rejectsExpiredVerificationToken() throws Exception {
        User pendingUser = user(11L, "person@example.test", "LOCAL", false);
        AccountActionToken token = token(
                pendingUser, AccountActionTokenPurpose.EMAIL_VERIFICATION, LocalDateTime.now().minusHours(25));
        token.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(tokenRepository.findByTokenHashAndPurposeAndConsumedAtIsNull(
                hash("expired-token"), AccountActionTokenPurpose.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));

        assertThrows(InvalidAccountActionTokenException.class,
                () -> accountLifecycleService.verifyEmail("expired-token"));

        assertFalse(pendingUser.isEmailVerified());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void sendsGenericResetRequestWithoutRevealingUnknownOrGoogleAccounts() {
        when(userRepository.findByEmailIgnoreCase("unknown@example.test")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("google@example.test"))
                .thenReturn(Optional.of(user(12L, "google@example.test", "GOOGLE", true)));

        accountLifecycleService.requestPasswordReset("unknown@example.test");
        accountLifecycleService.requestPasswordReset("google@example.test");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(tokenRepository, never()).save(any(AccountActionToken.class));
    }

    @Test
    void issuesShortLivedResetTokenOnlyForVerifiedLocalAccounts() {
        User account = user(14L, "person@example.test", "LOCAL", true);
        when(userRepository.findByEmailIgnoreCase("person@example.test")).thenReturn(Optional.of(account));
        when(tokenRepository.findFirstByUser_IdAndPurposeOrderByCreatedAtDesc(
                14L, AccountActionTokenPurpose.PASSWORD_RESET)).thenReturn(Optional.empty());

        accountLifecycleService.requestPasswordReset("person@example.test");

        ArgumentCaptor<AccountActionToken> tokenCaptor = ArgumentCaptor.forClass(AccountActionToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        AccountActionToken token = tokenCaptor.getValue();
        assertEquals(AccountActionTokenPurpose.PASSWORD_RESET, token.getPurpose());
        assertEquals(token.getCreatedAt().plusMinutes(30), token.getExpiresAt());
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertTrue(mailCaptor.getValue().getText().contains("http://localhost:8080/password-reset?token="));
    }

    @Test
    void resetsPasswordAndConsumesResetToken() throws Exception {
        User account = user(13L, "person@example.test", "LOCAL", true);
        AccountActionToken token = token(account, AccountActionTokenPurpose.PASSWORD_RESET, LocalDateTime.now());
        when(tokenRepository.findByTokenHashAndPurposeAndConsumedAtIsNull(
                hash("reset-token"), AccountActionTokenPurpose.PASSWORD_RESET))
                .thenReturn(Optional.of(token), Optional.empty());
        when(tokenRepository.findByUser_IdAndPurposeAndConsumedAtIsNull(
                13L, AccountActionTokenPurpose.PASSWORD_RESET)).thenReturn(List.of(token));
        when(passwordEncoder.encode("a different password")).thenReturn("$2a$10$new-password-hash");

        accountLifecycleService.resetPassword("reset-token", "a different password");

        assertEquals("$2a$10$new-password-hash", account.getPassword());
        assertTrue(token.getConsumedAt() != null);
        verify(userRepository).save(account);
        verify(tokenRepository).saveAll(List.of(token));
        assertThrows(InvalidAccountActionTokenException.class,
                () -> accountLifecycleService.resetPassword("reset-token", "a different password"));
    }

    @Test
    void rejectsPasswordBeyondBcryptUtf8Limit() {
        String oversizedUtf8Password = "😀".repeat(20);

        assertThrows(IllegalArgumentException.class,
                () -> accountLifecycleService.resetPassword("unused", oversizedUtf8Password));

        verify(tokenRepository, never()).findByTokenHashAndPurposeAndConsumedAtIsNull(
                anyString(), eq(AccountActionTokenPurpose.PASSWORD_RESET));
    }

    @Test
    void logsMailFailureWithoutReturningOrPersistingRawToken() {
        when(userRepository.findByEmailIgnoreCase("person@example.test")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("correct horse battery")).thenReturn("$2a$10$encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(15L);
            return saved;
        });
        doThrow(new MailSendException("SMTP unavailable")).when(mailSender).send(any(SimpleMailMessage.class));

        accountLifecycleService.register("Person", "person@example.test", "correct horse battery");

        verify(tokenRepository).save(any(AccountActionToken.class));
    }

    private User user(Long id, String email, String provider, boolean emailVerified) {
        User user = new User();
        user.setId(id);
        user.setName("Person");
        user.setEmail(email);
        user.setProvider(provider);
        user.setRole("ROLE_USER");
        user.setEmailVerified(emailVerified);
        return user;
    }

    private AccountActionToken token(
            User user,
            AccountActionTokenPurpose purpose,
            LocalDateTime createdAt) {
        AccountActionToken token = new AccountActionToken();
        token.setUser(user);
        token.setPurpose(purpose);
        token.setTokenHash("a".repeat(64));
        token.setCreatedAt(createdAt);
        token.setExpiresAt(createdAt.plusHours(24));
        return token;
    }

    private String hash(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}
