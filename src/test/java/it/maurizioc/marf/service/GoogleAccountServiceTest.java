package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GoogleAccountServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private GoogleAccountService googleAccountService;

    @Test
    void createsFirstGoogleAccountAsRegularUser() {
        when(userRepository.findByGoogleId("google-sub")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("new@example.test")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User account = googleAccountService.synchronizeAccount(
                "google-sub", "new@example.test", "New Customer", true);

        assertEquals("new@example.test", account.getEmail());
        assertEquals("New Customer", account.getName());
        assertEquals("GOOGLE", account.getProvider());
        assertEquals("google-sub", account.getGoogleId());
        assertEquals("ROLE_USER", account.getRole());
        assertTrue(account.isEmailVerified());
        assertNull(account.getPassword());
    }

    @Test
    void linksVerifiedEmailWithoutChangingExistingAccountRoleOrCredentials() {
        User existing = new User();
        existing.setId(5L);
        existing.setEmail("existing@example.test");
        existing.setProvider("LOCAL");
        existing.setPassword("$2a$10$bcrypt-hash");
        existing.setRole("ROLE_ADMIN");
        when(userRepository.findByGoogleId("google-sub")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("existing@example.test")).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);

        User linked = googleAccountService.synchronizeAccount(
                "google-sub", "existing@example.test", "Ignored Google Name", true);

        assertEquals(5L, linked.getId());
        assertEquals("ROLE_ADMIN", linked.getRole());
        assertEquals("LOCAL", linked.getProvider());
        assertEquals("$2a$10$bcrypt-hash", linked.getPassword());
        assertEquals("google-sub", linked.getGoogleId());
        assertTrue(linked.isEmailVerified());
    }

    @Test
    void rejectsUnverifiedEmailBeforeAccessingUserRepository() {
        assertThrows(OAuth2AuthenticationException.class, () -> googleAccountService.synchronizeAccount(
                "google-sub", "new@example.test", "New Customer", false));

        verify(userRepository, never()).findByGoogleId(any());
        verify(userRepository, never()).findByEmailIgnoreCase(any());
    }

    @Test
    void rejectsEmailAlreadyLinkedToAnotherGoogleSubject() {
        User existing = new User();
        existing.setId(8L);
        existing.setEmail("existing@example.test");
        existing.setGoogleId("other-sub");
        existing.setRole("ROLE_USER");
        when(userRepository.findByGoogleId("google-sub")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("existing@example.test")).thenReturn(Optional.of(existing));

        assertThrows(OAuth2AuthenticationException.class, () -> googleAccountService.synchronizeAccount(
                "google-sub", "existing@example.test", "Customer", true));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsEmailCollisionWhenGoogleSubjectAlreadyBelongsToAnotherAccount() {
        User linkedAccount = new User();
        linkedAccount.setId(5L);
        linkedAccount.setEmail("old@example.test");
        linkedAccount.setGoogleId("google-sub");
        linkedAccount.setRole("ROLE_USER");
        User conflictingAccount = new User();
        conflictingAccount.setId(8L);
        conflictingAccount.setEmail("new@example.test");
        when(userRepository.findByGoogleId("google-sub")).thenReturn(Optional.of(linkedAccount));
        when(userRepository.findByEmailIgnoreCase("new@example.test")).thenReturn(Optional.of(conflictingAccount));

        assertThrows(OAuth2AuthenticationException.class, () -> googleAccountService.synchronizeAccount(
                "google-sub", "new@example.test", "Customer", true));

        assertEquals("old@example.test", linkedAccount.getEmail());
        verify(userRepository, never()).save(any(User.class));
    }
}
