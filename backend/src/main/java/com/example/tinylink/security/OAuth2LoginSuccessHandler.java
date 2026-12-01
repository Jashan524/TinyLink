
package com.example.tinylink.security;

import com.example.tinylink.entity.UserEntity;
import com.example.tinylink.repository.UserRepository;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler
        implements AuthenticationSuccessHandler {

    private static final Logger log =
            LoggerFactory.getLogger(OAuth2LoginSuccessHandler.class);

    private final UserRepository userRepository;
    private final JwtService jwtService;

    @Value("${tinylink.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {

        try {
            OAuth2AuthenticationToken oauthToken =
                    (OAuth2AuthenticationToken) authentication;

            OAuth2User oauthUser = oauthToken.getPrincipal();

            String provider = oauthToken
                    .getAuthorizedClientRegistrationId()
                    .toUpperCase(Locale.ROOT);

            Object id = oauthUser.getAttributes().get(
                    provider.equals("GOOGLE") ? "sub" : "id"
            );

            if (id == null) {
                redirectToError(response, 401,
                        "Unable to identify your OAuth account.");
                return;
            }

            String providerId = String.valueOf(id);

            UserEntity user = userRepository
                    .findByProviderAndProviderId(provider, providerId)
                    .orElse(null);

            if (user == null) {
                redirectToError(response, 401,
                        "Your account could not be found.");
                return;
            }

            var userDetails = User.withUsername(user.getEmail())
                    .password(user.getPassword() == null
                            ? ""
                            : user.getPassword())
                    .authorities("ROLE_USER")
                    .build();

            String token = jwtService.generateToken(userDetails);

            String redirectUrl = frontendUrl
                    + "/oauth2/callback#token="
                    + URLEncoder.encode(token, StandardCharsets.UTF_8);

            response.sendRedirect(redirectUrl);

        } catch (Exception ex) {
            log.error("OAuth2 login succeeded, but TinyLink login processing failed.", ex);

            if (!response.isCommitted()) {
                redirectToError(response, 500,
                        "We couldn't complete your login. Please try again.");
            }
        }
    }

    private void redirectToError(
            HttpServletResponse response,
            int status,
            String message
    ) throws IOException {

        String encodedMessage =
                URLEncoder.encode(message, StandardCharsets.UTF_8);

        response.sendRedirect(
                frontendUrl
                        + "/error?status=" + status
                        + "&type=oauth"
                        + "&message=" + encodedMessage
        );
    }
}
