package com.secure.backend_JWT.auth;

import com.secure.backend_JWT.user.RefreshToken;
import com.secure.backend_JWT.user.RefreshTokenRepository;
import com.secure.backend_JWT.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration refreshTokenTtl;

    public RefreshTokenService(RefreshTokenRepository refreshTokenServiceRepository,
        @Value("${app.jwt.refresh-token-expiration-days}") long refershTokenDays){
        this.refreshTokenRepository = refreshTokenServiceRepository;
        this.refreshTokenTtl = Duration.ofDays(refershTokenDays);
    }

    // Create a new refresh token and returns the RAW value (to put in the cookie).

    @Transactional
    public String create(User user){
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        refreshTokenRepository.save(new RefreshToken(user, hash(rawToken), Instant.now().plus(refreshTokenTtl)));
        return rawToken;
    }

    // Rotation: the old token is revoked and a new one is issued.
    // If a revoked token is used again, someone may have stolen it -> revoke All tokens of that user

    /**
     * Rotation: the old token is revoked and a new one is issued.
     * If a revoked token is used again, someone may have stolen it -> revoke ALL tokens of that user.
     */
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public RotationResult rotate(String rawToken) {
        RefreshToken existing = findValidOrThrow(rawToken);
        existing.revoke();
        User user = existing.getUser();
        return new RotationResult(user, create(user));
    }

    @Transactional
    public void revoke(String rawToken){
        refreshTokenRepository.findByTokenHash(hash(rawToken)).ifPresent(RefreshToken::revoke);
    }

    public Duration getRefreshTokenTtl() {
        return refreshTokenTtl;
    }

    private RefreshToken findValidOrThrow(String rawToken){
        if (rawToken == null || rawToken.isBlank()){
            throw new InvalidTokenException("Refresh token is missing");
        }
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid, Please login"));

        if(token.isRevoked()){
            refreshTokenRepository.revokeAllForUser(token.getUser());
            throw new InvalidTokenException("Refresh Token was already used, Please log in again");
        }

        if(token.isExpired()){
            throw new InvalidTokenException("Refresh Token expired, Please login in again");
        }
        return token;
    }

    private static String hash(String value){
        try{
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    public record RotationResult(User user, String newRawToken) {
    }
}


