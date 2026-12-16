package ku.restaurant.config;

import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Instant;

import static ku.restaurant.util.LogSanitizer.sanitize;

/**
 * Creates the first ROLE_ADMIN account at start-up when ADMIN_USERNAME and
 * ADMIN_PASSWORD are set (in .env). Without them nothing happens, and an admin
 * can still be made by updating the role in the database (Lab 3).
 * An existing user is never changed.
 */
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public AdminAccountInitializer(UserRepository userRepository,
                                   PasswordEncoder encoder,
                                   @Value("${app.admin.username:}") String username,
                                   @Value("${app.admin.password:}") String password) {
        this.userRepository = userRepository;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password))
            return;
        if (password.length() < 8) {
            logger.warn("ADMIN_PASSWORD must be at least 8 characters - admin account not created");
            return;
        }
        if (userRepository.existsByUsername(username))
            return;

        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(encoder.encode(password));
        admin.setName("Administrator");
        admin.setRole("ROLE_ADMIN");
        admin.setProvider("LOCAL");
        admin.setCreatedAt(Instant.now());
        userRepository.save(admin);
        logger.info("Admin account '{}' created with role [ROLE_ADMIN]", sanitize(username));
    }
}
