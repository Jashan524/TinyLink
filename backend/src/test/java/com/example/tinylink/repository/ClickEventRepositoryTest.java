package com.example.tinylink.repository;

import com.example.tinylink.entity.ClickEventEntity;
import com.example.tinylink.entity.UrlEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class ClickEventRepositoryTest {

    @Autowired
    private ClickEventRepository clickEventRepository;

    @Autowired
    private UrlRepository urlRepository;

    @Test
    @DisplayName("Should save click event and retrieve events by short code")
    void findByUrlShortCodeOrderByTimestampDesc_shouldReturnMatchingEventsNewestFirst() {
        UrlEntity url = createAndSaveUrl("click123");

        ClickEventEntity older = createClick(url, "192.168.1.1", "Chrome");
        clickEventRepository.saveAndFlush(older);
        older.setTimestamp(LocalDateTime.now().minusHours(2));

        ClickEventEntity newer = createClick(url, "192.168.1.2", "Firefox");
        clickEventRepository.saveAndFlush(newer);
        newer.setTimestamp(LocalDateTime.now());

        clickEventRepository.flush();

        List<ClickEventEntity> result =
                clickEventRepository.findByUrl_ShortCodeOrderByTimestampDesc("click123");

        assertEquals(2, result.size());
        assertEquals("192.168.1.2", result.get(0).getIpAddress());
        assertEquals("192.168.1.1", result.get(1).getIpAddress());
    }

    @Test
    @DisplayName("Should return zero when no clicks exist for a short code")
    void countByUrlShortCode_shouldReturnZero_whenNoClicksExist() {
        assertEquals(0, clickEventRepository.countByUrl_ShortCode("no-clicks"));
    }

    @Test
    @DisplayName("Should count clicks for the requested short code only")
    void countByUrlShortCode_shouldCountMatchingClicks() {
        UrlEntity firstUrl = createAndSaveUrl("first1");
        UrlEntity secondUrl = createAndSaveUrl("second1");

        clickEventRepository.save(createClick(firstUrl, "10.0.0.1", "Chrome"));
        clickEventRepository.save(createClick(firstUrl, "10.0.0.2", "Firefox"));
        clickEventRepository.saveAndFlush(createClick(secondUrl, "10.0.0.3", "Edge"));

        assertEquals(2, clickEventRepository.countByUrl_ShortCode("first1"));
        assertEquals(1, clickEventRepository.countByUrl_ShortCode("second1"));
    }

    @Test
    @DisplayName("Should return an empty list when no events match the short code")
    void findByUrlShortCodeOrderByTimestampDesc_shouldReturnEmpty_whenNoEventsMatch() {
        assertTrue(clickEventRepository
                .findByUrl_ShortCodeOrderByTimestampDesc("missing")
                .isEmpty());
    }

    private UrlEntity createAndSaveUrl(String shortCode) {
        UrlEntity url = new UrlEntity();
        url.setShortCode(shortCode);
        url.setOriginalUrl("https://example.com/" + shortCode);
        url.setCreatedAt(LocalDateTime.now());
        url.setActive(true);
        url.setClickCount(0);
        return urlRepository.saveAndFlush(url);
    }

    private ClickEventEntity createClick(UrlEntity url, String ip, String userAgent) {
        ClickEventEntity click = new ClickEventEntity();
        click.setUrl(url);
        click.setIpAddress(ip);
        click.setUserAgent(userAgent);
        click.setReferrer("https://google.com");
        click.setCountry("India");
        click.setCity("Delhi");
        return click;
    }
}
