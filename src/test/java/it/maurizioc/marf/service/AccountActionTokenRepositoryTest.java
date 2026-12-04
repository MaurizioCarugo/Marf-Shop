package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.AccountActionToken;
import it.maurizioc.marf.model.AccountActionTokenPurpose;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.AccountActionTokenRepository;
import it.maurizioc.marf.repository.UserRepository;

@SpringBootTest
@Transactional
class AccountActionTokenRepositoryTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccountActionTokenRepository tokenRepository;

    @Test
    void persistsTokenPurposeAndConsumptionState() {
        User user = new User();
        user.setName("Token Test");
        user.setEmail("token-" + UUID.randomUUID() + "@example.test");
        user.setEmailVerified(false);
        user = userRepository.save(user);

        LocalDateTime now = LocalDateTime.now();
        AccountActionToken token = new AccountActionToken();
        token.setUser(user);
        token.setPurpose(AccountActionTokenPurpose.EMAIL_VERIFICATION);
        token.setTokenHash(UUID.randomUUID().toString().replace("-", "").repeat(2));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plusHours(24));
        tokenRepository.save(token);
        entityManager.flush();
        entityManager.clear();

        AccountActionToken loaded = tokenRepository
                .findByTokenHashAndPurposeAndConsumedAtIsNull(
                        token.getTokenHash(), AccountActionTokenPurpose.EMAIL_VERIFICATION)
                .orElseThrow();
        assertEquals(user.getId(), loaded.getUser().getId());
        assertEquals(AccountActionTokenPurpose.EMAIL_VERIFICATION, loaded.getPurpose());
        assertTrue(loaded.getExpiresAt().isAfter(loaded.getCreatedAt()));

        loaded.setConsumedAt(LocalDateTime.now());
        tokenRepository.save(loaded);
        entityManager.flush();
        entityManager.clear();

        assertTrue(tokenRepository.findByTokenHashAndPurposeAndConsumedAtIsNull(
                token.getTokenHash(), AccountActionTokenPurpose.EMAIL_VERIFICATION).isEmpty());
    }

    @Test
    void newUserDefaultsToVerifiedForExistingAccountCompatibility() {
        User user = new User();
        user.setName("Legacy Account");
        user.setEmail("legacy-" + UUID.randomUUID() + "@example.test");
        User saved = userRepository.save(user);

        assertTrue(saved.isEmailVerified());
    }
}
