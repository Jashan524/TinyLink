package com.example.tinylink.repository;

import com.example.tinylink.entity.UrlEntity;
import com.example.tinylink.entity.UserEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class UrlRepositoryTest {

    @Autowired
    private UrlRepository urlRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should save and find URL by short code")
    void findByShortCode_shouldReturnUrl_whenShortCodeExists() {
        UrlEntity url = createUrl("abc123", "https://example.com");
        urlRepository.saveAndFlush(url);

        Optional<UrlEntity> result = urlRepository.findByShortCode("abc123");

        assertTrue(result.isPresent());
        assertEquals("abc123", result.get().getShortCode());
        assertEquals("https://example.com", result.get().getOriginalUrl());
    }

    @Test
    @DisplayName("Should return empty when short code does not exist")
    void findByShortCode_shouldReturnEmpty_whenShortCodeDoesNotExist() {
        assertTrue(urlRepository.findByShortCode("missing").isEmpty());
    }

    @Test
    @DisplayName("Should check whether a short code exists")
    void existsByShortCode_shouldReturnCorrectResult() {
        urlRepository.saveAndFlush(createUrl("exists1", "https://example.com"));

        assertTrue(urlRepository.existsByShortCode("exists1"));
        assertFalse(urlRepository.existsByShortCode("missing"));
    }

    @Test
    @DisplayName("Should find URLs belonging to a user, newest first")
    void findByUserIdOrderByCreatedAtDesc_shouldReturnUsersUrlsNewestFirst() {
        UserEntity user = new UserEntity();
        user.setName("Test User");
        user.setEmail("url-owner@example.com");
        userRepository.saveAndFlush(user);

        LocalDateTime now = LocalDateTime.now();

        UrlEntity older = createUrl("older1", "https://old.example.com");
        older.setUser(user);
        older.setCreatedAt(now.minusDays(1));

        UrlEntity newer = createUrl("newer1", "https://new.example.com");
        newer.setUser(user);
        newer.setCreatedAt(now);

        urlRepository.save(older);
        urlRepository.saveAndFlush(newer);

        List<UrlEntity> result =
                urlRepository.findByUser_IdOrderByCreatedAtDesc(user.getId());

        assertEquals(2, result.size());
        assertEquals("newer1", result.get(0).getShortCode());
        assertEquals("older1", result.get(1).getShortCode());
    }

    @Test
    @DisplayName("Should find only active URLs whose expiry is before the supplied time")
    void findByExpiresAtBeforeAndActiveTrue_shouldReturnOnlyExpiredActiveUrls() {
        LocalDateTime now = LocalDateTime.now();

        UrlEntity expiredActive = createUrl("expired1", "https://expired.example.com");
        expiredActive.setExpiresAt(now.minusMinutes(10));
        expiredActive.setActive(true);

        UrlEntity futureActive = createUrl("future1", "https://future.example.com");
        futureActive.setExpiresAt(now.plusDays(1));
        futureActive.setActive(true);

        UrlEntity expiredInactive = createUrl("inactive1", "https://inactive.example.com");
        expiredInactive.setExpiresAt(now.minusMinutes(10));
        expiredInactive.setActive(false);

        urlRepository.save(expiredActive);
        urlRepository.save(futureActive);
        urlRepository.saveAndFlush(expiredInactive);

        List<UrlEntity> result =
                urlRepository.findByExpiresAtBeforeAndActiveTrue(now);

        assertEquals(1, result.size());
        assertEquals("expired1", result.get(0).getShortCode());
    }

    private UrlEntity createUrl(String shortCode, String originalUrl) {
        UrlEntity url = new UrlEntity();
        url.setShortCode(shortCode);
        url.setOriginalUrl(originalUrl);
        url.setCreatedAt(LocalDateTime.now());
        url.setActive(true);
        url.setClickCount(0);
        return url;
    }
}
