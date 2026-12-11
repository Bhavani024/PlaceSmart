package com.placesmart.placesmart.service;

import com.placesmart.placesmart.model.PasswordResetToken;
import com.placesmart.placesmart.model.User;
import com.placesmart.placesmart.repository.PasswordResetTokenRepository;
import com.placesmart.placesmart.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class PasswordResetService {
    private static final long VALID_MINUTES = 30;

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final EmailService email;
    private final String appUrl;

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens, PasswordEncoder encoder,
                                EmailService email, @Value("${placesmart.app.url:http://localhost:8080}") String appUrl) {
        this.users = users;
        this.tokens = tokens;
        this.encoder = encoder;
        this.email = email;
        this.appUrl = appUrl;
    }

    /** Emails a reset link. Does nothing (silently) for unknown or disabled accounts so emails can't be probed. */
    @Transactional
    public void requestReset(String emailAddress) {
        Optional<User> found = users.findByEmailIgnoreCase(emailAddress.trim());
        if (found.isEmpty() || !found.get().isEnabled()) return;
        User u = found.get();

        tokens.deleteByUserId(u.getId());                       // only the newest link works
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PasswordResetToken t = new PasswordResetToken();
        t.setUserId(u.getId());
        t.setTokenHash(hash(raw));
        t.setExpiresAt(LocalDateTime.now().plusMinutes(VALID_MINUTES));
        tokens.save(t);

        email.sendPasswordReset(u.getEmail(), u.getName(), appUrl + "/reset-password?token=" + raw, VALID_MINUTES);
    }

    public boolean isValid(String rawToken) {
        return tokens.findByTokenHash(hash(rawToken))
                .filter(t -> !t.isUsed() && t.getExpiresAt().isAfter(LocalDateTime.now())).isPresent();
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken t = tokens.findByTokenHash(hash(rawToken))
                .filter(x -> !x.isUsed() && x.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new FormException(null, "This reset link is invalid or has expired. Please request a new one."));
        User u = users.findById(t.getUserId())
                .orElseThrow(() -> new FormException(null, "This reset link is invalid or has expired."));
        u.setPassword(encoder.encode(newPassword));
        users.save(u);
        t.setUsed(true);
        tokens.save(t);
    }

    private static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}