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

import java.util.Optional;

/**
 * Local-development provisioning for the required {@code kbank_master} ADMIN
 * identity. The password is read only from {@link #PASSWORD_ENV}; it is never
 * accepted from source, configuration, a request, or a chat message.
 *
 * <p>The provisioner is idempotent. It never overwrites an existing password,
 * never promotes an existing non-ADMIN account, and is not active in the
 * {@code prod} profile.
 */
@Component
@Profile("!prod")
public final class MasterAdminProvisioner implements ApplicationRunner {

    static final String PASSWORD_ENV = "KBANK_ADMIN_PASSWORD";
    private static final Logger LOG = LoggerFactory.getLogger(MasterAdminProvisioner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String email;

    public MasterAdminProvisioner(UserRepository userRepository,
                                  PasswordEncoder passwordEncoder,
                                  @Value("${admin.master.username:kbank_master}") String username,
                                  @Value("${admin.master.email:kbank_master@localhost}") String email) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username == null ? "" : username.trim();
        this.email = email == null ? "" : email.trim();
    }

    @Override
    public void run(ApplicationArguments args) {
        provision(System.getenv(PASSWORD_ENV));
    }

    /** Package-private so unit tests can exercise the rules without a real secret. */
    void provision(String password) {
        if (username.length() < 3 || username.length() > 50) {
            LOG.error("Master admin provisioning stopped: configured username violates the existing 3-50 character rule");
            return;
        }

        Optional<User> existing = userRepository.findByUsername(username);
        if (existing.isPresent()) {
            reportExisting(existing.get());
            return;
        }

        if (password == null || password.isBlank()) {
            LOG.info("Master admin provisioning skipped: {} is not configured in the process environment",
                    PASSWORD_ENV);
            return;
        }
        if (email.isBlank() || email.length() > 255 || email.indexOf('@') <= 0
                || email.indexOf('@') == email.length() - 1 || email.contains(" ")) {
            LOG.error("Master admin provisioning stopped: configured email is not valid");
            return;
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(Role.ADMIN);
        user.setStatus(UserStatus.ACTIVE);

        try {
            userRepository.save(user);
            LOG.info("Master admin account created for username '{}'", username);
        } catch (DuplicateKeyException e) {
            LOG.warn("Master admin provisioning skipped: a concurrent account creation used the same identity");
        }
    }

    private void reportExisting(User user) {
        if (user.getRole() != Role.ADMIN) {
            LOG.error("Master admin provisioning stopped: username '{}' already exists with a conflicting role; no changes made",
                    username);
            return;
        }
        LOG.info("Master admin account '{}' already exists with role ADMIN and status {}; no changes made",
                username, user.getStatus());
    }
}
