package it.maurizioc.marf.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;

import it.maurizioc.marf.service.GoogleOidcUserService;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain applicationSecurity(
            HttpSecurity http,
            ObjectProvider<ClientRegistrationRepository> clientRegistrationRepository,
            ObjectProvider<GoogleOidcUserService> googleOidcUserService) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers(
                        "/basket", "/basket/**",
                        "/wishlist", "/wishlist/**",
                        "/orders", "/orders/**",
                        "/commissions", "/commissions/**").authenticated()
                .anyRequest().permitAll())
                .formLogin(form -> form
                        .loginPage("/login")
                        .permitAll())
                .logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .permitAll());
        if (clientRegistrationRepository.getIfAvailable() != null) {
            GoogleOidcUserService oidcUserService = googleOidcUserService.getIfAvailable();
            if (oidcUserService == null) {
                throw new IllegalStateException("Google OIDC user service is required when OAuth is configured");
            }
            http.oauth2Login(oauth2 -> oauth2
                    .loginPage("/login")
                    .userInfoEndpoint(userInfo -> userInfo.oidcUserService(oidcUserService)));
        }
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
