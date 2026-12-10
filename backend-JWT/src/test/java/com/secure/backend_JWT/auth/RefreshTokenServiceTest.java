package com.secure.backend_JWT.auth;

import com.secure.backend_JWT.user.RefreshToken;
import com.secure.backend_JWT.user.RefreshTokenRepository;
import com.secure.backend_JWT.user.Role;
import com.secure.backend_JWT.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class) // no Spring, no database: just this class + fake repository
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository repository; // a fake: returns what we tell it, records every call

    private RefreshTokenService service;
    private final User user = new User("Kunal", "kunal@test.com", "hash", Role.USER);

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repository, 7); // 7 days, like application.properties
    }

    /** Calls create() and returns the entity the service tried to save. */
    private RefreshToken createAndCaptureSaved(String[] rawOut) {
        rawOut[0] = service.create(user);
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository, atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void create_savesHashNotRawToken() {
        String[] raw = new String[1];
        RefreshToken saved = createAndCaptureSaved(raw);

        assertNotEquals(raw[0], saved.getTokenHash());      // DB never sees the raw value
        assertEquals(64, saved.getTokenHash().length());    // SHA-256 = 64 hex chars
        assertSame(user, saved.getUser());
        assertFalse(saved.isRevoked());
        Duration ttl = Duration.between(Instant.now(), saved.getExpiresAt());
        assertTrue(ttl.toHours() >= 167 && ttl.toHours() <= 168); // ~7 days
    }

    @Test
    void create_givesDifferentTokenEveryTime() {
        assertNotEquals(service.create(user), service.create(user)); // SecureRandom
    }

    @Test
    void rotate_revokesOldAndIssuesNew() {
        String[] raw = new String[1];
        RefreshToken stored = createAndCaptureSaved(raw);
        // the service hashes the raw token again; same input -> same hash -> finds our token
        when(repository.findByTokenHash(stored.getTokenHash())).thenReturn(Optional.of(stored));

        RefreshTokenService.RotationResult result = service.rotate(raw[0]);

        assertTrue(stored.isRevoked());                     // old one is dead
        assertNotEquals(raw[0], result.newRawToken());      // new one issued
        assertSame(user, result.user());
        verify(repository, times(2)).save(any(RefreshToken.class)); // create() + create() inside rotate
    }

    @Test
    void rotate_withRevokedToken_revokesAllTokensOfUser_andThrows() {
        String[] raw = new String[1];
        RefreshToken stored = createAndCaptureSaved(raw);
        stored.revoke(); // it was already used once
        when(repository.findByTokenHash(stored.getTokenHash())).thenReturn(Optional.of(stored));

        InvalidTokenException ex = assertThrows(InvalidTokenException.class, () -> service.rotate(raw[0]));

        assertTrue(ex.getMessage().contains("already used"));
        verify(repository).revokeAllForUser(user); // REUSE DETECTION fired
    }

    @Test
    void rotate_withExpiredToken_throws_butDoesNotRevokeAll() {
        RefreshToken expired = new RefreshToken(user, "x".repeat(64), Instant.now().minusSeconds(1));
        when(repository.findByTokenHash(any())).thenReturn(Optional.of(expired));

        assertThrows(InvalidTokenException.class, () -> service.rotate("some-raw-token"));

        verify(repository, never()).revokeAllForUser(any());
    }

    @Test
    void rotate_withUnknownToken_throws() {
        when(repository.findByTokenHash(any())).thenReturn(Optional.empty());

        assertThrows(InvalidTokenException.class, () -> service.rotate("does-not-exist"));
    }

    @Test
    void rotate_withMissingToken_throws_withoutTouchingDatabase() {
        assertThrows(InvalidTokenException.class, () -> service.rotate(null));
        assertThrows(InvalidTokenException.class, () -> service.rotate("  "));

        verifyNoInteractions(repository);
    }
}
