package com.secure.backend_JWT.security;

import com.secure.backend_JWT.user.User;
import com.secure.backend_JWT.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest        // the REAL app: SecurityConfig, your filter, handlers, H2, DataSeeder
@AutoConfigureMockMvc  // MockMvc sends fake HTTP requests through the whole filter chain (no real port)
class SecurityChainTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Value("${app.jwt.secret}") private String secret;

    /** A real token for one of the users created by DataSeeder. */
    private String tokenFor(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return jwtService.generateAccessToken(user);
    }

    // ---------- 401: not authenticated ----------

    @Test
    void protectedEndpoint_withoutToken_is401() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    @Test
    void garbageToken_is401_invalid() throws Exception {
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid access token"));
    }

    @Test
    void expiredToken_is401_expired() throws Exception {
        User user = userRepository.findByEmail("user@secureauth.dev").orElseThrow();
        String expired = new JwtService(secret, -1_000).generateAccessToken(user); // same key, already expired

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Access token expired")); // React uses this to refresh
    }

    @Test
    void forgedAdminPayload_is401() throws Exception {
        String[] parts = tokenFor("user@secureauth.dev").split("\\.");
        String fakePayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"admin@secureauth.dev\",\"role\":\"ADMIN\"}".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + parts[0] + "." + fakePayload + "." + parts[2]))
                .andExpect(status().isUnauthorized());
    }

    // ---------- 200: authenticated ----------

    @Test
    void validToken_reachesController_asThatUser() throws Exception {
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + tokenFor("user@secureauth.dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@secureauth.dev"))
                .andExpect(jsonPath("$.password").doesNotExist()); // DTO never leaks the hash
    }

    @Test
    void stateless_noSessionCookieIsCreated() throws Exception {
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + tokenFor("user@secureauth.dev")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie")); // no JSESSIONID
    }

    // ---------- 403 vs 200: roles ----------

    @Test
    void userToken_onAdminEndpoint_is403() throws Exception {
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenFor("user@secureauth.dev")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void adminToken_onAdminEndpoint_is200() throws Exception {
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenFor("admin@secureauth.dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
    }

    // ---------- public endpoints ----------

    @Test
    void badToken_doesNotBlockPublicLogin() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header("Authorization", "Bearer abc.def.ghi") // ignored for public URLs
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@secureauth.dev\",\"password\":\"User@1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists());
    }
}