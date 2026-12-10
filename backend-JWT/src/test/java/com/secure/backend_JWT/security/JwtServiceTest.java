package com.secure.backend_JWT.security;

import com.secure.backend_JWT.user.Role;
import com.secure.backend_JWT.user.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;   // ✅ JUnit 5


class JwtServiceTest {

    // test-only secret (64 random bytes, Base64)
    private static final String SECRET =
            "dGVzdC1zZWNyZXQta2V5LWZvci11bml0LXRlc3RzLW9ubHktMTIzNDU2Nzg5MC1hYmNkZWZnaGlqa2xtbm9wcQ==";

    @Test
    void createsAndReadsToken() {
        JwtService jwt = new JwtService(SECRET, 60_000);
        User user = new User("Kunal", "kunal@test.com", "hash", Role.USER);

        String token = jwt.generateAccessToken(user);
        System.out.println("TOKEN = " + token);

        Claims claims = jwt.parseClaims(token);
        assertEquals("kunal@test.com", claims.getSubject());
        assertEquals("USER", claims.get("role"));
        assertEquals(3, token.split("\\.").length); // header.payload.signature
    }

    @Test
    void rejectsForgedPayload() {
        JwtService jwt = new JwtService(SECRET, 60_000);
        String token = jwt.generateAccessToken(new User("K", "k@test.com", "h", Role.USER));
        String[] parts = token.split("\\.");   // [header, payload, signature]

        // Attacker keeps the real signature but swaps in a payload that says ADMIN
        String fakePayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"k@test.com\",\"role\":\"ADMIN\"}".getBytes(StandardCharsets.UTF_8));
        String forged = parts[0] + "." + fakePayload + "." + parts[2];

        assertThrows(SignatureException.class, () -> jwt.parseClaims(forged));
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String otherSecret = "b3RoZXItc2VjcmV0LWtleS1mb3ItdW5pdC10ZXN0cy1vbmx5LTk4NzY1NDMyMTAtenl4d3Z1dHNycXBvbm1sa2o=";
        String foreignToken = new JwtService(otherSecret, 60_000)
                .generateAccessToken(new User("K", "k@test.com", "h", Role.ADMIN));

        assertThrows(SignatureException.class, () -> new JwtService(SECRET, 60_000).parseClaims(foreignToken));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwt = new JwtService(SECRET, -1_000); // already expired
        String token = jwt.generateAccessToken(new User("K", "k@test.com", "h", Role.USER));

        assertThrows(ExpiredJwtException.class, () -> jwt.parseClaims(token));
    }
}
