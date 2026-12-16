package ku.restaurant.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import ku.restaurant.dto.SignupRequest;
import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class UserService {

    public static final String ROLE_USER = "ROLE_USER";
    public static final String PROVIDER_LOCAL = "LOCAL";
    public static final String PROVIDER_GOOGLE = "GOOGLE";

    private final UserRepository userRepository;
    private final PasswordEncoder encoder;

    @Autowired
    public UserService(UserRepository userRepository, PasswordEncoder encoder) {
        this.userRepository = userRepository;
        this.encoder = encoder;
    }

    public boolean userExists(String username) {
        return userRepository.existsByUsername(username);
    }

    public User getUserByUsername(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null)
            throw new EntityNotFoundException("User not found");
        return user;
    }

    /**
     * Creates a local account.
     *
     * @throws EntityExistsException if the username is already taken
     *                               (handled by GlobalExceptionHandler)
     */
    public User createUser(SignupRequest request) {
        if (userExists(request.getUsername()))
            throw new EntityExistsException("Username is already taken");

        User dao = new User();
        dao.setUsername(request.getUsername());
        dao.setPassword(encoder.encode(request.getPassword()));
        dao.setName(request.getName());
        dao.setRole(ROLE_USER);
        dao.setProvider(PROVIDER_LOCAL);
        dao.setCreatedAt(Instant.now());
        return userRepository.save(dao);
    }

    // Lab 9: find the Google user, or create one the first time they sign in
    public User findOrCreateGoogleUser(String email, String name) {
        User user = userRepository.findByUsername(email);
        if (user != null) {
            // never let a Google login take over an account created another way
            if (!PROVIDER_GOOGLE.equals(user.getProvider()))
                throw new EntityExistsException(
                        "An account with this email already exists with a different sign-in method");
            return user;
        }

        User dao = new User();
        dao.setUsername(email);
        dao.setName(name != null && !name.isBlank() ? name : email);
        // Spring needs a non-empty password. Use a random, never-revealed value so
        // nobody can log in to a Google account through the username/password form.
        dao.setPassword(encoder.encode(UUID.randomUUID() + UUID.randomUUID().toString()));
        dao.setRole(ROLE_USER);
        dao.setProvider(PROVIDER_GOOGLE);
        dao.setCreatedAt(Instant.now());
        return userRepository.save(dao);
    }
}
