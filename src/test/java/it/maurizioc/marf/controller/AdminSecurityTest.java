package it.maurizioc.marf.controller;

import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import it.maurizioc.marf.config.SecurityConfig;
import it.maurizioc.marf.service.OrderService;
import it.maurizioc.marf.service.ProductService;
import it.maurizioc.marf.service.StockService;

@WebMvcTest(AdminController.class)
@Import({SecurityConfig.class, AdminSecurityTest.ControllerDependencies.class})
class AdminSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void adminRoutesRequireAdminRole() throws Exception {
        mockMvc.perform(get("/admin/unmapped"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/admin/unmapped").with(user("shopper").roles("USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/unmapped").with(user("operator").roles("ADMIN")))
                .andExpect(status().isNotFound());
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
    }
}
