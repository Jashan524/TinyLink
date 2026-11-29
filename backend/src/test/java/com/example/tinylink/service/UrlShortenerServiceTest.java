package com.example.tinylink.service;

import com.example.tinylink.dto.ShortenUrlRequest;
import com.example.tinylink.dto.ShortenUrlResponse;
import com.example.tinylink.dto.UrlAnalyticsResponse;
import com.example.tinylink.dto.UrlStatsResponse;
import com.example.tinylink.entity.ClickEventEntity;
import com.example.tinylink.entity.UrlEntity;
import com.example.tinylink.entity.UserEntity;
import com.example.tinylink.repository.ClickEventRepository;
import com.example.tinylink.repository.UrlRepository;
import com.example.tinylink.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlShortenerServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private UrlRepository urlRepository;

    @Mock
    private ClickEventRepository clickEventRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UrlShortenerService urlShortenerService;

    private static final String ORIGINAL_URL = "https://www.google.com";
    private static final String SHORT_CODE = "google123";
    private static final String CLIENT_IP = "127.0.0.1";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                urlShortenerService, "baseUrl", "http://localhost:8080"
        );
        ReflectionTestUtils.setField(
                urlShortenerService, "shortCodeLength", 6
        );
        ReflectionTestUtils.setField(
                urlShortenerService, "maxGenerationAttempts", 5
        );
        ReflectionTestUtils.setField(
                urlShortenerService, "cacheTtlMinutes", 30
        );

        lenient().when(redisTemplate.opsForValue())
                .thenReturn(valueOperations);
    }

    @Test
    void shortenUrl_shouldSaveUrl_whenCustomAliasIsProvided() {
        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl(ORIGINAL_URL)
                .customAlias(SHORT_CODE)
                .build();

        when(urlRepository.existsByShortCode(SHORT_CODE)).thenReturn(false);
        when(urlRepository.save(any(UrlEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ShortenUrlResponse response =
                urlShortenerService.shortenUrl(request, CLIENT_IP);

        assertEquals(SHORT_CODE, response.getShortCode());
        assertEquals(ORIGINAL_URL, response.getOriginalUrl());
        assertEquals(
                "http://localhost:8080/api/" + SHORT_CODE,
                response.getShortUrl()
        );

        ArgumentCaptor<UrlEntity> captor =
                ArgumentCaptor.forClass(UrlEntity.class);

        verify(urlRepository).save(captor.capture());

        UrlEntity savedUrl = captor.getValue();
        assertEquals(SHORT_CODE, savedUrl.getShortCode());
        assertEquals(ORIGINAL_URL, savedUrl.getOriginalUrl());
        assertTrue(savedUrl.isActive());
        assertEquals(0, savedUrl.getClickCount());
        assertNull(savedUrl.getUser());
    }

    @Test
    void shortenUrl_shouldGenerateCode_whenCustomAliasIsMissing() {
        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl(ORIGINAL_URL)
                .build();

        when(urlRepository.existsByShortCode(anyString())).thenReturn(false);
        when(urlRepository.save(any(UrlEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ShortenUrlResponse response =
                urlShortenerService.shortenUrl(request, CLIENT_IP);

        assertNotNull(response.getShortCode());
        assertEquals(6, response.getShortCode().length());
        assertTrue(response.getShortCode().matches("[0-9a-zA-Z]{6}"));

        verify(urlRepository).save(any(UrlEntity.class));
    }

    @Test
    void shortenUrl_shouldThrowException_whenCustomAliasAlreadyExists() {
        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl(ORIGINAL_URL)
                .customAlias(SHORT_CODE)
                .build();

        when(urlRepository.existsByShortCode(SHORT_CODE)).thenReturn(true);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> urlShortenerService.shortenUrl(request, CLIENT_IP)
        );

        assertTrue(exception.getMessage().contains("Custom alias already exists"));
        verify(urlRepository, never()).save(any(UrlEntity.class));
    }

    @Test
    void getOriginalUrl_shouldReturnUrl_whenUrlIsActiveAndNotExpired() {
        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));
        when(valueOperations.get("url:" + SHORT_CODE)).thenReturn(null);

        Optional<String> result =
                urlShortenerService.getOriginalUrl(SHORT_CODE);

        assertTrue(result.isPresent());
        assertEquals(ORIGINAL_URL, result.get());

        verify(valueOperations).set(
                eq("url:" + SHORT_CODE),
                eq(ORIGINAL_URL),
                anyLong(),
                eq(TimeUnit.SECONDS)
        );
    }

    @Test
    void getOriginalUrl_shouldReturnEmpty_whenCodeDoesNotExist() {
        when(urlRepository.findByShortCode("missing"))
                .thenReturn(Optional.empty());

        Optional<String> result =
                urlShortenerService.getOriginalUrl("missing");

        assertTrue(result.isEmpty());
        verify(redisTemplate).delete("url:missing");
    }

    @Test
    void getOriginalUrl_shouldReturnEmpty_whenUrlIsInactive() {
        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, false, null);

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));

        Optional<String> result =
                urlShortenerService.getOriginalUrl(SHORT_CODE);

        assertTrue(result.isEmpty());
        verify(redisTemplate).delete("url:" + SHORT_CODE);
    }

    @Test
    void getOriginalUrl_shouldReturnEmpty_whenUrlHasExpired() {
        UrlEntity url = createUrl(
                SHORT_CODE,
                ORIGINAL_URL,
                true,
                LocalDateTime.now().minusMinutes(1)
        );

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));

        Optional<String> result =
                urlShortenerService.getOriginalUrl(SHORT_CODE);

        assertTrue(result.isEmpty());
        verify(redisTemplate).delete("url:" + SHORT_CODE);
    }

    @Test
    void getOriginalUrl_shouldReturnCachedUrl_whenCacheContainsValue() {
        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));
        when(valueOperations.get("url:" + SHORT_CODE))
                .thenReturn(ORIGINAL_URL);

        Optional<String> result =
                urlShortenerService.getOriginalUrl(SHORT_CODE);

        assertEquals(Optional.of(ORIGINAL_URL), result);
        verify(valueOperations, never())
                .set(anyString(), any(), anyLong(), any());
    }

    @Test
    void recordClick_shouldIncreaseClickCountAndSaveEvent_whenUrlIsActive() {
        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));

        urlShortenerService.recordClick(
                SHORT_CODE, CLIENT_IP, "JUnit Browser", "https://referrer.com"
        );

        assertEquals(1, url.getClickCount());
        verify(urlRepository).save(url);

        ArgumentCaptor<ClickEventEntity> captor =
                ArgumentCaptor.forClass(ClickEventEntity.class);

        verify(clickEventRepository).save(captor.capture());

        ClickEventEntity event = captor.getValue();
        assertSame(url, event.getUrl());
        assertEquals(CLIENT_IP, event.getIpAddress());
        assertEquals("JUnit Browser", event.getUserAgent());
        assertEquals("https://referrer.com", event.getReferrer());
    }

    @Test
    void recordClick_shouldNotSaveEvent_whenUrlDoesNotExist() {
        when(urlRepository.findByShortCode("missing"))
                .thenReturn(Optional.empty());

        urlShortenerService.recordClick(
                "missing", CLIENT_IP, "JUnit", null
        );

        verify(urlRepository, never()).save(any(UrlEntity.class));
        verifyNoInteractions(clickEventRepository);
    }

    @Test
    void getUrlStats_shouldReturnStats_whenUrlExists() {
        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        url.setClickCount(7);

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));

        Optional<UrlStatsResponse> result =
                urlShortenerService.getUrlStats(SHORT_CODE);

        assertTrue(result.isPresent());
        assertEquals(SHORT_CODE, result.get().getShortCode());
        assertEquals(ORIGINAL_URL, result.get().getOriginalUrl());
        assertEquals(7, result.get().getClickCount());
        assertTrue(result.get().isActive());
        assertEquals("guest", result.get().getCreatedBy());
    }

    @Test
    void getUrlStats_shouldReturnEmpty_whenUrlDoesNotExist() {
        when(urlRepository.findByShortCode("missing"))
                .thenReturn(Optional.empty());

        assertTrue(urlShortenerService.getUrlStats("missing").isEmpty());
    }

    @Test
    void getUrlAnalytics_shouldReturnAnalytics_whenUrlExists() {
        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        url.setClickCount(2);

        LocalDateTime clickTime = LocalDateTime.now().withMinute(0).withSecond(0).withNano(0);

        ClickEventEntity first = createClick(
                url, clickTime, CLIENT_IP, "Chrome", "https://google.com"
        );
        ClickEventEntity second = createClick(
                url, clickTime.minusDays(1), "10.0.0.2", "Firefox", null
        );

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));
        when(clickEventRepository.findByUrl_ShortCodeOrderByTimestampDesc(SHORT_CODE))
                .thenReturn(List.of(first, second));

        Optional<UrlAnalyticsResponse> result =
                urlShortenerService.getUrlAnalytics(SHORT_CODE);

        assertTrue(result.isPresent());

        UrlAnalyticsResponse analytics = result.get();
        assertEquals(SHORT_CODE, analytics.getShortCode());
        assertEquals(2, analytics.getTotalClicks());
        assertEquals(2, analytics.getRecentClicks().size());
        assertEquals(1, analytics.getClicksByReferrer().get("https://google.com"));
        assertEquals(2, analytics.getClicksByHour().get(clickTime.getHour() + ":00"));
        assertEquals(1, analytics.getClicksByDay().get(clickTime.toLocalDate().toString()));
    }

    @Test
    void getUrlAnalytics_shouldReturnEmpty_whenUrlDoesNotExist() {
        when(urlRepository.findByShortCode("missing"))
                .thenReturn(Optional.empty());

        assertTrue(urlShortenerService.getUrlAnalytics("missing").isEmpty());

        verifyNoInteractions(clickEventRepository);
    }

    @Test
    void deleteUrl_shouldDeactivateUrl_whenUrlExists() {
        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);

        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(url));

        boolean result = urlShortenerService.deleteUrl(SHORT_CODE);

        assertTrue(result);
        assertFalse(url.isActive());
        verify(urlRepository).save(url);
        verify(redisTemplate).delete("url:" + SHORT_CODE);
    }

    @Test
    void deleteUrl_shouldReturnFalse_whenUrlDoesNotExist() {
        when(urlRepository.findByShortCode("missing"))
                .thenReturn(Optional.empty());

        boolean result = urlShortenerService.deleteUrl("missing");

        assertFalse(result);
        verify(urlRepository, never()).save(any(UrlEntity.class));
    }

    @Test
    void cleanupExpiredUrls_shouldDeactivateExpiredUrls() {
        UrlEntity expiredUrl = createUrl(
                "expired1",
                ORIGINAL_URL,
                true,
                LocalDateTime.now().minusDays(1)
        );

        when(urlRepository.findByExpiresAtBeforeAndActiveTrue(any(LocalDateTime.class)))
                .thenReturn(List.of(expiredUrl));

        urlShortenerService.cleanupExpiredUrls();

        assertFalse(expiredUrl.isActive());
        verify(urlRepository).saveAll(List.of(expiredUrl));
        verify(redisTemplate).delete("url:expired1");
    }

    @Test
    void cleanupExpiredUrls_shouldNotSaveAnything_whenNoExpiredUrlsExist() {
        when(urlRepository.findByExpiresAtBeforeAndActiveTrue(any(LocalDateTime.class)))
                .thenReturn(List.of());

        urlShortenerService.cleanupExpiredUrls();

        verify(urlRepository, never()).saveAll(anyList());
    }

    @Test
    void getUrlStats_shouldReturnStats_whenAuthenticatedUserOwnsUrl() {
        UserEntity owner = new UserEntity();
        owner.setId(10L);
        owner.setEmail("owner@example.com");

        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        url.setUser(owner);

        when(urlRepository.findByShortCode(SHORT_CODE)).thenReturn(Optional.of(url));

        Optional<UrlStatsResponse> result =
                urlShortenerService.getUrlStats(SHORT_CODE, "owner@example.com");

        assertTrue(result.isPresent());
        assertEquals("owner@example.com", result.get().getCreatedBy());
    }

    @Test
    void getUrlStats_shouldThrowForbidden_whenAnotherUserAccessesUrl() {
        UserEntity owner = new UserEntity();
        owner.setEmail("owner@example.com");

        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        url.setUser(owner);

        when(urlRepository.findByShortCode(SHORT_CODE)).thenReturn(Optional.of(url));

        assertThrows(AccessDeniedException.class,
                () -> urlShortenerService.getUrlStats(SHORT_CODE, "other@example.com"));
    }

    @Test
    void getUrlStats_shouldThrowForbidden_whenGuestUrlIsAccessedByLoggedInUser() {
        UrlEntity guestUrl = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        when(urlRepository.findByShortCode(SHORT_CODE))
                .thenReturn(Optional.of(guestUrl));

        assertThrows(AccessDeniedException.class,
                () -> urlShortenerService.getUrlStats(SHORT_CODE, "user@example.com"));
    }

    @Test
    void getUrlAnalytics_shouldThrowForbidden_whenAnotherUserAccessesUrl() {
        UserEntity owner = new UserEntity();
        owner.setEmail("owner@example.com");

        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        url.setUser(owner);

        when(urlRepository.findByShortCode(SHORT_CODE)).thenReturn(Optional.of(url));

        assertThrows(AccessDeniedException.class,
                () -> urlShortenerService.getUrlAnalytics(SHORT_CODE, "other@example.com"));

        verifyNoInteractions(clickEventRepository);
    }

    @Test
    void deleteUrl_shouldDeactivateUrl_whenAuthenticatedUserOwnsUrl() {
        UserEntity owner = new UserEntity();
        owner.setEmail("owner@example.com");

        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        url.setUser(owner);
        when(urlRepository.findByShortCode(SHORT_CODE)).thenReturn(Optional.of(url));

        boolean deleted = urlShortenerService.deleteUrl(SHORT_CODE, "owner@example.com");

        assertTrue(deleted);
        assertFalse(url.isActive());
        verify(urlRepository).save(url);
        verify(redisTemplate).delete("url:" + SHORT_CODE);
    }

    @Test
    void deleteUrl_shouldThrowForbidden_whenAnotherUserTriesToDeleteUrl() {
        UserEntity owner = new UserEntity();
        owner.setEmail("owner@example.com");

        UrlEntity url = createUrl(SHORT_CODE, ORIGINAL_URL, true, null);
        url.setUser(owner);
        when(urlRepository.findByShortCode(SHORT_CODE)).thenReturn(Optional.of(url));

        assertThrows(AccessDeniedException.class,
                () -> urlShortenerService.deleteUrl(SHORT_CODE, "other@example.com"));

        assertTrue(url.isActive());
        verify(urlRepository, never()).save(any(UrlEntity.class));
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void deleteUrl_shouldReturnFalse_whenShortCodeDoesNotExistForOwner() {
        when(urlRepository.findByShortCode("missing")).thenReturn(Optional.empty());

        assertFalse(urlShortenerService.deleteUrl("missing", "owner@example.com"));
        verify(urlRepository, never()).save(any(UrlEntity.class));
    }

    private UrlEntity createUrl(
            String shortCode,
            String originalUrl,
            boolean active,
            LocalDateTime expiresAt
    ) {
        UrlEntity url = new UrlEntity();
        url.setShortCode(shortCode);
        url.setOriginalUrl(originalUrl);
        url.setActive(active);
        url.setExpiresAt(expiresAt);
        url.setCreatedAt(LocalDateTime.now().minusHours(1));
        url.setClickCount(0);
        return url;
    }

    private ClickEventEntity createClick(
            UrlEntity url,
            LocalDateTime timestamp,
            String ipAddress,
            String userAgent,
            String referrer
    ) {
        ClickEventEntity click = new ClickEventEntity();
        click.setUrl(url);
        click.setTimestamp(timestamp);
        click.setIpAddress(ipAddress);
        click.setUserAgent(userAgent);
        click.setReferrer(referrer);
        return click;
    }
}
