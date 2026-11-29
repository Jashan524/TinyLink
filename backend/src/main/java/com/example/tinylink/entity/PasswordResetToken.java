package com.example.tinylink.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 128)
    private String token;
    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;
    @Column(nullable = false)
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;

    public void setToken(String v) {
        token = v;
    }

    public void setUser(UserEntity v) {
        user = v;
    }

    public void setExpiresAt(LocalDateTime v) {
        expiresAt = v;
    }

    public void setUsedAt(LocalDateTime v) {
        usedAt = v;
    }
}
