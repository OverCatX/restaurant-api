package ku.restaurant.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.util.WebUtils;

/**
 * Lab 8: the same JWT validation as JwtAuthFilter, but the token is read from the
 * HttpOnly "__Host-token" cookie instead of the Authorization header.
 * Error handling is inherited, so it also goes through GlobalExceptionHandler.
 */
public class JwtCookieAuthFilter extends JwtAuthFilter {

    public JwtCookieAuthFilter(JwtUtil jwtUtil,
                               UserDetailsService userDetailsService,
                               HandlerExceptionResolver handlerExceptionResolver) {
        super(jwtUtil, userDetailsService, handlerExceptionResolver);
    }

    @Override
    protected String extractToken(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, SecurityConfig.AUTH_COOKIE_NAME);
        return cookie == null ? null : cookie.getValue();
    }
}
