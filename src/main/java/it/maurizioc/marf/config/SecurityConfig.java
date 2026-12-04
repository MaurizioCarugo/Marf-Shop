package it.maurizioc.marf.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain applicationSecurity(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                .requestMatchers(
                        "/basket", "/basket/**",
                        "/wishlist", "/wishlist/**",
                        "/orders", "/orders/**",
                        "/commissions", "/commissions/**").authenticated()
                .anyRequest().permitAll())
                .formLogin(Customizer.withDefaults());
        return http.build();
    }
}
