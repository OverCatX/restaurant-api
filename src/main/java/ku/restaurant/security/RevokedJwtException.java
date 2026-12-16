package ku.restaurant.security;

import io.jsonwebtoken.JwtException;

// Thrown when a correctly signed token was invalidated by logout (Lab 8)
public class RevokedJwtException extends JwtException {
    public RevokedJwtException(String message) {
        super(message);
    }
}
