
package com.example.tinylink.service;

import com.example.tinylink.dto.ClickEventResponse;
import com.example.tinylink.dto.ShortenUrlRequest;
import com.example.tinylink.dto.ShortenUrlResponse;
import com.example.tinylink.dto.UrlAnalyticsResponse;
import com.example.tinylink.dto.UrlStatsResponse;
import com.example.tinylink.dto.UrlListItemResponse;
import com.example.tinylink.dto.UrlPageResponse;
import com.example.tinylink.entity.ClickEventEntity;
import com.example.tinylink.entity.UrlEntity;
import com.example.tinylink.entity.UserEntity;
import com.example.tinylink.repository.ClickEventRepository;
import com.example.tinylink.repository.UrlRepository;
import com.example.tinylink.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.net.URI;
import java.security.SecureRandom;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UrlShortenerService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final UrlRepository urlRepository;
    private final ClickEventRepository clickEventRepository;
    private final UserRepository userRepository;

    @Value("${tinylink.base-url}")
    private String baseUrl;

    @Value("${tinylink.short-code.length}")
    private int shortCodeLength;

    @Value("${tinylink.short-code.max-attempts}")
    private int maxGenerationAttempts;

    @Value("${tinylink.cache.ttl-minutes}")
    private int cacheTtlMinutes;

    private static final String BASE_62_CHARS =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration URL_LOCK_TTL = Duration.ofSeconds(60);
    private static final long URL_LOCK_WAIT_MILLIS = 2_000L;
    private static final long URL_LOCK_RETRY_MILLIS = 50L;
    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT =
            new DefaultRedisScript<>(
                    "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "return redis.call('del', KEYS[1]) else return 0 end",
                    Long.class
            );

    // Create a guest URL (keeps the existing service method compatible).
    @Transactional
    public ShortenUrlResponse shortenUrl(
            ShortenUrlRequest request,
            String clientIp
    ) {
        return shortenUrl(request, clientIp, null);
    }

    // Create a URL for the authenticated user when email is supplied.
    // If email is null, the URL remains a guest URL.
    @Transactional
    public ShortenUrlResponse shortenUrl(
            ShortenUrlRequest request,
            String clientIp,
            String email
    ) {
        return shortenUrl(request, clientIp, email, null);
    }

    // Fast duplicate lookup used by the controller before rate limiting.
    // Reusing an existing link does not consume a new-link creation quota.
    @Transactional(readOnly = true)
    public Optional<ShortenUrlResponse> findExistingShortUrl(
            ShortenUrlRequest request,
            String email,
            String guestId
    ) {
        validateOriginalUrl(request.getOriginalUrl());
        UserEntity user = null;

        if (email != null && !email.isBlank()) {
            user = userRepository.findByEmail(email)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Authenticated user not found"));
        }

        List<UrlEntity> existingUrls = user != null
                ? urlRepository.findByUser_IdAndOriginalUrlAndActiveTrueOrderByCreatedAtDesc(
                        user.getId(), request.getOriginalUrl())
                : (guestId != null && !guestId.isBlank()
                    ? urlRepository.findByGuestIdAndOriginalUrlAndActiveTrueOrderByCreatedAtDesc(
                            guestId, request.getOriginalUrl())
                    : List.of());

        return existingUrls.stream()
                .filter(url -> !isExpired(url))
                .findFirst()
                .map(url -> toShortenUrlResponse(url, true));
    }

    // Authenticated users are deduplicated by user + original URL.
    // Guests are deduplicated by a browser-scoped guest ID.
    @Transactional
    public ShortenUrlResponse shortenUrl(
            ShortenUrlRequest request,
            String clientIp,
            String email,
            String guestId
    ) {
        validateOriginalUrl(request.getOriginalUrl());
        UserEntity user = null;

        if (email != null && !email.isBlank()) {
            user = userRepository.findByEmail(email)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Authenticated user not found"));
        }

        // Return an existing active, non-expired short link instead of
        // creating another short code for the same owner and original URL.
        List<UrlEntity> existingUrls = user != null
                ? urlRepository.findByUser_IdAndOriginalUrlAndActiveTrueOrderByCreatedAtDesc(
                        user.getId(), request.getOriginalUrl())
                : (guestId != null && !guestId.isBlank()
                    ? urlRepository.findByGuestIdAndOriginalUrlAndActiveTrueOrderByCreatedAtDesc(
                            guestId, request.getOriginalUrl())
                    : List.of());

        Optional<UrlEntity> existingUrl = existingUrls.stream()
                .filter(url -> !isExpired(url))
                .findFirst();

        if (existingUrl.isPresent()) {
            UrlEntity existing = existingUrl.get();
            log.info("Reusing existing short URL: {} for {}",
                    existing.getShortCode(),
                    user == null ? "guest browser" : user.getEmail());
            return toShortenUrlResponse(existing, true);
        }

        String shortCode = request.getCustomAlias();

        if (shortCode == null || shortCode.trim().isEmpty()) {
            shortCode = generateUniqueShortCode();
        } else {
            shortCode = shortCode.trim();

            if (shortCodeExists(shortCode)) {
                throw new IllegalArgumentException(
                        "Custom alias already exists: " + shortCode
                );
            }
        }

        UrlEntity url = new UrlEntity();
        url.setOriginalUrl(request.getOriginalUrl());
        url.setShortCode(shortCode);
        url.setExpiresAt(request.getExpiresAt());
        url.setClickCount(0);
        url.setActive(true);
        url.setUser(user);
        url.setGuestId(user == null ? guestId : null);

        UrlEntity savedUrl = urlRepository.save(url);

        cacheUrl(
                savedUrl.getShortCode(),
                savedUrl.getOriginalUrl(),
                savedUrl.getExpiresAt()
        );

        log.info(
                "Created short URL: {} -> {} for {}",
                shortCode,
                request.getOriginalUrl(),
                user == null ? "guest" : user.getEmail()
        );

        return toShortenUrlResponse(savedUrl, false);
    }

    private ShortenUrlResponse toShortenUrlResponse(
            UrlEntity url,
            boolean reused
    ) {
        return ShortenUrlResponse.builder()
                .shortUrl(buildShortUrl(url.getShortCode()))
                .shortCode(url.getShortCode())
                .originalUrl(url.getOriginalUrl())
                .createdAt(url.getCreatedAt())
                .expiresAt(url.getExpiresAt())
                .reused(reused)
                .build();
    }

    private String buildShortUrl(String shortCode) {
        String normalizedBaseUrl = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;

        return normalizedBaseUrl + "/api/" + shortCode;
    }

    // Generate unique short code
    private String generateUniqueShortCode() {
        for (int attempt = 0; attempt < maxGenerationAttempts; attempt++) {
            String code = generateRandomBase62();

            if (!shortCodeExists(code)) {
                return code;
            }
        }

        throw new RuntimeException(
                "Failed to generate unique short code after "
                        + maxGenerationAttempts + " attempts"
        );
    }

    private boolean shortCodeExists(String code) {
        return urlRepository.existsByShortCode(code);
    }

    private String generateRandomBase62() {
        StringBuilder sb = new StringBuilder(shortCodeLength);

        for (int i = 0; i < shortCodeLength; i++) {
            int index = SECURE_RANDOM.nextInt(BASE_62_CHARS.length());

            sb.append(BASE_62_CHARS.charAt(index));
        }

        return sb.toString();
    }

    // Redis cache
    private void cacheUrl(
            String shortCode,
            String originalUrl,
            LocalDateTime expiresAt
    ) {
        try {
            long ttlSeconds = TimeUnit.MINUTES.toSeconds(cacheTtlMinutes);

            if (expiresAt != null) {
                long remainingSeconds = Duration.between(
                        LocalDateTime.now(),
                        expiresAt
                ).getSeconds();

                if (remainingSeconds <= 0) {
                    return;
                }

                ttlSeconds = Math.min(ttlSeconds, remainingSeconds);
            }

            if (ttlSeconds > 0) {
                redisTemplate.opsForValue().set(
                        "url:" + shortCode,
                        originalUrl,
                        ttlSeconds,
                        TimeUnit.SECONDS
                );
            }

        } catch (Exception e) {
            log.warn(
                    "Failed to cache URL for {}: {}",
                    shortCode,
                    e.getMessage()
            );
        }
    }

    private String getCachedUrl(String shortCode) {
        try {
            return (String) redisTemplate.opsForValue()
                    .get("url:" + shortCode);
        } catch (Exception e) {
            log.warn(
                    "Failed to get cached URL for {}: {}",
                    shortCode,
                    e.getMessage()
            );
            return null;
        }
    }

    private void deleteCacheUrl(String shortCode) {
        try {
            redisTemplate.delete("url:" + shortCode);
        } catch (Exception e) {
            log.error("Failed to invalidate cached URL for {}", shortCode, e);
            // Deletion/expiry cleanup runs inside a DB transaction. Propagating
            // the failure prevents marking a URL inactive while a stale cache
            // entry may still be served by cache-first redirects.
            throw new IllegalStateException(
                    "Unable to invalidate cached URL; URL state was not changed",
                    e
            );
        }
    }

    // Cache-first lookup. A distributed per-short-code lock serializes cache
    // misses with deletion, preventing a stale DB read from repopulating Redis
    // after a delete has invalidated the cache.
    @Transactional(readOnly = true)
    public Optional<String> getOriginalUrl(String shortCode) {
        String cachedUrl = getCachedUrl(shortCode);
        if (cachedUrl != null) {
            return Optional.of(cachedUrl);
        }

        String lockKey = urlLockKey(shortCode);
        String lockToken = acquireUrlLock(shortCode, false);

        // If Redis is unavailable or busy, preserve redirect availability by
        // reading MySQL without writing to cache. This avoids unsafe cache fill.
        if (lockToken == null) {
            return findActiveOriginalUrl(shortCode, false);
        }

        try {
            // Another request may have populated the cache while we waited.
            cachedUrl = getCachedUrl(shortCode);
            if (cachedUrl != null) {
                return Optional.of(cachedUrl);
            }
            return findActiveOriginalUrl(shortCode, true);
        } finally {
            releaseUrlLock(lockKey, lockToken);
        }
    }

    private Optional<String> findActiveOriginalUrl(
            String shortCode,
            boolean populateCache
    ) {
        Optional<UrlEntity> optionalUrl = urlRepository.findByShortCode(shortCode);
        if (optionalUrl.isEmpty()) {
            return Optional.empty();
        }

        UrlEntity url = optionalUrl.get();
        if (!url.isActive() || isExpired(url)) {
            return Optional.empty();
        }

        if (populateCache) {
            cacheUrl(shortCode, url.getOriginalUrl(), url.getExpiresAt());
        }
        return Optional.of(url.getOriginalUrl());
    }

    private String urlLockKey(String shortCode) {
        return "url-lock:" + shortCode;
    }

    private String acquireUrlLock(String shortCode, boolean required) {
        String key = urlLockKey(shortCode);
        String token = UUID.randomUUID().toString();
        long deadline = System.currentTimeMillis() + URL_LOCK_WAIT_MILLIS;

        do {
            try {
                Boolean acquired = redisTemplate.opsForValue()
                        .setIfAbsent(key, token, URL_LOCK_TTL);
                if (Boolean.TRUE.equals(acquired)) {
                    return token;
                }
            } catch (Exception e) {
                log.warn("Unable to acquire URL lock for {}: {}", shortCode, e.getMessage());
                if (required) {
                    throw new IllegalStateException(
                            "Unable to coordinate URL deletion; please retry", e);
                }
                return null;
            }

            if (System.currentTimeMillis() >= deadline) {
                break;
            }

            try {
                Thread.sleep(URL_LOCK_RETRY_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                if (required) {
                    throw new IllegalStateException("Interrupted while waiting for URL lock", e);
                }
                return null;
            }
        } while (true);

        if (required) {
            throw new IllegalStateException(
                    "URL is busy; unable to safely delete it. Please retry.");
        }
        return null;
    }

    private void releaseUrlLock(String lockKey, String token) {
        try {
            redisTemplate.execute(RELEASE_LOCK_SCRIPT, List.of(lockKey), token);
        } catch (Exception e) {
            // The lock has a finite lease and will expire automatically.
            log.warn("Unable to release URL lock {}: {}", lockKey, e.getMessage());
        }
    }

    // For DB mutations, keep the distributed lock until the transaction has
    // committed or rolled back. Releasing it inside the method would allow a
    // cache miss to read the old committed row before the delete commits.
    private void releaseUrlLockAfterTransaction(String lockKey, String token) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            releaseUrlLock(lockKey, token);
                        }
                    }
            );
        } else {
            releaseUrlLock(lockKey, token);
        }
    }

    private void validateOriginalUrl(String originalUrl) {
        if (originalUrl == null || originalUrl.isBlank()) {
            throw new IllegalArgumentException("Original URL is required");
        }

        if (originalUrl.length() > 2048) {
            throw new IllegalArgumentException("URL cannot exceed 2048 characters");
        }

        try {
            URI uri = new URI(originalUrl.trim());
            String scheme = uri.getScheme();
            if (scheme == null
                    || !(scheme.equalsIgnoreCase("http")
                    || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null
                    || uri.getHost().isBlank()
                    || uri.getRawUserInfo() != null
                    || uri.getPort() > 65535) {
                throw new IllegalArgumentException(
                        "Please provide a valid HTTP or HTTPS URL");
            }
        } catch (java.net.URISyntaxException e) {
            throw new IllegalArgumentException(
                    "Please provide a valid HTTP or HTTPS URL", e);
        }
    }

    private boolean isExpired(UrlEntity url) {
        return url.getExpiresAt() != null
                && !url.getExpiresAt().isAfter(LocalDateTime.now());
    }

    // Save click analytics in MySQL
    @Transactional
    public void recordClick(
            String shortCode,
            String clientIp,
            String userAgent,
            String referrer
    ) {
        Optional<UrlEntity> optionalUrl =
                urlRepository.findByShortCode(shortCode);

        if (optionalUrl.isEmpty()) {
            return;
        }

        UrlEntity url = optionalUrl.get();

        if (!url.isActive() || isExpired(url)) {
            return;
        }

        // Atomic SQL increment prevents lost updates when multiple redirects
        // for the same short code are recorded concurrently.
        urlRepository.incrementClickCount(shortCode);

        ClickEventEntity clickEvent = new ClickEventEntity();
        clickEvent.setUrl(url);
        clickEvent.setIpAddress(clientIp);
        clickEvent.setUserAgent(userAgent);
        clickEvent.setReferrer(referrer);

        // Store the click time explicitly as India Standard Time.
        clickEvent.setTimestamp(
                LocalDateTime.now(ZoneId.of("Asia/Kolkata"))
        );

        ClickEventEntity savedClick = clickEventRepository.save(clickEvent);

        log.info(
                "Saved click timestamp (IST) for {}: {}",
                shortCode,
                savedClick.getTimestamp()
        );
    }

    // URL statistics
    @Transactional(readOnly = true)
    public Optional<UrlStatsResponse> getUrlStats(String shortCode) {

        return urlRepository.findByShortCode(shortCode)
                .map(url -> UrlStatsResponse.builder()
                        .shortCode(url.getShortCode())
                        .originalUrl(url.getOriginalUrl())
                        .clickCount(url.getClickCount())
                        .createdAt(url.getCreatedAt())
                        .expiresAt(url.getExpiresAt())
                        .isActive(url.isActive())
                        .createdBy(
                                url.getUser() == null
                                        ? "guest"
                                        : url.getUser().getEmail()
                        )
                        .build()
                );
    }

    // URL statistics restricted to the URL owner.
    @Transactional(readOnly = true)
    public Optional<UrlStatsResponse> getUrlStats(String shortCode, String email) {
        Optional<UrlEntity> optionalUrl = urlRepository.findByShortCode(shortCode);

        if (optionalUrl.isEmpty()) {
            return Optional.empty();
        }

        verifyOwnership(optionalUrl.get(), email);

        UrlEntity url = optionalUrl.get();
        return Optional.of(UrlStatsResponse.builder()
                .shortCode(url.getShortCode())
                .originalUrl(url.getOriginalUrl())
                .clickCount(url.getClickCount())
                .createdAt(url.getCreatedAt())
                .expiresAt(url.getExpiresAt())
                .isActive(url.isActive())
                .createdBy(url.getUser().getEmail())
                .build());
    }

    // URL analytics
    @Transactional(readOnly = true)
    public Optional<UrlAnalyticsResponse> getUrlAnalytics(
            String shortCode
    ) {
        Optional<UrlEntity> optionalUrl =
                urlRepository.findByShortCode(shortCode);

        if (optionalUrl.isEmpty()) {
            return Optional.empty();
        }

        UrlEntity url = optionalUrl.get();

        List<ClickEventEntity> clicks =
                clickEventRepository
                        .findByUrl_ShortCodeOrderByTimestampDesc(shortCode);

        Map<String, Integer> clicksByReferrer = clicks.stream()
                .filter(c -> c.getReferrer() != null)
                .collect(Collectors.groupingBy(
                        ClickEventEntity::getReferrer,
                        Collectors.summingInt(e -> 1)
                ));

        // Build 24 clock-hour buckets in IST, including the current hour.
        // The exact rolling cutoff is still now - 24 hours, so clicks older
        // than 24 hours are excluded even when they fall in the first bucket.
        ZoneId indiaZone = ZoneId.of("Asia/Kolkata");
        LocalDateTime nowInIndia = LocalDateTime.now(indiaZone);
        LocalDateTime windowStart = nowInIndia.minusHours(24);

        LocalDateTime currentHour = nowInIndia
                .withMinute(0)
                .withSecond(0)
                .withNano(0);

        LocalDateTime firstHour = currentHour.minusHours(23);

        Map<LocalDateTime, Integer> hourlyCounts = new LinkedHashMap<>();

        for (int i = 0; i < 24; i++) {
            hourlyCounts.put(firstHour.plusHours(i), 0);
        }

        for (ClickEventEntity click : clicks) {
            LocalDateTime timestamp = click.getTimestamp();

            if (timestamp == null
                    || timestamp.isBefore(windowStart)
                    || timestamp.isAfter(nowInIndia)) {
                continue;
            }

            LocalDateTime clickHour = timestamp
                    .withMinute(0)
                    .withSecond(0)
                    .withNano(0);

            if (hourlyCounts.containsKey(clickHour)) {
                hourlyCounts.put(
                        clickHour,
                        hourlyCounts.get(clickHour) + 1
                );
            }
        }

        DateTimeFormatter hourLabelFormatter =
                DateTimeFormatter.ofPattern("dd MMM, h a", Locale.ENGLISH);

        Map<String, Integer> clicksByHour = new LinkedHashMap<>();

        hourlyCounts.forEach((hour, count) ->
                clicksByHour.put(hour.format(hourLabelFormatter), count)
        );

        Map<String, Integer> clicksByDay = clicks.stream()
                .collect(Collectors.groupingBy(
                        c -> c.getTimestamp().toLocalDate().toString(),
                        Collectors.summingInt(e -> 1)
                ));

        List<ClickEventResponse> recentClicks = clicks.stream()
                .sorted(Comparator.comparing(
                        ClickEventEntity::getTimestamp
                ).reversed())
                .limit(10)
                .map(c -> ClickEventResponse.builder()
                        .timestamp(c.getTimestamp())
                        .ipAddress(c.getIpAddress())
                        .userAgent(c.getUserAgent())
                        .referrer(c.getReferrer())
                        .country(c.getCountry())
                        .city(c.getCity())
                        .build()
                )
                .toList();

        return Optional.of(
                UrlAnalyticsResponse.builder()
                        .shortCode(shortCode)
                        .originalUrl(url.getOriginalUrl())
                        .totalClicks(url.getClickCount())
                        .createdAt(url.getCreatedAt())
                        .expiresAt(url.getExpiresAt())
                        .recentClicks(recentClicks)
                        .clicksByReferrer(clicksByReferrer)
                        .clicksByHour(clicksByHour)
                        .clicksByDay(clicksByDay)
                        .build()
        );
    }

    // URL analytics restricted to the URL owner.
    @Transactional(readOnly = true)
    public Optional<UrlAnalyticsResponse> getUrlAnalytics(
            String shortCode,
            String email
    ) {
        Optional<UrlEntity> optionalUrl = urlRepository.findByShortCode(shortCode);

        if (optionalUrl.isEmpty()) {
            return Optional.empty();
        }

        verifyOwnership(optionalUrl.get(), email);

        // Reuse the existing analytics calculation after ownership is verified.
        return getUrlAnalytics(shortCode);
    }

    // Soft delete URL
    @Transactional
    public boolean deleteUrl(String shortCode) {
        String lockKey = urlLockKey(shortCode);
        String lockToken = acquireUrlLock(shortCode, true);
        releaseUrlLockAfterTransaction(lockKey, lockToken);

        Optional<UrlEntity> optionalUrl = urlRepository.findByShortCode(shortCode);
        if (optionalUrl.isEmpty()) {
            return false;
        }

        UrlEntity url = optionalUrl.get();
        url.setActive(false);
        urlRepository.save(url);
        deleteCacheUrl(shortCode);

        log.info("Deleted URL: {}", shortCode);
        return true;
    }


    // Return only the authenticated user's URLs, with pagination.
    @Transactional(readOnly = true)
    public UrlPageResponse getUserUrls(String email, Pageable pageable) {
        return getUserUrls(email, null, pageable);
    }

    // Search is performed in MySQL before pagination so all of the user's
    // URLs can be searched, not only the currently loaded page.
    @Transactional(readOnly = true)
    public UrlPageResponse getUserUrls(
            String email,
            String search,
            Pageable pageable
    ) {
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Authenticated user not found"));

        Page<UrlEntity> urlPage;

        if (search == null || search.isBlank()) {
            urlPage = urlRepository.findByUser_IdAndActiveTrue(
                    user.getId(),
                    pageable
            );
        } else {
            urlPage = urlRepository
                    .findByUser_IdAndActiveTrueAndOriginalUrlStartingWithIgnoreCase(
                            user.getId(),
                            search.trim(),
                            pageable
                    );
        }

        List<UrlListItemResponse> urls = urlPage.getContent().stream()
                .map(url -> {
                    UrlListItemResponse item = new UrlListItemResponse();
                    item.setShortCode(url.getShortCode());
                    item.setShortUrl(buildShortUrl(url.getShortCode()));
                    item.setOriginalUrl(url.getOriginalUrl());
                    item.setCreatedAt(url.getCreatedAt());
                    item.setExpiresAt(url.getExpiresAt());
                    item.setClickCount(url.getClickCount());
                    item.setActive(url.isActive());
                    return item;
                })
                .toList();

        UrlPageResponse response = new UrlPageResponse();
        response.setUrls(urls);
        response.setPageNumber(urlPage.getNumber());
        response.setPageSize(urlPage.getSize());
        response.setTotalElements(urlPage.getTotalElements());
        response.setTotalPages(urlPage.getTotalPages());
        response.setLast(urlPage.isLast());

        return response;
    }

    // Soft delete only when the authenticated user owns the URL.
    @Transactional
    public boolean deleteUrl(String shortCode, String email) {
        String lockKey = urlLockKey(shortCode);
        String lockToken = acquireUrlLock(shortCode, true);
        releaseUrlLockAfterTransaction(lockKey, lockToken);

        Optional<UrlEntity> optionalUrl = urlRepository.findByShortCode(shortCode);
        if (optionalUrl.isEmpty()) {
            return false;
        }

        UrlEntity url = optionalUrl.get();
        verifyOwnership(url, email);

        url.setActive(false);
        urlRepository.save(url);
        deleteCacheUrl(shortCode);

        log.info("Deleted URL: {} by owner {}", shortCode, email);
        return true;
    }

    private void verifyOwnership(UrlEntity url, String email) {
        if (url.getUser() == null || email == null
                || !url.getUser().getEmail().equalsIgnoreCase(email)) {
            throw new AccessDeniedException("You are not the owner of this URL");
        }
    }

    // Cleanup expired URLs
    @Transactional
    public void cleanupExpiredUrls() {

        LocalDateTime now = LocalDateTime.now();

        List<UrlEntity> expiredUrls =
                urlRepository.findByExpiresAtBeforeAndActiveTrue(now);

        for (UrlEntity url : expiredUrls) {
            url.setActive(false);
            deleteCacheUrl(url.getShortCode());
        }

        if (!expiredUrls.isEmpty()) {
            urlRepository.saveAll(expiredUrls);
            log.info(
                    "Cleaned up {} expired URLs",
                    expiredUrls.size()
            );
        }
    }
}
