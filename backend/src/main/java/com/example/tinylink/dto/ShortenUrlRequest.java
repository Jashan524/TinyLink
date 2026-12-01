
package com.example.tinylink.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShortenUrlRequest {

    @NotBlank(message = "Original URL is required")
    @Size(max = 2048, message = "URL cannot exceed 2048 characters")
    @Pattern(
            regexp = "^https?://[a-zA-Z0-9.-]+(?::[0-9]{1,5})?(?:[/?#][^\\s]*)?$",
            message = "Please provide a valid HTTP or HTTPS URL"
    )
    private String originalUrl;

    @Pattern(
            regexp = "^(?:[a-zA-Z0-9_-]{3,30})?$",
            message = "Custom alias must contain 3-30 characters (letters, numbers, hyphens or underscores). No spaces allowed"
    )
    private String customAlias;

    @Future(message = "Expiration date must be in the future")
    private LocalDateTime expiresAt;
}
