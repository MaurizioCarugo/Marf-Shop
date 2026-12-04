package it.maurizioc.marf.service;

import java.security.Principal;
import java.util.NoSuchElementException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import it.maurizioc.marf.repository.UserRepository;

@Service
public class AuthenticatedUserService {

    private final UserRepository userRepository;

    public AuthenticatedUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Long requireUserId(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new AccessDeniedException("An authenticated user is required");
        }
        if (principal instanceof Authentication authentication
                && authentication.getPrincipal() instanceof OidcUser oidcUser) {
            return userRepository.findByGoogleId(oidcUser.getSubject())
                    .map(user -> user.getId())
                    .orElseThrow(() -> new NoSuchElementException("Authenticated Google user not found"));
        }
        String email = principal.getName().trim();
        return userRepository.findByEmail(email)
                .map(user -> user.getId())
                .orElseThrow(() -> new NoSuchElementException("Authenticated user not found: " + email));
    }
}
