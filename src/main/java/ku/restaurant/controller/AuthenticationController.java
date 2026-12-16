package ku.restaurant.controller;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import ku.restaurant.dto.GoogleAuthRequest;
import ku.restaurant.dto.LoginRequest;
import ku.restaurant.dto.SignupRequest;
import ku.restaurant.dto.UserInfoResponse;
import ku.restaurant.entity.User;
import ku.restaurant.security.JwtUtil;
import ku.restaurant.security.SecurityConfig;
import ku.restaurant.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.http.Cookie;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;

import static ku.restaurant.util.LogSanitizer.sanitize;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private static final Logger logger = LoggerFactory.getLogger(AuthenticationController.class);

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtils;
    private final String googleClientId;
    private final GoogleIdTokenVerifier googleVerifier;

    @Autowired
    public AuthenticationController(UserService userService,
                                    AuthenticationManager authenticationManager,
                                    JwtUtil jwtUtils,
                                    @Value("${google.clientId}") String googleClientId) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
        this.googleClientId = googleClientId;
        // build the verifier once (it caches Google's public keys)
        this.googleVerifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(googleClientId))
                .build();
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest request) {
        // a wrong username/password throws BadCredentialsException -> GlobalExceptionHandler (401)
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String token = jwtUtils.generateToken(userDetails.getUsername());

        // Lab 8: the token goes into an HttpOnly cookie instead of the response body
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookie(token).toString())
                .body(Map.of("message", "Successfully logged in"));
    }

    @PostMapping("/signup")
    public ResponseEntity<String> registerUser(@Valid @RequestBody SignupRequest request) {
        // an existing username throws EntityExistsException -> GlobalExceptionHandler (400)
        User user = userService.createUser(request);
        logger.info("New user '{}' registered with role [{}] at {}",
                sanitize(user.getUsername()), user.getRole(), Instant.now());
        return ResponseEntity.ok("User registered successfully!");
    }

    // Lab 9: Single sign-on with Google
    @PostMapping("/google")
    public ResponseEntity<?> loginWithGoogle(@Valid @RequestBody GoogleAuthRequest request)
            throws IOException {
        if (!StringUtils.hasText(googleClientId))
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("Google login is not configured");

        GoogleIdToken idToken;
        try {
            idToken = googleVerifier.verify(request.getCredential());
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new BadCredentialsException("Invalid Google token", e);
        }
        if (idToken == null)
            throw new BadCredentialsException("Invalid Google token");

        GoogleIdToken.Payload payload = idToken.getPayload();
        if (!Boolean.TRUE.equals(payload.getEmailVerified()))
            throw new BadCredentialsException("Google email is not verified");

        String email = payload.getEmail();
        String name = (String) payload.get("name");

        User user = userService.findOrCreateGoogleUser(email, name);
        String token = jwtUtils.generateToken(user.getUsername());

        logger.info("{} has successfully logged in with Google with roles [{}] at {}",
                sanitize(user.getUsername()), user.getRole(), Instant.now());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookie(token).toString())
                .body(Map.of("message", "Successfully logged in using Google"));
    }

    // Lab 8: the frontend cannot read the HttpOnly cookie, so it asks who is logged in
    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("No auth token");
        }
        User user = userService.getUserByUsername(authentication.getName());
        return ResponseEntity.ok(
                new UserInfoResponse(user.getUsername(), user.getName(), user.getRole()));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        String token = extractTokenFromCookie(request);
        if (token != null) {
            String username = jwtUtils.invalidateToken(token);
            if (username != null)
                logger.info("{} has logged out at {}", sanitize(username), Instant.now());
        }

        // Clear cookie - expires immediately
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearedCookie().toString())
                .body("Logged out");
    }

    private ResponseCookie authCookie(String token) {
        return ResponseCookie.from(SecurityConfig.AUTH_COOKIE_NAME, token)
                .httpOnly(true)          // Javascript cannot read cookie
                .secure(true)            // HTTPS only
                .path("/")
                .maxAge(jwtUtils.getJwtExpirationMs() / 1000)  // same lifetime as the JWT
                .sameSite("Strict")
                .build();
    }

    private ResponseCookie clearedCookie() {
        return ResponseCookie.from(SecurityConfig.AUTH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(true)
                .path("/")
                .maxAge(0)
                .sameSite("Strict")
                .build();
    }

    private String extractTokenFromCookie(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, SecurityConfig.AUTH_COOKIE_NAME);
        return cookie == null || !StringUtils.hasText(cookie.getValue()) ? null : cookie.getValue();
    }
}
