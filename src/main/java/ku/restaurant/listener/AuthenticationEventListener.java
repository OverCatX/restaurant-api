package ku.restaurant.listener;

import ku.restaurant.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.stream.Collectors;

import static ku.restaurant.util.LogSanitizer.sanitize;

// Lab 5: accountability - log successful and failed login attempts
@Component
public class AuthenticationEventListener {

    private static final Logger logger =
            LoggerFactory.getLogger(AuthenticationEventListener.class);

    private final UserService userService;

    @Autowired
    public AuthenticationEventListener(UserService userService) {
        this.userService = userService;
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        Authentication authentication = event.getAuthentication();

        // Homework: log the roles of the person who is signing in
        String roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_")) // skip non-role authorities such as FACTOR_PASSWORD
                .collect(Collectors.joining(", "));

        logger.info("{} has successfully logged in with roles [{}] at {}",
                sanitize(authentication.getName()), roles, Instant.now());
    }

    @EventListener
    public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
        // generic message to the user, detailed message in the log
        String username = String.valueOf(event.getAuthentication().getPrincipal());

        if (userService.userExists(username))
            logger.warn("Failed login attempt [incorrect PASSWORD] for user '{}'", sanitize(username));
        else
            logger.warn("Failed login attempt [incorrect USERNAME]");
    }
}
