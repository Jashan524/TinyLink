package com.example.tinylink.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ShortenUrlRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void shouldAcceptValidRequest() {

        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl("https://google.com")
                .customAlias("google123")
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectBlankOriginalUrl() {

        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl(" ")
                .build();

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectInvalidProtocol() {

        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl("ftp://google.com")
                .build();

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectInvalidUrl() {

        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl("google.com")
                .build();

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectAliasShorterThanThreeCharacters() {

        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl("https://google.com")
                .customAlias("ab")
                .build();

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptNullOptionalFields() {

        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl("https://google.com")
                .build();

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectPastExpirationDate() {

        ShortenUrlRequest request = ShortenUrlRequest.builder()
                .originalUrl("https://google.com")
                .expiresAt(LocalDateTime.now().minusDays(1))
                .build();

        assertFalse(validator.validate(request).isEmpty());
    }
}

