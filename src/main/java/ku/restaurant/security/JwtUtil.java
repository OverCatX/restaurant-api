package ku.restaurant.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JwtUtil {

    private record StoredToken(String username, long expiresAtMs) {
    }

    // Key: token -> value: username (+ expiry so old entries can be purged).
    // In production these would live in an in-memory database such as Redis.
    private final Map<String, StoredToken> tokenStore = new ConcurrentHashMap<>();

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private int jwtExpirationMs;

    private SecretKey key;

    // Initializes the key after the class is instantiated and the jwtSecret is injected,
    // preventing the repeated creation of the key and enhancing performance
    @PostConstruct
    public void init() {
        // hmacShaKeyFor throws WeakKeyException if the secret is shorter than 256 bits
        this.key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    // Generate JWT token
    public String generateToken(String username) {
        long now = System.currentTimeMillis();
        long expiresAt = now + jwtExpirationMs;
        String token = Jwts.builder()
                .subject(username)
                .issuedAt(new Date(now))
                .expiration(new Date(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        tokenStore.values().removeIf(t -> t.expiresAtMs() < now);
        tokenStore.put(token, new StoredToken(username, expiresAt));
        return token;
    }

    // Get username from JWT token
    public String getUsernameFromToken(String token) {
        return Jwts.parser()
                .verifyWith(key).build()
                .parseSignedClaims(token)
                .getPayload().getSubject();
    }

    /**
     * Validate JWT token.
     * <p>
     * There is no catch clause here anymore: an invalid token makes jjwt throw
     * SignatureException, MalformedJwtException, ExpiredJwtException,
     * UnsupportedJwtException or IllegalArgumentException, and a logged-out token
     * throws RevokedJwtException. The JWT filter forwards these exceptions to
     * GlobalExceptionHandler, which logs them and returns 401.
     */
    public boolean validateJwtToken(String token) {
        Jwts.parser()
                .verifyWith(key).build()
                .parseSignedClaims(token);

        if (!tokenStore.containsKey(token))
            throw new RevokedJwtException("JWT token has been revoked");
        return true;
    }

    /**
     * Invalidate a token on logout.
     *
     * @return the username the token belonged to, or null if it was not active
     */
    public String invalidateToken(String token) {
        StoredToken removed = tokenStore.remove(token);
        return removed == null ? null : removed.username();
    }

    public int getJwtExpirationMs() {
        return jwtExpirationMs;
    }
}
