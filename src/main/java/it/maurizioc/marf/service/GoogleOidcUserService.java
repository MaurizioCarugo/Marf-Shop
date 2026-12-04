package it.maurizioc.marf.service;

import java.util.HashSet;
import java.util.Set;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import it.maurizioc.marf.model.User;

@Service
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final GoogleAccountService googleAccountService;
    private final OAuth2UserService<OidcUserRequest, OidcUser> delegate;

    @Autowired
    public GoogleOidcUserService(GoogleAccountService googleAccountService) {
        this(googleAccountService, new OidcUserService());
    }

    GoogleOidcUserService(
            GoogleAccountService googleAccountService,
            OAuth2UserService<OidcUserRequest, OidcUser> delegate) {
        this.googleAccountService = googleAccountService;
        this.delegate = delegate;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        if (!"google".equals(userRequest.getClientRegistration().getRegistrationId())) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("invalid_user_info_response"), "Only Google OIDC accounts are supported");
        }
        OidcUser oidcUser = delegate.loadUser(userRequest);
        String email = oidcUser.getEmail();
        Boolean emailVerified = oidcUser.getClaim("email_verified");
        User account = googleAccountService.synchronizeAccount(
                oidcUser.getSubject(),
                email,
                oidcUser.getFullName(),
                Boolean.TRUE.equals(emailVerified));

        Set<GrantedAuthority> authorities = new HashSet<>(oidcUser.getAuthorities());
        authorities.removeIf(authority -> authority.getAuthority().startsWith("ROLE_"));
        authorities.add(new SimpleGrantedAuthority(account.getRole()));
        return new DefaultOidcUser(authorities, oidcUser.getIdToken(), oidcUser.getUserInfo());
    }
}
