package com.example.tinylink.service;

import com.example.tinylink.entity.*;
import com.example.tinylink.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class PasswordResetService {
    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final JavaMailSender mail;
    @Value("${tinylink.frontend-url:http://localhost:5173}")
    private String frontendUrl;
    @Value("${tinylink.password-reset.expiration-minutes:15}")
    private long expiry;

    @Transactional
    public void request(String email) {
        users.findByEmail(email.trim().toLowerCase()).ifPresent(user -> {
            if (user.getPassword() == null) return;
            tokens.deleteByUser_Id(user.getId());
            byte[] b = new byte[32];
            new SecureRandom().nextBytes(b);
            String value = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            PasswordResetToken t = new PasswordResetToken();
            t.setToken(value);
            t.setUser(user);
            t.setExpiresAt(LocalDateTime.now().plusMinutes(expiry));
            tokens.save(t);
            SimpleMailMessage m = new SimpleMailMessage();
            m.setTo(user.getEmail());
            m.setSubject("TinyLink password reset");
            m.setText("Use this link within " + expiry + " minutes to reset your password: " + frontendUrl + "/reset-password?token=" + value + "\nIf you did not request this, ignore this email.");
            mail.send(m);
        });
    }

    @Transactional
    public void reset(String token, String newPassword) {
        PasswordResetToken t = tokens.findByToken(token).orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset link"));
        if (t.getUsedAt() != null || t.getExpiresAt().isBefore(LocalDateTime.now()))
            throw new IllegalArgumentException("Invalid or expired reset link");
        if (newPassword == null || newPassword.length() < 8)
            throw new IllegalArgumentException("Password must contain at least 8 characters");
        UserEntity u = t.getUser();
        u.setPassword(encoder.encode(newPassword));
        u.setProvider("LOCAL");
        u.setProviderId(null);
        users.save(u);
        t.setUsedAt(LocalDateTime.now());
        tokens.save(t);
    }
}
