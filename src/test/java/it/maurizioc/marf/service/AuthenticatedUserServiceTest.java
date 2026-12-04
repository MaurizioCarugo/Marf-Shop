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
}
