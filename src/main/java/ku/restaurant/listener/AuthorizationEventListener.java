package ku.restaurant.listener;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.security.authorization.event.AuthorizationEvent;
import org.springframework.security.authorization.event.AuthorizationGrantedEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

import static ku.restaurant.util.LogSanitizer.sanitize;

/**
 * Homework (Lab 5): logs for access control (authorization).
 * Every allow/deny decision made by Spring Security is logged with the
 * username and roles of the caller and the resource they asked for.
 */
@Component
public class AuthorizationEventListener {

    private static final Logger logger =
            LoggerFactory.getLogger(AuthorizationEventListener.class);

    @EventListener
    public void onDenied(AuthorizationDeniedEvent<?> event) {
        Authentication auth = event.getAuthentication().get();
        String resource = describe(event);

        if (!isLoggedIn(auth))
            logger.warn("Access DENIED: unauthenticated request to {}", resource);
        else
            logger.warn("Access DENIED: user '{}' with roles [{}] tried to access {}",
                    sanitize(auth.getName()), roles(auth), resource);
    }

    @EventListener
    public void onGranted(AuthorizationGrantedEvent<?> event) {
        Authentication auth = event.getAuthentication().get();
        if (isLoggedIn(auth))
            logger.debug("Access GRANTED: user '{}' with roles [{}] to {}",
                    sanitize(auth.getName()), roles(auth), describe(event));
    }

    private static boolean isLoggedIn(Authentication auth) {
        return auth != null && auth.isAuthenticated()
                && !(auth instanceof AnonymousAuthenticationToken);
    }

    private static String roles(Authentication auth) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_")) // skip non-role authorities such as FACTOR_PASSWORD
                .collect(Collectors.joining(", "));
    }

    private static String describe(AuthorizationEvent event) {
        if (event.getSource() instanceof HttpServletRequest request)
            return request.getMethod() + " " + sanitize(request.getRequestURI());
        return sanitize(event.getSource());
    }
}
