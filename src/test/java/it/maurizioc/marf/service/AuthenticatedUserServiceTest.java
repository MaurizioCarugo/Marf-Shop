package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthenticatedUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AuthenticatedUserService authenticatedUserService;

    @Test
    void resolvesTheAccountFromThePrincipalEmail() {
        Principal principal = () -> "shopper@example.test";
        User user = new User();
        user.setId(21L);
        when(userRepository.findByEmail("shopper@example.test")).thenReturn(Optional.of(user));

        assertEquals(21L, authenticatedUserService.requireUserId(principal));
        verify(userRepository).findByEmail("shopper@example.test");
    }

    @Test
    void doesNotFallBackToAClientSuppliedAccountWhenPrincipalIsUnknown() {
        Principal principal = () -> "unknown@example.test";
        when(userRepository.findByEmail("unknown@example.test")).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> authenticatedUserService.requireUserId(principal));
    }

    @Test
    void resolvesGoogleAccountByStableSubjectInsteadOfPrincipalName() {
        var now = java.time.Instant.now();
        var idToken = new OidcIdToken("token", now, now.plusSeconds(60), java.util.Map.of(
                "iss", "https://accounts.google.com",
                "sub", "google-sub",
                "aud", java.util.List.of("client"),
                "iat", now.getEpochSecond(),
                "exp", now.plusSeconds(60).getEpochSecond(),
                "email", "shopper@example.test"));
        var oidcUser = new DefaultOidcUser(
                java.util.List.of(new SimpleGrantedAuthority("ROLE_USER")), idToken);
        var principal = new OAuth2AuthenticationToken(oidcUser, oidcUser.getAuthorities(), "google");
        User user = new User();
        user.setId(34L);
        when(userRepository.findByGoogleId("google-sub")).thenReturn(Optional.of(user));

        assertEquals(34L, authenticatedUserService.requireUserId(principal));
        verify(userRepository).findByGoogleId("google-sub");
    }
}
