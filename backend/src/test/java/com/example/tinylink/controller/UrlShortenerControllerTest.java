
package com.example.tinylink.controller;

import com.example.tinylink.dto.ShortenUrlRequest;
import com.example.tinylink.dto.ShortenUrlResponse;
import com.example.tinylink.dto.UrlAnalyticsResponse;
import com.example.tinylink.dto.UrlStatsResponse;
import com.example.tinylink.security.CustomUserDetailsService;
import com.example.tinylink.security.JwtService;
import com.example.tinylink.service.RateLimitService;
import com.example.tinylink.service.UrlShortenerService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UrlShortenerController.class)
@AutoConfigureMockMvc(addFilters = false)
class UrlShortenerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlShortenerService urlShortenerService;

    @MockitoBean
    private RateLimitService rateLimitService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    // Mock added to fix the missing JwtService bean error
    @MockitoBean
    private JwtService jwtService;

    private static final String CLIENT_IP = "127.0.0.1";
    private static final String SHORT_CODE = "abc123";
    private static final String ORIGINAL_URL = "https://www.google.com";

    // --------------------------------------------------
    // SHORTEN URL TESTS
    // --------------------------------------------------

    @Test
    void shortenUrl_shouldReturn200_whenRequestIsValid() throws Exception {

        when(rateLimitService.isAllowed(CLIENT_IP)).thenReturn(true);

        ShortenUrlResponse response = ShortenUrlResponse.builder()
                .shortUrl("http://localhost:8080/api/" + SHORT_CODE)
                .shortCode(SHORT_CODE)
                .originalUrl(ORIGINAL_URL)
                .createdAt(LocalDateTime.now())
                .build();

        when(urlShortenerService.shortenUrl(
                any(ShortenUrlRequest.class),
                eq(CLIENT_IP),
                isNull()
        )).thenReturn(response);

        mockMvc.perform(post("/api/shorten")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalUrl": "https://www.google.com",
                                  "customAlias": "abc123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value(SHORT_CODE))
                .andExpect(jsonPath("$.originalUrl").value(ORIGINAL_URL))
                .andExpect(jsonPath("$.shortUrl")
                        .value("http://localhost:8080/api/abc123"));

        verify(urlShortenerService).shortenUrl(
                any(ShortenUrlRequest.class),
                eq(CLIENT_IP),
                isNull()
        );
    }

    @Test
    void shortenUrl_shouldReturn400_whenOriginalUrlIsMissing() throws Exception {

        mockMvc.perform(post("/api/shorten")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customAlias": "abc123"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(urlShortenerService);
    }

    @Test
    void shortenUrl_shouldReturn400_whenUrlDoesNotStartWithHttpOrHttps()
            throws Exception {

        mockMvc.perform(post("/api/shorten")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalUrl": "google.com"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(urlShortenerService);
    }

    @Test
    void shortenUrl_shouldReturn429_whenRateLimitIsExceeded() throws Exception {

        when(rateLimitService.isAllowed(CLIENT_IP)).thenReturn(false);
        when(rateLimitService.getRemainingRequests(CLIENT_IP)).thenReturn(0);
        when(rateLimitService.getTimeUntilReset(CLIENT_IP)).thenReturn(30L);

        mockMvc.perform(post("/api/shorten")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalUrl": "https://www.google.com"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("Rate limit exceeded"))
                .andExpect(jsonPath("$.remainingRequests").value(0))
                .andExpect(jsonPath("$.timeUntilReset").value(30));

        verifyNoInteractions(urlShortenerService);
    }

    // --------------------------------------------------
    // REDIRECT TESTS
    // --------------------------------------------------

    @Test
    void redirect_shouldReturn302_whenShortCodeExists() throws Exception {

        when(urlShortenerService.getOriginalUrl(SHORT_CODE))
                .thenReturn(Optional.of(ORIGINAL_URL));

        mockMvc.perform(get("/api/{shortCode}", SHORT_CODE)
                        .header("User-Agent", "JUnit")
                        .header("Referrer", "https://example.org"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", ORIGINAL_URL));

        verify(urlShortenerService).recordClick(
                eq(SHORT_CODE),
                eq(CLIENT_IP),
                eq("JUnit"),
                eq("https://example.org")
        );
    }

    @Test
    void redirect_shouldReturn404_whenShortCodeDoesNotExist() throws Exception {

        when(urlShortenerService.getOriginalUrl("missing"))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/missing"))
                .andExpect(status().isNotFound());

        verify(urlShortenerService, never())
                .recordClick(anyString(), anyString(), any(), any());
    }

    // --------------------------------------------------
    // STATS OWNERSHIP TESTS
    // --------------------------------------------------

    @Test
    void getStats_shouldReturn200_whenAuthenticatedUserOwnsUrl()
            throws Exception {

        UrlStatsResponse stats = UrlStatsResponse.builder()
                .shortCode(SHORT_CODE)
                .originalUrl(ORIGINAL_URL)
                .clickCount(4)
                .createdAt(LocalDateTime.now())
                .isActive(true)
                .createdBy("userA@example.com")
                .build();

        when(urlShortenerService.getUrlStats(
                SHORT_CODE,
                "userA@example.com"
        )).thenReturn(Optional.of(stats));

        mockMvc.perform(get("/api/stats/{shortCode}", SHORT_CODE)
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value(SHORT_CODE))
                .andExpect(jsonPath("$.createdBy")
                        .value("userA@example.com"));
    }

    @Test
    void getStats_shouldReturn403_whenUserDoesNotOwnUrl()
            throws Exception {

        when(urlShortenerService.getUrlStats(
                SHORT_CODE,
                "userA@example.com"
        )).thenThrow(
                new AccessDeniedException("You are not the owner of this URL")
        );

        mockMvc.perform(get("/api/stats/{shortCode}", SHORT_CODE)
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void getStats_shouldReturn404_whenShortCodeDoesNotExist()
            throws Exception {

        when(urlShortenerService.getUrlStats(
                "missing",
                "userA@example.com"
        )).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/stats/missing")
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error")
                        .value("Short code not found"));
    }

    @Test
    void getStats_shouldReturn401_whenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(get("/api/stats/{shortCode}", SHORT_CODE))
                .andExpect(status().isUnauthorized());
    }

    // --------------------------------------------------
    // ANALYTICS OWNERSHIP TESTS
    // --------------------------------------------------

    @Test
    void getAnalytics_shouldReturn200_whenAuthenticatedUserOwnsUrl()
            throws Exception {

        UrlAnalyticsResponse analytics = UrlAnalyticsResponse.builder()
                .shortCode(SHORT_CODE)
                .originalUrl(ORIGINAL_URL)
                .totalClicks(4)
                .recentClicks(java.util.List.of())
                .clicksByReferrer(Map.of())
                .clicksByHour(Map.of())
                .clicksByDay(Map.of())
                .build();

        when(urlShortenerService.getUrlAnalytics(
                SHORT_CODE,
                "userA@example.com"
        )).thenReturn(Optional.of(analytics));

        mockMvc.perform(get("/api/analytics/{shortCode}", SHORT_CODE)
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value(SHORT_CODE))
                .andExpect(jsonPath("$.totalClicks").value(4));
    }

    @Test
    void getAnalytics_shouldReturn403_whenUserDoesNotOwnUrl()
            throws Exception {

        when(urlShortenerService.getUrlAnalytics(
                SHORT_CODE,
                "userA@example.com"
        )).thenThrow(
                new AccessDeniedException("You are not the owner of this URL")
        );

        mockMvc.perform(get("/api/analytics/{shortCode}", SHORT_CODE)
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAnalytics_shouldReturn404_whenShortCodeDoesNotExist()
            throws Exception {

        when(urlShortenerService.getUrlAnalytics(
                "missing",
                "userA@example.com"
        )).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/analytics/missing")
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error")
                        .value("Short code not found"));
    }

    @Test
    void getAnalytics_shouldReturn401_whenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(get("/api/analytics/{shortCode}", SHORT_CODE))
                .andExpect(status().isUnauthorized());
    }

    // --------------------------------------------------
    // DELETE OWNERSHIP TESTS
    // --------------------------------------------------

    @Test
    void deleteUrl_shouldReturn200_whenAuthenticatedUserOwnsUrl()
            throws Exception {

        when(urlShortenerService.deleteUrl(
                SHORT_CODE,
                "userA@example.com"
        )).thenReturn(true);

        mockMvc.perform(delete("/api/{shortCode}", SHORT_CODE)
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("URL deleted successfully"));
    }

    @Test
    void deleteUrl_shouldReturn403_whenUserDoesNotOwnUrl()
            throws Exception {

        when(urlShortenerService.deleteUrl(
                SHORT_CODE,
                "userA@example.com"
        )).thenThrow(
                new AccessDeniedException("You are not the owner of this URL")
        );

        mockMvc.perform(delete("/api/{shortCode}", SHORT_CODE)
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteUrl_shouldReturn404_whenShortCodeDoesNotExist()
            throws Exception {

        when(urlShortenerService.deleteUrl(
                "missing",
                "userA@example.com"
        )).thenReturn(false);

        mockMvc.perform(delete("/api/missing")
                        .principal(authenticatedUser("userA@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error")
                        .value("Short code not found"));
    }

    @Test
    void deleteUrl_shouldReturn401_whenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(delete("/api/{shortCode}", SHORT_CODE))
                .andExpect(status().isUnauthorized());
    }

    // --------------------------------------------------
    // TEST HELPER
    // --------------------------------------------------

    private UsernamePasswordAuthenticationToken authenticatedUser(String email) {

        return new UsernamePasswordAuthenticationToken(
                email,
                "test-password",
                java.util.List.of()
        );
    }
}
