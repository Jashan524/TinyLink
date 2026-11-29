package com.example.tinylink.repository;

import com.example.tinylink.entity.UrlEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UrlRepository extends JpaRepository<UrlEntity, Long> {

    Optional<UrlEntity> findByShortCode(String shortCode);

    boolean existsByShortCode(String shortCode);

    List<UrlEntity> findByUser_IdOrderByCreatedAtDesc(Long userId);

    Page<UrlEntity> findByUser_Id(Long userId, Pageable pageable);

    Page<UrlEntity> findByUser_IdAndActiveTrue(Long userId, Pageable pageable);

    // Prefix search on original URL, case-insensitive and paginated.
    Page<UrlEntity> findByUser_IdAndActiveTrueAndOriginalUrlStartingWithIgnoreCase(
            Long userId,
            String originalUrl,
            Pageable pageable
    );

    // Reuse existing active URLs belonging to an authenticated user.
    List<UrlEntity> findByUser_IdAndOriginalUrlAndActiveTrueOrderByCreatedAtDesc(
            Long userId,
            String originalUrl
    );

    // Reuse existing active URLs belonging to a guest browser.
    List<UrlEntity> findByGuestIdAndOriginalUrlAndActiveTrueOrderByCreatedAtDesc(
            String guestId,
            String originalUrl
    );

    List<UrlEntity> findByExpiresAtBeforeAndActiveTrue(LocalDateTime time);
}
