package com.secure.backend_JWT.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired private MockMvc mockMvc;

    private static final String SEEDED_USER = "{\"email\":\"user@secureauth.dev\",\"password\":\"User@1234\"}";

    /** Logs in as the seeded user and returns the refresh token from the Set-Cookie header. */
    private String loginAndGetRefreshCookie() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(SEEDED_USER))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("refreshToken");
        assertNotNull(cookie, "login must set the refreshToken cookie");
        return cookie.getValue();
    }

    private String refreshWith(String token, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", token)))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("refreshToken");
        return cookie == null ? null : cookie.getValue();
    }

    // ---------- register: @Valid + GlobalExceptionHandler ----------

    @Test
    void register_valid_is201_withNormalisedEmail_andNoPassword() throws Exception {
        String email = "New." + UUID.randomUUID() + "@Test.com"; // unique per run (the DB is shared)

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kunal\",\"email\":\"" + email + "\",\"password\":\"Password1\"}"))
                .andExpect(status().isCreated())                                  // 201, not 200
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_invalid_is400_withFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").value("Email is not valid"))
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void register_duplicateEmail_is409() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"email\":\"USER@secureauth.dev\",\"password\":\"Password1\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---------- login: cookie flags ----------

    @Test
    void login_setsSecureRefreshCookie() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(SEEDED_USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/auth")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=604800"))); // 7 days
    }

    @Test
    void login_wrongPassword_is401_withGenericMessage() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@secureauth.dev\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    // ---------- refresh: rotation + reuse detection over real HTTP + real transactions ----------

    @Test
    void refresh_rotatesTheCookie() throws Exception {
        String first = loginAndGetRefreshCookie();

        String second = refreshWith(first, 200);

        assertNotNull(second);
        assertNotEquals(first, second); // a NEW refresh token every time
    }

    @Test
    void refresh_reusingOldToken_is401_andKillsTheNewOneToo() throws Exception {
        String first = loginAndGetRefreshCookie();
        String second = refreshWith(first, 200);      // normal rotation

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", first)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(containsString("already used")));

        refreshWith(second, 401); // reuse detection revoked ALL tokens -> noRollbackFor really worked
    }

    @Test
    void refresh_withoutCookie_is401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(containsString("missing")));
    }

    // ---------- logout ----------

    @Test
    void logout_is204_clearsCookie_andTokenStopsWorking() throws Exception {
        String token = loginAndGetRefreshCookie();

        mockMvc.perform(post("/api/auth/logout").cookie(new Cookie("refreshToken", token)))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        refreshWith(token, 401); // revoked in the DB (needs @Transactional on revoke())
    }
}