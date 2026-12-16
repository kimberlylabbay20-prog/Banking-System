package com.kbank.config;

import com.kbank.model.Role;
import com.kbank.model.User;
import com.kbank.model.UserStatus;
import com.kbank.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("!prod")
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;
    private final String email;

    public AdminBootstrap(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${admin.bootstrap.username:}") String username,
                          @Value("${admin.bootstrap.password:}") String password,
                          @Value("${admin.bootstrap.email:admin@localhost}") String email) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username == null ? "" : username.trim();
        this.password = password == null ? "" : password;
        this.email = email == null ? "admin@localhost" : email.trim();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password == null || password.isBlank()) {
            LOG.info("Admin bootstrap skipped: no ADMIN_BOOTSTRAP_USERNAME/ADMIN_BOOTSTRAP_PASSWORD configured");
            return;
        }
        if (userRepository.existsByUsername(username)) {
            LOG.info("Admin bootstrap skipped: username '{}' already exists (existing accounts are never modified)",
                    username);
            return;
        }
        try {
            User user = new User();
            user.setUsername(username);
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(password));
            user.setRole(Role.ADMIN);
            user.setStatus(UserStatus.ACTIVE);
            userRepository.save(user);
            LOG.info("Admin bootstrap account created for username '{}'", username);
        } catch (DuplicateKeyException e) {
            LOG.warn("Admin bootstrap skipped: username or email '{}' is already in use", username);
        }
    }
}