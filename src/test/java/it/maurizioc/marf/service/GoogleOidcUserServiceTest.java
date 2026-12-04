package it.maurizioc.marf.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import it.maurizioc.marf.model.User;

class GoogleOidcUserServiceTest {

    @Test
    void replacesProviderRolesWithPersistedAccountRole() {
        GoogleAccountService accountService = mock(GoogleAccountService.class);
        @SuppressWarnings("unchecked")
        OAuth2UserService<OidcUserRequest, OidcUser> delegate = mock(OAuth2UserService.class);
        OidcUser providerUser = oidcUser(true);
        OidcUserRequest request = request();
        User account = new User();
        account.setRole("ROLE_USER");
        when(delegate.loadUser(request)).thenReturn(providerUser);
        when(accountService.synchronizeAccount("google-sub", "person@example.test", "Person", true))
                .thenReturn(account);

        OidcUser result = new GoogleOidcUserService(accountService, delegate).loadUser(request);

        assertTrue(result.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_USER")));
        assertFalse(result.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
        verify(accountService).synchronizeAccount("google-sub", "person@example.test", "Person", true);
    }

    @Test
    void passesUnverifiedEmailAsUnverifiedToAccountPolicy() {
        GoogleAccountService accountService = mock(GoogleAccountService.class);
        @SuppressWarnings("unchecked")
        OAuth2UserService<OidcUserRequest, OidcUser> delegate = mock(OAuth2UserService.class);
        OidcUser providerUser = oidcUser(false);
        OidcUserRequest request = request();
        when(delegate.loadUser(request)).thenReturn(providerUser);
        when(accountService.synchronizeAccount("google-sub", "person@example.test", "Person", false))
                .thenThrow(new OAuth2AuthenticationException(
                        new OAuth2Error("invalid_user_info_response"), "Email must be verified"));

        org.junit.jupiter.api.Assertions.assertThrows(
                OAuth2AuthenticationException.class,
                () -> new GoogleOidcUserService(accountService, delegate).loadUser(request));

        verify(accountService).synchronizeAccount("google-sub", "person@example.test", "Person", false);
    }

    private OidcUser oidcUser(boolean verified) {
        Instant now = Instant.now();
        Map<String, Object> claims = Map.of(
                "iss", "https://accounts.google.com",
                "sub", "google-sub",
                "aud", List.of("client-id"),
                "iat", now.getEpochSecond(),
                "exp", now.plusSeconds(300).getEpochSecond(),
                "email", "person@example.test",
                "email_verified", verified,
                "name", "Person");
        OidcIdToken idToken = new OidcIdToken("id-token", now, now.plusSeconds(300), claims);
        OidcUserInfo userInfo = new OidcUserInfo(Map.of(
                "sub", "google-sub",
                "email", "person@example.test",
                "email_verified", verified,
                "name", "Person"));
        return new DefaultOidcUser(List.of(
                new SimpleGrantedAuthority("SCOPE_openid"),
                new SimpleGrantedAuthority("ROLE_ADMIN")), idToken, userInfo);
    }

    private OidcUserRequest request() {
        OidcUserRequest request = mock(OidcUserRequest.class);
        ClientRegistration registration = ClientRegistration.withRegistrationId("google")
                .clientId("client-id")
                .clientSecret("client-secret")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .userInfoUri("https://openidconnect.googleapis.com/v1/userinfo")
                .userNameAttributeName("sub")
                .clientName("Google")
                .scope("openid", "email", "profile")
                .build();
        when(request.getClientRegistration()).thenReturn(registration);
        return request;
    }
}
