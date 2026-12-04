package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class LocalUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private LocalUserDetailsService localUserDetailsService;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void enablesLocalAccountWithBcryptHashAndPersistedRole() {
        User user = new User();
        user.setEmail("admin@example.test");
        user.setPassword(passwordEncoder.encode("correct-password"));
        user.setProvider("LOCAL");
        user.setRole("ROLE_ADMIN");
        when(userRepository.findByEmailIgnoreCase("admin@example.test")).thenReturn(Optional.of(user));

        UserDetails details = localUserDetailsService.loadUserByUsername("admin@example.test");

        assertTrue(details.isEnabled());
        assertTrue(passwordEncoder.matches("correct-password", details.getPassword()));
        assertTrue(details.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    void disablesLocalAccountWithLegacyPlaintextPassword() {
        User user = new User();
        user.setEmail("legacy@example.test");
        user.setPassword("old-plaintext");
        user.setProvider("LOCAL");
        user.setRole("ROLE_USER");
        when(userRepository.findByEmailIgnoreCase("legacy@example.test")).thenReturn(Optional.of(user));

        UserDetails details = localUserDetailsService.loadUserByUsername("legacy@example.test");

        assertFalse(details.isEnabled());
    }

    @Test
    void disablesGoogleOnlyAccountFromLocalFormLogin() {
        User user = new User();
        user.setEmail("google@example.test");
        user.setProvider("GOOGLE");
        user.setRole("ROLE_USER");
        when(userRepository.findByEmailIgnoreCase("google@example.test")).thenReturn(Optional.of(user));

        UserDetails details = localUserDetailsService.loadUserByUsername("google@example.test");

        assertFalse(details.isEnabled());
    }

    @Test
    void disablesLocalAccountUntilEmailIsVerified() {
        User user = new User();
        user.setEmail("pending@example.test");
        user.setPassword(passwordEncoder.encode("correct-password"));
        user.setProvider("LOCAL");
        user.setRole("ROLE_USER");
        user.setEmailVerified(false);
        when(userRepository.findByEmailIgnoreCase("pending@example.test")).thenReturn(Optional.of(user));

        UserDetails details = localUserDetailsService.loadUserByUsername("pending@example.test");

        assertFalse(details.isEnabled());
    }
}
