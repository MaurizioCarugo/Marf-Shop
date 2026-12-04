package it.maurizioc.marf.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import it.maurizioc.marf.config.SecurityConfig;
import it.maurizioc.marf.controller.auth.AccountAuthController;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.service.GoogleOidcUserService;
import it.maurizioc.marf.service.InvalidAccountActionTokenException;
import it.maurizioc.marf.service.LocalAccountLifecycleService;
import it.maurizioc.marf.service.LocalUserDetailsService;

@WebMvcTest(value = AccountAuthController.class, properties = {
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret",
        "spring.security.oauth2.client.registration.google.scope=openid,email,profile"
})
@Import({ SecurityConfig.class, LocalUserDetailsService.class, AccountAuthControllerTest.Dependencies.class })
class AccountAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LocalAccountLifecycleService accountLifecycleService;

    @Test
    void registrationIsPublicAndReturnsGenericAcceptedResponse() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Person","email":"person@example.test","password":"correct horse battery"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(
                        "If the address can be registered, verification instructions will be sent."));

        verify(accountLifecycleService).register(
                "Person", "person@example.test", "correct horse battery");
    }

    @Test
    void passwordResetRequestUsesGenericAcceptedResponse() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown@example.test\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(
                        "If a local account exists for the address, reset instructions will be sent."));

        verify(accountLifecycleService).requestPasswordReset("unknown@example.test");
    }

    @Test
    void verificationAndPasswordResetCompletionAcceptTokenPayloads() throws Exception {
        mockMvc.perform(post("/api/auth/verify-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"verification-token\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"reset-token\",\"newPassword\":\"a different long password\"}"))
                .andExpect(status().isNoContent());

        verify(accountLifecycleService).verifyEmail("verification-token");
        verify(accountLifecycleService).resetPassword("reset-token", "a different long password");
    }

    @Test
    void invalidTokenReturnsBadRequest() throws Exception {
        doThrow(new InvalidAccountActionTokenException())
                .when(accountLifecycleService).verifyEmail("expired-token");

        mockMvc.perform(post("/api/auth/verify-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"expired-token\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidRegistrationPayloadIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postEndpointsRemainProtectedByCsrf() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"person@example.test\"}"))
                .andExpect(status().isForbidden());
    }

    @TestConfiguration
    static class Dependencies {

        @Bean
        LocalAccountLifecycleService localAccountLifecycleService() {
            return mock(LocalAccountLifecycleService.class);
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
