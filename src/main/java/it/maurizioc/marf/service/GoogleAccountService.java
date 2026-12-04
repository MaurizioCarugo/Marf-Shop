package it.maurizioc.marf.service;

import java.time.LocalDateTime;
import java.util.Set;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.UserRepository;

@Service
public class GoogleAccountService {

    private static final Set<String> SUPPORTED_ROLES = Set.of("ROLE_USER", "ROLE_ADMIN");

    private final UserRepository userRepository;

    public GoogleAccountService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public User synchronizeAccount(String subject, String email, String name, boolean emailVerified) {
        if (subject == null || subject.isBlank() || email == null || email.isBlank() || !emailVerified) {
            throw authenticationFailure("Google must provide a subject and verified email");
        }

        String normalizedEmail = email.trim();
        User linkedAccount = userRepository.findByGoogleId(subject)
                .orElse(null);
        if (linkedAccount != null) {
            ensureSupportedRole(linkedAccount);
            userRepository.findByEmailIgnoreCase(normalizedEmail)
                    .filter(existing -> !existing.getId().equals(linkedAccount.getId()))
                    .ifPresent(existing -> {
                        throw authenticationFailure("Google email is already assigned to another account");
                    });
            linkedAccount.setEmail(normalizedEmail);
            linkedAccount.setEmailVerified(true);
            return userRepository.save(linkedAccount);
        }

        User existingAccount = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElse(null);
        if (existingAccount != null) {
            ensureSupportedRole(existingAccount);
            if (existingAccount.getGoogleId() != null && !existingAccount.getGoogleId().isBlank()) {
                throw authenticationFailure("Google account does not match the linked account");
            }
            existingAccount.setGoogleId(subject);
            existingAccount.setEmailVerified(true);
            return userRepository.save(existingAccount);
        }

        User newAccount = new User();
        newAccount.setName(name == null || name.isBlank() ? normalizedEmail : name.trim());
        newAccount.setEmail(normalizedEmail);
        newAccount.setProvider("GOOGLE");
        newAccount.setGoogleId(subject);
        newAccount.setRole("ROLE_USER");
        newAccount.setEmailVerified(true);
        newAccount.setCreatedAt(LocalDateTime.now());
        return userRepository.save(newAccount);
    }

    private void ensureSupportedRole(User user) {
        if (!SUPPORTED_ROLES.contains(user.getRole())) {
            throw authenticationFailure("Account has an unsupported role");
        }
    }

    private OAuth2AuthenticationException authenticationFailure(String message) {
        return new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info_response"), message);
    }
}
