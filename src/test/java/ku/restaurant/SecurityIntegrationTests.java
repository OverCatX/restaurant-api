package ku.restaurant;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;
import ku.restaurant.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource("classpath:test.properties")
@ExtendWith(OutputCaptureExtension.class)
class SecurityIntegrationTests {

    private static final String JWT_SECRET =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ---------- helpers ----------

    private void signup(String username, String password, String name) throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s","name":"%s"}
                                """.formatted(username, password, name)))
                .andExpect(status().isOk());
    }

    private Cookie login(String username, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).startsWith(SecurityConfig.AUTH_COOKIE_NAME + "=");
        String token = setCookie.substring(setCookie.indexOf('=') + 1, setCookie.indexOf(';'));
        return new Cookie(SecurityConfig.AUTH_COOKIE_NAME, token);
    }

    private Cookie userCookie(String username) throws Exception {
        signup(username, "password123", "Jenny Smith");
        return login(username, "password123");
    }

    private Cookie adminCookie(String username) throws Exception {
        signup(username, "password123", "Boss Trump");
        User boss = userRepository.findByUsername(username);
        boss.setRole("ROLE_ADMIN");
        userRepository.save(boss);
        return login(username, "password123");
    }

    private String restaurantJson(String name, double rating) {
        return """
                {"name":"%s","rating":%s,"location":"Bangkhen"}
                """.formatted(name, rating);
    }

    // ---------- Lab 2 / 4: signup, login, validation, error handling ----------

    @Test
    void signupValidatesInput() throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Jenny\",\"username\":\"aa\",\"password\":\"bb\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").value("Username must be 4-50 characters in length"))
                .andExpect(jsonPath("$.password").value("Password must be 8-128 characters in length"));
    }

    @Test
    void duplicateUsernameIsRejectedWithEntityExistsHandler() throws Exception {
        signup("dupuser", "password123", "Dup User");
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dup\",\"username\":\"dupuser\",\"password\":\"password123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Error: Username is already taken"));
    }

    @Test
    void malformedJsonGives400() throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Malformed JSON request"));
    }

    @Test
    void loginSetsSecureHttpOnlyCookieAndLogsRoles(CapturedOutput output) throws Exception {
        signup("jenny", "pr3ttypass", "Jenny Smith");
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"jenny\",\"password\":\"pr3ttypass\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Successfully logged in"))
                .andReturn();

        String setCookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).contains("__Host-token=", "HttpOnly", "Secure", "SameSite=Strict", "Path=/");
        assertThat(output).contains("jenny has successfully logged in with roles [ROLE_USER]");
    }

    @Test
    void wrongPasswordGives401AndIsLogged(CapturedOutput output) throws Exception {
        signup("wrongpw", "password123", "Wrong Pw");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"wrongpw\",\"password\":\"nottheone\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Invalid username or password"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nobody\",\"password\":\"nottheone\"}"))
                .andExpect(status().isUnauthorized());

        assertThat(output).contains("Failed login attempt [incorrect PASSWORD]");
        assertThat(output).contains("Failed login attempt [incorrect USERNAME]");
    }

    // ---------- Lab 3: RBAC + authorization logs ----------

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/restaurants")).andExpect(status().isUnauthorized());
    }

    @Test
    void userCanReadButNotWrite(CapturedOutput output) throws Exception {
        Cookie user = userCookie("readonly");

        mvc.perform(get("/api/restaurants").cookie(user)).andExpect(status().isOk());
        mvc.perform(post("/api/restaurants").cookie(user).contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Not Allowed", 4)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/restaurants/00000000-0000-0000-0000-000000000000").cookie(user))
                .andExpect(status().isForbidden());

        assertThat(output).contains(
                "Access DENIED: user 'readonly' with roles [ROLE_USER] tried to access POST /api/restaurants");
        assertThat(output).contains(
                "Access GRANTED: user 'readonly' with roles [ROLE_USER] to GET /api/restaurants");
    }

    @Test
    void adminCanManageRestaurants() throws Exception {
        Cookie admin = adminCookie("boss");

        MvcResult created = mvc.perform(post("/api/restaurants").cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Art of Coffee", 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Art of Coffee"))
                .andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        // duplicate name -> EntityExistsException handler
        mvc.perform(post("/api/restaurants").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Art of Coffee", 4)))
                .andExpect(status().isBadRequest());

        // invalid rating -> validation handler
        mvc.perform(post("/api/restaurants").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Too Good", 6)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.rating").value("Rating cannot exceed 5"));

        mvc.perform(get("/api/restaurants/" + id).cookie(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/restaurants/name/Art of Coffee").cookie(admin)).andExpect(status().isOk());

        mvc.perform(put("/api/restaurants").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"%s\",\"name\":\"Art of Coffee\",\"rating\":4.5,\"location\":\"Bangkhen\"}"
                                .formatted(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(4.5));

        mvc.perform(delete("/api/restaurants/" + id).cookie(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/restaurants/" + id).cookie(admin))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Restaurant not found"));
        mvc.perform(get("/api/restaurants/not-a-uuid").cookie(admin))
                .andExpect(status().isBadRequest());
    }

    // ---------- Lab 6: pagination ----------

    @Test
    void paginationWorksAndIsBounded() throws Exception {
        Cookie admin = adminCookie("pager");
        for (int i = 0; i < 12; i++) {
            mvc.perform(post("/api/restaurants").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                            .content(restaurantJson("Page Test " + (char) ('A' + i), 3)))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/restaurants?offset=0&pageSize=5").cookie(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.page.size").value(5));
        mvc.perform(get("/api/restaurants?pageSize=100000").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/restaurants?sortBy=password").cookie(admin)).andExpect(status().isBadRequest());
    }

    // ---------- Homework: JWT errors go through GlobalExceptionHandler ----------

    @Test
    void tamperedTokenIsHandledByGlobalExceptionHandler(CapturedOutput output) throws Exception {
        Cookie user = userCookie("tamper");
        String token = user.getValue();
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        mvc.perform(get("/api/restaurants").cookie(new Cookie(SecurityConfig.AUTH_COOKIE_NAME, tampered)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Invalid JWT token"));
        mvc.perform(get("/api/restaurants").cookie(new Cookie(SecurityConfig.AUTH_COOKIE_NAME, "garbage")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Invalid JWT token"));
        assertThat(output).contains("GlobalExceptionHandler");
    }

    @Test
    void expiredTokenIsHandledByGlobalExceptionHandler() throws Exception {
        String expired = Jwts.builder()
                .subject("someone")
                .issuedAt(new Date(System.currentTimeMillis() - 7_200_000))
                .expiration(new Date(System.currentTimeMillis() - 3_600_000))
                .signWith(Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
        mvc.perform(get("/api/restaurants").cookie(new Cookie(SecurityConfig.AUTH_COOKIE_NAME, expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("JWT token is expired"));
    }

    // ---------- Lab 8: /me with role, logout revokes token, secure headers ----------

    @Test
    void meReturnsUserAndRole() throws Exception {
        Cookie user = userCookie("meuser");
        mvc.perform(get("/api/auth/me").cookie(user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("meuser"))
                .andExpect(jsonPath("$.name").value("Jenny Smith"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheToken() throws Exception {
        Cookie user = userCookie("leaver");
        mvc.perform(get("/api/restaurants").cookie(user)).andExpect(status().isOk());

        MvcResult result = mvc.perform(post("/api/auth/logout").cookie(user))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(result.getResponse().getHeader("Set-Cookie")).contains("Max-Age=0");

        mvc.perform(get("/api/restaurants").cookie(user))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("JWT token is no longer valid"));
    }

    @Test
    void secureHeadersArePresent() throws Exception {
        mvc.perform(get("/api/restaurants"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy",
                        "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void corsAllowsOnlyTheFrontendOrigin() throws Exception {
        mvc.perform(options("/api/restaurants")
                        .header("Origin", "https://localhost:3001")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://localhost:3001"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/restaurants")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    // ---------- Lab 7: column-level encryption ----------

    @Test
    void nameIsEncryptedInTheDatabase() throws Exception {
        signup("secretname", "password123", "Very Private");
        String stored = jdbcTemplate.queryForObject(
                "SELECT name FROM user_info WHERE username = 'secretname'", String.class);
        assertThat(stored).isNotEqualTo("Very Private").doesNotContain("Private");
        assertThat(userRepository.findByUsername("secretname").getName()).isEqualTo("Very Private");
    }

    // ---------- Optional admin account from .env ----------

    @Test
    void adminAccountFromEnvCanCreateRestaurants() throws Exception {
        Cookie admin = login("seedadmin", "seedadmin-pass");
        mvc.perform(get("/api/auth/me").cookie(admin))
                .andExpect(jsonPath("$.role").value("ROLE_ADMIN"));
        mvc.perform(post("/api/restaurants").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantJson("Seeded Admin Cafe", 4)))
                .andExpect(status().isOk());
    }

    // ---------- Lab 9: Google login ----------

    @Test
    void googleLoginWithoutConfigIsUnavailable() throws Exception {
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"credential\":\"abc\"}"))
                .andExpect(status().isServiceUnavailable());
    }
}
