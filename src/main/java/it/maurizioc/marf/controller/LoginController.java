package it.maurizioc.marf.controller;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    private final ObjectProvider<ClientRegistrationRepository> clientRegistrations;

    public LoginController(ObjectProvider<ClientRegistrationRepository> clientRegistrations) {
        this.clientRegistrations = clientRegistrations;
    }

    @GetMapping("/login")
    public String login(Model model) {
        ClientRegistrationRepository repository = clientRegistrations.getIfAvailable();
        boolean googleLoginEnabled = repository != null && repository.findByRegistrationId("google") != null;
        model.addAttribute("googleLoginEnabled", googleLoginEnabled);
        return "login";
    }
}
