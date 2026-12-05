package it.maurizioc.marf.controller;

import java.nio.charset.StandardCharsets;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.maurizioc.marf.controller.auth.PasswordResetCompletionRequest;
import it.maurizioc.marf.controller.auth.PasswordResetRequest;
import it.maurizioc.marf.controller.auth.RegistrationRequest;
import it.maurizioc.marf.controller.auth.TokenRequest;
import it.maurizioc.marf.service.InvalidAccountActionTokenException;
import it.maurizioc.marf.service.LocalAccountLifecycleService;

@Controller
public class AccountPagesController {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final LocalAccountLifecycleService accountLifecycleService;

    public AccountPagesController(LocalAccountLifecycleService accountLifecycleService) {
        this.accountLifecycleService = accountLifecycleService;
    }

    @GetMapping("/register")
    public String registrationPage(Model model) {
        model.addAttribute("registration", new RegistrationRequest("", "", ""));
        return "account/register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registration") RegistrationRequest registration,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (exceedsBcryptLimit(registration.password())) {
            bindingResult.rejectValue("password", "password.byteLimit",
                    "La password non può superare 72 byte UTF-8.");
        }
        if (bindingResult.hasErrors()) {
            return "account/register";
        }

        accountLifecycleService.register(registration.name(), registration.email(), registration.password());
        redirectAttributes.addFlashAttribute("registrationSubmitted", true);
        return "redirect:/login";
    }

    @GetMapping("/account/verify")
    public String verificationPage(
            @RequestParam(required = false) String token,
            Model model) {
        model.addAttribute("tokenForm", new TokenRequest(token == null ? "" : token));
        return "account/verify";
    }

    @PostMapping("/account/verify")
    public String verifyEmail(
            @Valid @ModelAttribute("tokenForm") TokenRequest tokenForm,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "account/verify";
        }
        try {
            accountLifecycleService.verifyEmail(tokenForm.token());
        } catch (InvalidAccountActionTokenException exception) {
            bindingResult.rejectValue("token", "token.invalid",
                    "Il token non è valido, è scaduto o è già stato usato.");
            return "account/verify";
        }

        redirectAttributes.addFlashAttribute("emailVerified", true);
        return "redirect:/login";
    }

    @GetMapping("/password-reset")
    public String passwordResetPage(
            @RequestParam(required = false) String token,
            Model model) {
        model.addAttribute("requestForm", new PasswordResetRequest(""));
        model.addAttribute("completionForm",
                new PasswordResetCompletionRequest(token == null ? "" : token, ""));
        return "account/password-reset";
    }

    @PostMapping("/password-reset/request")
    public String requestPasswordReset(
            @Valid @ModelAttribute("requestForm") PasswordResetRequest request,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("completionForm", new PasswordResetCompletionRequest("", ""));
            return "account/password-reset";
        }
        accountLifecycleService.requestPasswordReset(request.email());
        return "redirect:/password-reset?requested";
    }

    @PostMapping("/password-reset/confirm")
    public String confirmPasswordReset(
            @Valid @ModelAttribute("completionForm") PasswordResetCompletionRequest completion,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (exceedsBcryptLimit(completion.newPassword())) {
            bindingResult.rejectValue("newPassword", "password.byteLimit",
                    "La password non può superare 72 byte UTF-8.");
        }
        if (bindingResult.hasErrors()) {
            model.addAttribute("requestForm", new PasswordResetRequest(""));
            return "account/password-reset";
        }
        try {
            accountLifecycleService.resetPassword(completion.token(), completion.newPassword());
        } catch (InvalidAccountActionTokenException exception) {
            bindingResult.rejectValue("token", "token.invalid",
                    "Il token non è valido, è scaduto o è già stato usato.");
            model.addAttribute("requestForm", new PasswordResetRequest(""));
            return "account/password-reset";
        }

        redirectAttributes.addFlashAttribute("passwordReset", true);
        return "redirect:/login";
    }

    private boolean exceedsBcryptLimit(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
    }
}
