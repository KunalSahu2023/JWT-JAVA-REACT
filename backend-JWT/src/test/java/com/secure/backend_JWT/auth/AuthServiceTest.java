package com.secure.backend_JWT.auth;

import com.secure.backend_JWT.security.JwtService;
import com.secure.backend_JWT.user.Role;
import com.secure.backend_JWT.user.User;
import com.secure.backend_JWT.user.UserRepository;
import com.secure.backend_JWT.user.UserResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks // creates a real AuthService and passes the 5 mocks into its constructor
    private AuthService authService;

    private final User kunal = new User("Kunal", "kunal@test.com", "ENCODED", Role.USER);

    // ---------- register ----------

    @Test
    void register_normalisesInput_encodesPassword_andAlwaysCreatesUSER() {
        when(userRepository.existsByEmail("kunal@test.com")).thenReturn(false);
        when(passwordEncoder.encode("Password1")).thenReturn("ENCODED");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0)); // return what was saved

        UserResponse response = authService.register(
                new RegisterRequest("  Kunal ", "  Kunal@Test.COM ", "Password1"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("Kunal", saved.getValue().getName());              // trimmed
        assertEquals("kunal@test.com", saved.getValue().getEmail());    // trimmed + lower-case
        assertEquals("ENCODED", saved.getValue().getPassword());        // never the raw password
        assertEquals(Role.USER, saved.getValue().getRole());            // client can't choose ADMIN
        assertEquals("kunal@test.com", response.email());
    }

    @Test
    void register_withTakenEmail_throws_andNeverSavesOrHashes() {
        when(userRepository.existsByEmail("kunal@test.com")).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> authService.register(new RegisterRequest("K", "kunal@test.com", "Password1")));

        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any()); // no wasted BCrypt work
    }

    // ---------- login ----------

    @Test
    void login_withCorrectPassword_returnsAccessTokenAndRefreshToken() {
        when(userRepository.findByEmail("kunal@test.com")).thenReturn(Optional.of(kunal));
        when(refreshTokenService.create(kunal)).thenReturn("raw-refresh-token");
        when(jwtService.generateAccessToken(kunal)).thenReturn("jwt-access-token");
        when(jwtService.getAccessTokenExpirationInMs()).thenReturn(900_000L);

        AuthService.AuthResult result = authService.login(new LoginRequest(" KUNAL@test.com ", "Password1"));

        // the AuthenticationManager got the normalised email + the raw password
        ArgumentCaptor<UsernamePasswordAuthenticationToken> auth =
                ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);
        verify(authenticationManager).authenticate(auth.capture());
        assertEquals("kunal@test.com", auth.getValue().getPrincipal());
        assertEquals("Password1", auth.getValue().getCredentials());

        assertEquals("jwt-access-token", result.body().accessToken());
        assertEquals("Bearer", result.body().tokenType());
        assertEquals(900_000L, result.body().expiresInMs());
        assertEquals("raw-refresh-token", result.refreshToken()); // goes into the cookie
    }

    @Test
    void login_withWrongPassword_throws_andIssuesNoTokens() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("kunal@test.com", "wrong")));

        verifyNoInteractions(jwtService, refreshTokenService); // nothing issued
        verify(userRepository, never()).findByEmail(any());
    }

    // ---------- refresh / logout ----------

    @Test
    void refresh_returnsNewAccessToken_andTheRotatedRefreshToken() {
        when(refreshTokenService.rotate("old-refresh"))
                .thenReturn(new RefreshTokenService.RotationResult(kunal, "new-refresh"));
        when(jwtService.generateAccessToken(kunal)).thenReturn("new-jwt");

        AuthService.AuthResult result = authService.refresh("old-refresh");

        assertEquals("new-jwt", result.body().accessToken());
        assertEquals("new-refresh", result.refreshToken()); // NOT the old one
    }

    @Test
    void logout_revokesToken_andIgnoresMissingCookie() {
        authService.logout("some-refresh");
        verify(refreshTokenService).revoke("some-refresh");

        authService.logout(null);
        verifyNoMoreInteractions(refreshTokenService); // null -> nothing happened
    }
}
