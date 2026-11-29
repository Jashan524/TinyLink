
package com.example.tinylink.service;

import com.example.tinylink.entity.UserEntity;
import com.example.tinylink.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CustomOidcUserService extends OidcUserService {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public OidcUser loadUser(OidcUserRequest request)
            throws OAuth2AuthenticationException {

        OidcUser oidcUser = super.loadUser(request);

        String provider = "GOOGLE";
        String providerId = oidcUser.getSubject();
        String email = oidcUser.getEmail();
        String name = oidcUser.getFullName();

        if (providerId == null || providerId.isBlank()
                || email == null || email.isBlank()) {
            throw oauthError("Google did not return a valid user ID or email.");
        }

        // Google accounts should have a verified email.
        Object emailVerified = oidcUser.getClaims().get("email_verified");

        if (!Boolean.TRUE.equals(emailVerified)) {
            throw oauthError("Your Google email address is not verified.");
        }

        email = email.trim().toLowerCase(Locale.ROOT);

        UserEntity user = userRepository
                .findByProviderAndProviderId(provider, providerId)
                .orElse(null);

        if (user == null) {

            // Do not silently link a Google account to a local account.
            if (userRepository.existsByEmail(email)) {
                throw oauthError(
                        "An account already exists with this email. Please use your existing login method."
                );
            }

            user = new UserEntity();
            user.setName(
                    name == null || name.isBlank() ? email : name
            );
            user.setEmail(email);
            user.setPassword(null);
            user.setProvider(provider);
            user.setProviderId(providerId);

            userRepository.saveAndFlush(user);
        }

        return oidcUser;
    }

    private OAuth2AuthenticationException oauthError(String message) {
        return new OAuth2AuthenticationException(
                new OAuth2Error("invalid_user_info"),
                message
        );
    }
}
