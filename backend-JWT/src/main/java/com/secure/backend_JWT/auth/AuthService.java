package com.secure.backend_JWT.auth;

import com.secure.backend_JWT.security.JwtService;
import com.secure.backend_JWT.user.Role;
import com.secure.backend_JWT.user.User;
import com.secure.backend_JWT.user.UserRepository;
import com.secure.backend_JWT.user.UserResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtService jwtService,
                       RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(email);
        }
        User user = new User(request.name().trim(), email,
                passwordEncoder.encode(request.password()), Role.USER);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();

        // Calls CustomUserDetailsService + BCrypt. Throws BadCredentialsException if wrong.
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));

        User user = userRepository.findByEmail(email).orElseThrow();
        return issueTokens(user, refreshTokenService.create(user));
    }

    // Token reuse: we revoke all tokens AND throw. The revoke must still be saved.
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public AuthResult refresh(String rawRefreshToken) {
        RefreshTokenService.RotationResult rotation = refreshTokenService.rotate(rawRefreshToken);
        return issueTokens(rotation.user(), rotation.newRawToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null) {
            refreshTokenService.revoke(rawRefreshToken);
        }
    }

    private AuthResult issueTokens(User user, String rawRefreshToken) {
        String accessToken = jwtService.generateAccessToken(user);
        AuthResponse body = AuthResponse.bearer(accessToken,
                jwtService.getAccessTokenExpirationInMs(), UserResponse.from(user));
        return new AuthResult(body, rawRefreshToken);
    }

    /** JSON body for React + the raw refresh token for the cookie (controller sets it). */
    public record AuthResult(AuthResponse body, String refreshToken) {
    }
}