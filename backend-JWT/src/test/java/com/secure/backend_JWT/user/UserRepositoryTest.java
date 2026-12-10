package com.secure.backend_JWT.user;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest // starts ONLY JPA + H2 (no web, no security) and rolls back after each test
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private TestEntityManager em; // lets us flush/clear the persistence context like JPA does in real life

    private User saveUser(String email) {
        return userRepository.save(new User("Test", email, "hash", Role.USER));
    }

    @Test
    void findByEmail_returnsTheSavedUser() {
        saveUser("kunal@test.com");

        assertTrue(userRepository.findByEmail("kunal@test.com").isPresent());
        assertTrue(userRepository.findByEmail("nobody@test.com").isEmpty());
    }

    @Test
    void existsByEmail_trueOnlyForSavedEmail() {
        saveUser("kunal@test.com");

        assertTrue(userRepository.existsByEmail("kunal@test.com"));
        assertFalse(userRepository.existsByEmail("other@test.com"));
    }

    @Test
    void prePersist_setsCreatedAt() {
        User user = saveUser("kunal@test.com");

        assertNotNull(user.getId());          // IDENTITY -> DB generated the id
        assertNotNull(user.getCreatedAt());   // @PrePersist ran before INSERT
    }

    @Test
    void duplicateEmail_isRejectedByDatabase() {
        saveUser("same@test.com");

        // saveAndFlush forces the INSERT now, so the UNIQUE constraint is checked immediately
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(new User("Copy", "same@test.com", "hash", Role.USER)));
    }

    @Test
    void revokeAllForUser_revokesOnlyActiveTokensOfThatUser() {
        User kunal = saveUser("kunal@test.com");
        User other = saveUser("other@test.com");
        Instant inAWeek = Instant.now().plus(7, ChronoUnit.DAYS);

        RefreshToken active1 = refreshTokenRepository.save(new RefreshToken(kunal, "a".repeat(64), inAWeek));
        RefreshToken active2 = refreshTokenRepository.save(new RefreshToken(kunal, "b".repeat(64), inAWeek));
        RefreshToken alreadyRevoked = new RefreshToken(kunal, "c".repeat(64), inAWeek);
        alreadyRevoked.revoke();
        refreshTokenRepository.save(alreadyRevoked);
        RefreshToken othersToken = refreshTokenRepository.save(new RefreshToken(other, "d".repeat(64), inAWeek));
        em.flush();

        int updated = refreshTokenRepository.revokeAllForUser(kunal);

        assertEquals(2, updated); // only the 2 ACTIVE tokens of kunal

        // @Modifying runs SQL directly in the DB; the objects in memory are now stale -> reload them
        em.clear();
        assertTrue(refreshTokenRepository.findById(active1.getId()).orElseThrow().isRevoked());
        assertTrue(refreshTokenRepository.findById(active2.getId()).orElseThrow().isRevoked());
        assertFalse(refreshTokenRepository.findById(othersToken.getId()).orElseThrow().isRevoked());
    }
}