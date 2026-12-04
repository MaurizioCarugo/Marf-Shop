package it.maurizioc.marf.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import it.maurizioc.marf.config.SecurityConfig;
import it.maurizioc.marf.model.OrderStatus;
import it.maurizioc.marf.model.User;
import it.maurizioc.marf.service.AdminReportService;
import it.maurizioc.marf.service.GoogleOidcUserService;
import it.maurizioc.marf.service.LocalUserDetailsService;
import it.maurizioc.marf.repository.UserRepository;
import it.maurizioc.marf.service.OrderService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;
import it.maurizioc.marf.service.report.OrderReportRow;
import it.maurizioc.marf.service.report.SalesReportRow;
import it.maurizioc.marf.service.report.StockReportRow;

@WebMvcTest(value = { AdminController.class, AdminReportController.class }, properties = {
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret",
        "spring.security.oauth2.client.registration.google.scope=openid,email,profile"
})
@Import({SecurityConfig.class, LocalUserDetailsService.class, AdminSecurityTest.ControllerDependencies.class})
class AdminSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminReportService adminReportService;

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

        mockMvc.perform(get("/admin/reports/orders.csv"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/admin/reports/orders.csv").with(user("shopper").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanDownloadOrderReportAsCsvAttachment() throws Exception {
        OrderReportRow row = new OrderReportRow(
                17L,
                LocalDateTime.of(2026, 3, 1, 10, 30),
                "Doe; \"Jo\"\nSmith",
                "customer@example.test",
                OrderStatus.COMPLETED,
                "delivery",
                new BigDecimal("25.00"),
                2L);
        when(adminReportService.getOrders(null, null)).thenReturn(List.of(row));

        mockMvc.perform(get("/admin/reports/orders.csv").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(
                        "filename=\"orders.csv\"")))
                .andExpect(content().string(org.hamcrest.Matchers.startsWith("\uFEFF")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "\"Doe; \"\"Jo\"\"\nSmith\";customer@example.test")));
    }

    @Test
    void rejectsReversedReportDateRange() throws Exception {
        mockMvc.perform(get("/admin/reports/orders.csv")
                        .with(user("operator").roles("ADMIN"))
                        .param("from", "2026-03-31")
                        .param("to", "2026-03-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportsSalesAndCurrentStockCsvFiles() throws Exception {
        when(adminReportService.getSales(null, null)).thenReturn(List.of(
                new SalesReportRow(9L, "Alpine", "Small", 2L, new BigDecimal("39.90"), 1L)));
        when(adminReportService.getStock()).thenReturn(List.of(
                new StockReportRow(
                        3L, 9L, "Alpine", "Small", "sold", Instant.parse("2026-03-01T10:00:00Z"), 12L)));

        mockMvc.perform(get("/admin/reports/sales.csv").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(
                        "filename=\"sales.csv\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "9;Alpine;Small;2;39.90;1\r\n")));

        mockMvc.perform(get("/admin/reports/stock.csv").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(
                        "filename=\"stock.csv\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "3;9;Alpine;Small;sold;2026-03-01T10:00:00Z;12\r\n")));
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
        when(userRepository.findByEmailIgnoreCase("shopper@example.test")).thenReturn(java.util.Optional.of(user));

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
        AdminReportService adminReportService() {
            return mock(AdminReportService.class);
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
