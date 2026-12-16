package ku.restaurant.security;

import org.springframework.security.core.AuthenticationException;

// Lab 9: the Google ID token could not be verified
public class InvalidGoogleTokenException extends AuthenticationException {
    public InvalidGoogleTokenException(String message) {
        super(message);
    }

    public InvalidGoogleTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
