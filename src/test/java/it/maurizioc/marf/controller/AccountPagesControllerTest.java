package it.maurizioc.marf.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import it.maurizioc.marf.config.SecurityConfig;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.service.InvalidAccountActionTokenException;
import it.maurizioc.marf.service.LocalAccountLifecycleService;
import it.maurizioc.marf.service.LocalUserDetailsService;

@WebMvcTest(AccountPagesController.class)
@Import({ SecurityConfig.class, LocalUserDetailsService.class, AccountPagesControllerTest.Dependencies.class })
class AccountPagesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LocalAccountLifecycleService accountLifecycleService;

    @Test
    void rendersRegistrationVerificationAndResetPages() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Crea un account")));

        mockMvc.perform(get("/account/verify").param("token", "verification-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("verification-token")));

        mockMvc.perform(get("/password-reset").param("token", "reset-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("reset-token")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Invia link di reset")));
    }

    @Test
    void registrationUsesExistingLifecycleAndRedirectsToLogin() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "Persona")
                        .param("email", "person@example.test")
                        .param("password", "correct horse battery"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/login"))
                .andExpect(flash().attribute("registrationSubmitted", true));

        verify(accountLifecycleService).register(
                "Persona", "person@example.test", "correct horse battery");
    }

    @Test
    void verificationAndPasswordResetUseCsrfProtectedBrowserPosts() throws Exception {
        mockMvc.perform(post("/account/verify")
                        .with(csrf())
                        .param("token", "verification-token"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/login"))
                .andExpect(flash().attribute("emailVerified", true));
        verify(accountLifecycleService).verifyEmail("verification-token");

        mockMvc.perform(post("/password-reset/request")
                        .with(csrf())
                        .param("email", "person@example.test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/password-reset?requested"));
        verify(accountLifecycleService).requestPasswordReset("person@example.test");

        mockMvc.perform(post("/password-reset/confirm")
                        .with(csrf())
                        .param("token", "reset-token")
                        .param("newPassword", "a different long password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/login"))
                .andExpect(flash().attribute("passwordReset", true));
        verify(accountLifecycleService).resetPassword("reset-token", "a different long password");
    }

    @Test
    void invalidVerificationTokenReturnsAnActionableFormError() throws Exception {
        doThrow(new InvalidAccountActionTokenException())
                .when(accountLifecycleService).verifyEmail("expired-token");

        mockMvc.perform(post("/account/verify")
                        .with(csrf())
                        .param("token", "expired-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Il token non è valido, è scaduto o è già stato usato.")));
    }

    @Test
    void resetPageKeepsBothFormsWhenRequestIsInvalidOrTokenExpired() throws Exception {
        mockMvc.perform(post("/password-reset/request")
                        .with(csrf())
                        .param("email", "not-an-email"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Invia link di reset")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Aggiorna password")));

        doThrow(new InvalidAccountActionTokenException())
                .when(accountLifecycleService).resetPassword("expired-token", "a different long password");
        mockMvc.perform(post("/password-reset/confirm")
                        .with(csrf())
                        .param("token", "expired-token")
                        .param("newPassword", "a different long password"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Il token non è valido, è scaduto o è già stato usato.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Invia link di reset")));
    }

    @TestConfiguration
    static class Dependencies {

        @Bean
        LocalAccountLifecycleService accountLifecycleService() {
            return mock(LocalAccountLifecycleService.class);
        }

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }
    }
}
