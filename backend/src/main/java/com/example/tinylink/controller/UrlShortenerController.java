
package com.example.tinylink.controller;

import com.example.tinylink.dto.ShortenUrlRequest;
import com.example.tinylink.dto.ShortenUrlResponse;
import com.example.tinylink.dto.UrlAnalyticsResponse;
import com.example.tinylink.dto.UrlStatsResponse;
import com.example.tinylink.dto.UrlPageResponse;

import com.example.tinylink.service.RateLimitService;
import com.example.tinylink.service.UrlShortenerService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;
import java.util.Optional;

@RestController
@RequestMapping("/api")
@Slf4j
@RequiredArgsConstructor
public class UrlShortenerController {

    private final UrlShortenerService urlShortenerService;
    private final RateLimitService rateLimitService;

    // 1. Shorten URL
    @PostMapping("/shorten")
    public ResponseEntity<?> shortenUrl(
            @Valid @RequestBody ShortenUrlRequest request,
            HttpServletRequest httpRequest,
            Authentication authentication,
            @RequestHeader(value = "X-Guest-Id", required = false) String guestId
    ) {

        String clientIp = getClientIp(httpRequest);

        String email = isAuthenticated(authentication)
                ? authentication.getName()
                : null;

        // Returning an existing link is not a new creation, so do not
        // consume the user's rate-limit allowance for duplicate submissions.
        Optional<ShortenUrlResponse> existing =
                urlShortenerService.findExistingShortUrl(request, email, guestId);

        if (existing.isPresent()) {
            return ResponseEntity.ok(existing.get());
        }

        // Rate limiting applies to creation of new short links.
        if (!rateLimitService.isAllowed(clientIp)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of(
                            "error", "Rate limit exceeded",
                            "remainingRequests",
                            rateLimitService.getRemainingRequests(clientIp),
                            "timeUntilReset",
                            rateLimitService.getTimeUntilReset(clientIp)
                    ));
        }

        ShortenUrlResponse response =
                urlShortenerService.shortenUrl(request, clientIp, email, guestId);

        return ResponseEntity.ok(response);
    }

    // 2. Get logged-in user's URLs with pagination and sorting
    @GetMapping("/urls")

    public ResponseEntity<?> getMyUrls(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search
    ) {

        if (!isAuthenticated(authentication)) {
            return unauthorized();
        }

        // Validate pagination
        if (page < 0 || size < 1 || size > 100) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "error",
                            "page must be >= 0 and size must be between 1 and 100"
                    ));
        }

        // Default sorting: newest URLs first
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        UrlPageResponse response =
                urlShortenerService.getUserUrls(
                        authentication.getName(),
                        search,
                        pageable
                );

        return ResponseEntity.ok(response);
    }
    

    // 3. Redirect to original URL
    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirectToUrl(
            @PathVariable String shortCode,
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        String clientIp = getClientIp(request);
        String userAgent = request.getHeader("User-Agent");
        String referrer = request.getHeader("Referrer");

        Optional<String> originalUrl =
                urlShortenerService.getOriginalUrl(shortCode);

        if (originalUrl.isPresent()) {

            urlShortenerService.recordClick(
                    shortCode,
                    clientIp,
                    userAgent,
                    referrer
            );

            response.setHeader("Location", originalUrl.get());

            return ResponseEntity.status(HttpStatus.FOUND).build();

        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // 4. Get URL statistics
    @GetMapping("/stats/{shortCode}")
    public ResponseEntity<?> getUrlStats(
            @PathVariable String shortCode,
            Authentication authentication
    ) {

        if (!isAuthenticated(authentication)) {
            return unauthorized();
        }

        Optional<UrlStatsResponse> stats =
                urlShortenerService.getUrlStats(
                        shortCode,
                        authentication.getName()
                );

        if (stats.isPresent()) {
            return ResponseEntity.ok(stats.get());
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Short code not found"));
    }

    // 5. Get URL analytics
    @GetMapping("/analytics/{shortCode}")
    public ResponseEntity<?> getUrlAnalytics(
            @PathVariable String shortCode,
            Authentication authentication
    ) {

        if (!isAuthenticated(authentication)) {
            return unauthorized();
        }

        Optional<UrlAnalyticsResponse> analytics =
                urlShortenerService.getUrlAnalytics(
                        shortCode,
                        authentication.getName()
                );

        if (analytics.isPresent()) {
            return ResponseEntity.ok(analytics.get());
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Short code not found"));
    }

    // 6. Delete URL
    @DeleteMapping("/{shortCode}")
    public ResponseEntity<?> deleteUrl(
            @PathVariable String shortCode,
            Authentication authentication
    ) {

        if (!isAuthenticated(authentication)) {
            return unauthorized();
        }

        boolean deleted =
                urlShortenerService.deleteUrl(
                        shortCode,
                        authentication.getName()
                );

        if (deleted) {
            return ResponseEntity.ok(
                    Map.of("message", "URL deleted successfully")
            );
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Short code not found"));
    }

    // Check authentication
    private boolean isAuthenticated(Authentication authentication) {

        return authentication != null
                && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getPrincipal());
    }

    // Unauthorized response
    private ResponseEntity<Map<String, String>> unauthorized() {

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Authentication required"));
    }

    // Extract client IP
    private String getClientIp(HttpServletRequest httpRequest) {

        String xForwardedFor =
                httpRequest.getHeader("X-Forwarded-For");

        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }

        String xRealIp =
                httpRequest.getHeader("X-Real-IP");

        if (xRealIp != null && !xRealIp.isEmpty()) {
            return xRealIp;
        }

        return httpRequest.getRemoteAddr();
    }
}
