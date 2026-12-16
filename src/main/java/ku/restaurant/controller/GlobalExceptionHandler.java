package ku.restaurant.controller;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import ku.restaurant.security.InvalidGoogleTokenException;
import ku.restaurant.security.RevokedJwtException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

import static ku.restaurant.util.LogSanitizer.sanitize;

/**
 * Central error handling (Lab 4) with logging (Lab 5).
 * <p>
 * Users get a short, generic message with the right HTTP status;
 * the details go to the log. Exceptions thrown inside JwtUtil / JwtAuthFilter /
 * JwtCookieAuthFilter are routed here as well (via HandlerExceptionResolver).
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ---------- Input validation (400) ----------

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationExceptions(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage()));

        logger.error("JSON Input Error: {}", errors);
        return new ResponseEntity<>(errors, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<String> handleUnreadableJson(HttpMessageNotReadableException ex) {
        logger.warn("Malformed request body: {}", sanitize(ex.getMostSpecificCause().getMessage()));
        return new ResponseEntity<>("Malformed JSON request", HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<String> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        logger.warn("Invalid value for parameter '{}': {}", ex.getName(), sanitize(ex.getValue()));
        return new ResponseEntity<>("Invalid value for parameter '" + ex.getName() + "'",
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex) {
        logger.warn("Bad request: {}", sanitize(ex.getMessage()));
        return new ResponseEntity<>("Invalid request: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    // ---------- Data (404 / 400 / 409) ----------

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<String> handleEntityNotFoundExceptions(EntityNotFoundException ex) {
        logger.warn("Entity not found: {}", ex.getMessage());
        return new ResponseEntity<>(ex.getMessage(), HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(EntityExistsException.class)
    public ResponseEntity<String> handleEntityExistsExceptions(EntityExistsException ex) {
        logger.warn("Entity already exists: {}", ex.getMessage());
        return new ResponseEntity<>("Error: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<String> handleDataIntegrity(DataIntegrityViolationException ex) {
        logger.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return new ResponseEntity<>("Request conflicts with existing data", HttpStatus.CONFLICT);
    }

    // ---------- Authentication (401) ----------

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<String> handleBadCredentialsExceptions(BadCredentialsException ex) {
        // details are logged by AuthenticationEventListener; keep the message generic
        return new ResponseEntity<>("Invalid username or password", HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(InvalidGoogleTokenException.class)
    public ResponseEntity<String> handleInvalidGoogleToken(InvalidGoogleTokenException ex) {
        logger.warn("Google login rejected: {}", ex.getMessage());
        return new ResponseEntity<>("Invalid Google token", HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<String> handleAuthenticationException(AuthenticationException ex,
                                                                HttpServletRequest request) {
        logger.warn("Authentication failed for {} {}: {}",
                request.getMethod(), sanitize(request.getRequestURI()), ex.getMessage());
        return new ResponseEntity<>("Error: Unauthorized", HttpStatus.UNAUTHORIZED);
    }

    // ---------- JWT errors (thrown in JwtUtil, forwarded by JwtAuthFilter) ----------

    @ExceptionHandler(SignatureException.class)
    public ResponseEntity<String> handleJwtSignature(SignatureException ex) {
        logger.warn("Invalid JWT signature: {}", ex.getMessage());
        return new ResponseEntity<>("Invalid JWT token", HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(MalformedJwtException.class)
    public ResponseEntity<String> handleMalformedJwt(MalformedJwtException ex) {
        logger.warn("Invalid JWT token: {}", ex.getMessage());
        return new ResponseEntity<>("Invalid JWT token", HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<String> handleExpiredJwt(ExpiredJwtException ex) {
        logger.info("JWT token is expired: {}", ex.getMessage());
        return new ResponseEntity<>("JWT token is expired", HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(UnsupportedJwtException.class)
    public ResponseEntity<String> handleUnsupportedJwt(UnsupportedJwtException ex) {
        logger.warn("JWT token is unsupported: {}", ex.getMessage());
        return new ResponseEntity<>("Invalid JWT token", HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(RevokedJwtException.class)
    public ResponseEntity<String> handleRevokedJwt(RevokedJwtException ex) {
        logger.warn("Revoked JWT token was used: {}", ex.getMessage());
        return new ResponseEntity<>("JWT token is no longer valid", HttpStatus.UNAUTHORIZED);
    }

    // any other jjwt error (e.g. a different SecurityException)
    @ExceptionHandler(JwtException.class)
    public ResponseEntity<String> handleJwt(JwtException ex) {
        logger.warn("JWT error: {}", ex.getMessage());
        return new ResponseEntity<>("Invalid JWT token", HttpStatus.UNAUTHORIZED);
    }

    // ---------- Authorization (403) ----------

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<String> handleAccessDenied(AccessDeniedException ex) {
        return new ResponseEntity<>("Error: Forbidden", HttpStatus.FORBIDDEN);
    }

    // ---------- Fallback ----------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleOtherExceptions(Exception ex, HttpServletRequest request) {
        // Spring MVC exceptions (404 no route, 405 wrong method, ...) carry their own status
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            String message = (ex instanceof ResponseStatusException rse && rse.getReason() != null)
                    ? rse.getReason()
                    : (status instanceof HttpStatus hs ? hs.getReasonPhrase() : "Error");
            logger.warn("{} {} -> {}: {}", request.getMethod(),
                    sanitize(request.getRequestURI()), status.value(), ex.getMessage());
            return new ResponseEntity<>(message, status);
        }

        // never show stack traces / internals to the user, but log them in full
        logger.error("Unexpected error on {} {}", request.getMethod(),
                sanitize(request.getRequestURI()), ex);
        return new ResponseEntity<>("Internal server error", HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
