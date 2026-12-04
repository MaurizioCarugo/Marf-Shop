package it.maurizioc.marf.service;

import java.security.Principal;
import java.util.NoSuchElementException;

import org.springframework.security.access.AccessDeniedException;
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
        String email = principal.getName().trim();
        return userRepository.findByEmail(email)
                .map(user -> user.getId())
                .orElseThrow(() -> new NoSuchElementException("Authenticated user not found: " + email));
    }
}
