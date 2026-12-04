package it.maurizioc.marf.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import it.maurizioc.marf.config.SecurityConfig;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.service.GoogleOidcUserService;
import it.maurizioc.marf.service.LocalUserDetailsService;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.service.OrderService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;

@WebMvcTest(value = AdminController.class, properties = {
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret",
        "spring.security.oauth2.client.registration.google.scope=openid,email,profile"
})
@Import({SecurityConfig.class, LocalUserDetailsService.class, AdminSecurityTest.ControllerDependencies.class})
class AdminSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Test
    void adminRoutesRequireAdminRole() throws Exception {
        mockMvc.perform(get("/admin/unmapped"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/admin/unmapped").with(user("shopper").roles("USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/unmapped").with(user("operator").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void generatedLoginPageOffersGoogleWhenClientCredentialsAreConfigured() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.containsString("/oauth2/authorization/google")));
    }

    @Test
    void localFormLoginAuthenticatesAgainstDatabaseBcryptHash() throws Exception {
        User user = new User();
        user.setEmail("shopper@example.test");
        user.setPassword(passwordEncoder.encode("local-password"));
        user.setProvider("LOCAL");
        user.setRole("ROLE_USER");
        when(userRepository.findByEmail("shopper@example.test")).thenReturn(java.util.Optional.of(user));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "shopper@example.test")
                        .param("password", "local-password"))
                .andExpect(status().is3xxRedirection());
    }

    @TestConfiguration
    static class ControllerDependencies {

        @Bean
        ProductService productService() {
            return mock(ProductService.class);
        }

        @Bean
        StockService stockService() {
            return mock(StockService.class);
        }

        @Bean
        OrderService orderService() {
            return mock(OrderService.class);
        }

        @Bean
        GoogleOidcUserService googleOidcUserService() {
            return mock(GoogleOidcUserService.class);
        }

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }
    }
}
