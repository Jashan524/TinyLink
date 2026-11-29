
package com.example.tinylink.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClickEventResponse {

    private LocalDateTime timestamp;
    private String ipAddress;
    private String userAgent;
    private String referrer;
    private String country;
    private String city;
}
