
package com.example.tinylink.service;

import com.example.tinylink.entity.UserEntity;
import com.example.tinylink.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public OAuth2User loadUser(OAuth2UserRequest request)
            throws OAuth2AuthenticationException {

        OAuth2User oauthUser = super.loadUser(request);

        String provider = request.getClientRegistration()
                .getRegistrationId().toUpperCase(Locale.ROOT);

        Map<String, Object> attributes = oauthUser.getAttributes();

        String providerId = String.valueOf(
                attributes.get(provider.equals("GOOGLE") ? "sub" : "id")
        );

        String email = (String) attributes.get("email");
        String name = (String) attributes.get("name");

        // GitHub may not return email in its user profile.
        if (provider.equals("GITHUB") &&
                (email == null || email.isBlank())) {

            try {
                List<Map> emails = RestClient.create()
                        .get()
                        .uri("https://api.github.com/user/emails")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + request.getAccessToken().getTokenValue()
                        )
                        .retrieve()
                        .body(List.class);

                if (emails != null) {
                    for (Map entry : emails) {
                        if (Boolean.TRUE.equals(entry.get("primary")) &&
                                Boolean.TRUE.equals(entry.get("verified"))) {

                            email = (String) entry.get("email");
                            break;
                        }
                    }
                }

            } catch (Exception exception) {
                throw oauthError("Unable to retrieve verified GitHub email.");
            }
        }

        if (providerId.equals("null") ||
                email == null || email.isBlank()) {

            throw oauthError("Provider did not return a valid account ID and email.");
        }

        email = email.trim().toLowerCase(Locale.ROOT);

        // First check whether this social account already exists.
        UserEntity user = userRepository
                .findByProviderAndProviderId(provider, providerId)
                .orElse(null);

        if (user == null) {

            // Do not automatically link a local account.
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

            // Save immediately and force SQL execution.
            userRepository.saveAndFlush(user);
        }

        return oauthUser;
    }

    private OAuth2AuthenticationException oauthError(String message) {
        return new OAuth2AuthenticationException(
                new OAuth2Error("invalid_user_info"),
                message
        );
    }
}
