package ku.restaurant.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.Set;

/**
 * Authenticates a request from a JWT sent in the "Authorization: Bearer" header (Lab 2).
 * <p>
 * Errors are not swallowed with a catch + println any more: every exception is handed to
 * Spring MVC's HandlerExceptionResolver, so it is handled (and logged) by the
 * {@code @ExceptionHandler} methods in GlobalExceptionHandler, exactly like exceptions
 * thrown by controllers.
 * <p>
 * Not a Spring bean on purpose: SecurityConfig creates it, so Spring Boot does not also
 * register it as a plain servlet filter (which would run it twice per request).
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    // public endpoints where a stale/expired token must not block the request
    private static final Set<String> SKIPPED_PATHS = Set.of(
            "/api/auth/login", "/api/auth/signup", "/api/auth/google", "/api/auth/logout");

    private final JwtUtil jwtUtils;
    private final UserDetailsService userDetailsService;
    private final HandlerExceptionResolver handlerExceptionResolver;

    public JwtAuthFilter(JwtUtil jwtUtils,
                         UserDetailsService userDetailsService,
                         HandlerExceptionResolver handlerExceptionResolver) {
        this.jwtUtils = jwtUtils;
        this.userDetailsService = userDetailsService;
        this.handlerExceptionResolver = handlerExceptionResolver;
    }

    // Get the token from the Authorization header
    protected String extractToken(HttpServletRequest request) {
        final String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer "))
            return authHeader.substring(7);
        return null;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return SKIPPED_PATHS.contains(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String jwt = extractToken(request);

        if (StringUtils.hasText(jwt)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                // throws a JwtException if the token is invalid, expired or revoked
                jwtUtils.validateJwtToken(jwt);

                String username = jwtUtils.getUsernameFromToken(jwt);
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);

                log.debug("JWT accepted for user '{}' with roles {}",
                        userDetails.getUsername(), userDetails.getAuthorities());
            } catch (Exception e) {
                SecurityContextHolder.clearContext();
                // delegate to GlobalExceptionHandler (@ControllerAdvice)
                if (handlerExceptionResolver.resolveException(request, response, null, e) == null)
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Error: Unauthorized");
                return; // stop the chain - the error response has been written
            }
        }

        // outside the try block: exceptions from controllers are not hidden by this filter
        filterChain.doFilter(request, response);
    }
}
