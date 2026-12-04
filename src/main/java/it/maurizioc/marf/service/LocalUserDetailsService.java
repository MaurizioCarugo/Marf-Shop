package it.maurizioc.marf.service;

import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import it.maurizioc.marf.model.User;
import it.maurizioc.marf.repository.UserRepository;

@Service
public class LocalUserDetailsService implements UserDetailsService {

    private static final Set<String> SUPPORTED_ROLES = Set.of("ROLE_USER", "ROLE_ADMIN");
    private static final Pattern BCRYPT_HASH = Pattern.compile(
            "^\\$2[aby]\\$(0[4-9]|[12][0-9]|3[01])\\$[./A-Za-z0-9]{53}$");

    private final UserRepository userRepository;

    public LocalUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (!SUPPORTED_ROLES.contains(user.getRole())) {
            throw new UsernameNotFoundException("User has an unsupported role");
        }

        String password = user.getPassword() == null ? "" : user.getPassword();
        boolean localAccountWithBcryptPassword = "LOCAL".equals(user.getProvider())
                && user.isEmailVerified()
                && BCRYPT_HASH.matcher(password).matches();
        return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                .password(password)
                .authorities(user.getRole())
                .disabled(!localAccountWithBcryptPassword)
                .build();
    }
}
