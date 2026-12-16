package com.kbank.config;

import com.kbank.model.Role;
import com.kbank.model.User;
import com.kbank.model.UserStatus;
import com.kbank.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit checks for local-development ADMIN provisioning rules. No database or real secret is used. */
class MasterAdminProvisionerTest {

    private static final String USERNAME = "kbank_master";
    private static final String EMAIL = "kbank_master@localhost";

    private InMemoryUserRepository repository;
    private RecordingEncoder encoder;
    private MasterAdminProvisioner provisioner;

    @BeforeEach
    void setUp() {
        repository = new InMemoryUserRepository();
        encoder = new RecordingEncoder();
        provisioner = new MasterAdminProvisioner(repository, encoder, USERNAME, EMAIL);
    }

    @Test
    void absentAccountIsCreatedAsActiveAdminWithEncodedValueOnly() {
        String transientPassword = UUID.randomUUID().toString();

        provisioner.provision(transientPassword);

        User saved = repository.requireByUsername(USERNAME);
        assertEquals(Role.ADMIN, saved.getRole());
        assertEquals(UserStatus.ACTIVE, saved.getStatus());
        assertEquals(encoder.encodedValue, saved.getPasswordHash());
        assertNotEquals(transientPassword, saved.getPasswordHash());
        assertEquals(transientPassword, encoder.lastRaw);
        assertEquals(1, repository.saveCalls);
    }

    @Test
    void blankPasswordDoesNotCreateAccount() {
        provisioner.provision("   ");

        assertEquals(0, repository.count());
        assertEquals(0, repository.saveCalls);
    }

    @Test
    void existingAdminIsNotModified() {
        User existing = user(Role.ADMIN, UserStatus.ACTIVE, "existing-marker");
        repository.seed(existing);

        provisioner.provision(UUID.randomUUID().toString());

        User after = repository.requireByUsername(USERNAME);
        assertSame(existing.getPasswordHash(), after.getPasswordHash());
        assertEquals(0, repository.saveCalls);
        assertEquals(UserStatus.ACTIVE, after.getStatus());
    }

    @Test
    void existingNonAdminIsNotPromoted() {
        User existing = user(Role.CUSTOMER, UserStatus.ACTIVE, "existing-marker");
        repository.seed(existing);

        provisioner.provision(UUID.randomUUID().toString());

        User after = repository.requireByUsername(USERNAME);
        assertEquals(Role.CUSTOMER, after.getRole());
        assertSame(existing.getPasswordHash(), after.getPasswordHash());
        assertEquals(0, repository.saveCalls);
    }

    @Test
    void inactiveExistingAdminIsLeftForManualVerification() {
        User existing = user(Role.ADMIN, UserStatus.LOCKED, "existing-marker");
        repository.seed(existing);

        provisioner.provision(UUID.randomUUID().toString());

        assertEquals(UserStatus.LOCKED, repository.requireByUsername(USERNAME).getStatus());
        assertEquals(0, repository.saveCalls);
    }

    @Test
    void duplicateRaceIsHandledWithoutOverwriting() {
        repository.failOnSave = true;

        provisioner.provision(UUID.randomUUID().toString());

        assertEquals(1, repository.saveAttempts);
        assertEquals(0, repository.count());
    }

    @Test
    void provisioningMechanismsAreDisabledInProductionProfile() {
        assertProdExcluded(MasterAdminProvisioner.class);
        assertProdExcluded(AdminBootstrap.class);
    }

    private static void assertProdExcluded(Class<?> type) {
        Profile profile = type.getAnnotation(Profile.class);

        assertTrue(profile != null, "@Profile is required on " + type.getSimpleName());
        assertArrayEquals(new String[]{"!prod"}, profile.value());
    }

    private static User user(Role role, UserStatus status, String passwordMarker) {
        User user = new User();
        user.setUsername(USERNAME);
        user.setEmail(EMAIL);
        user.setPasswordHash(passwordMarker);
        user.setRole(role);
        user.setStatus(status);
        return user;
    }

    private static final class InMemoryUserRepository implements UserRepository {

        private final Map<Long, User> users = new LinkedHashMap<>();
        private long nextId = 1;
        private int saveCalls;
        private int saveAttempts;
        private boolean failOnSave;

        @Override
        public User save(User user) {
            saveAttempts++;
            if (failOnSave) {
                throw new DuplicateKeyException("simulated concurrent insert");
            }
            saveCalls++;
            User stored = copy(user);
            if (stored.getId() == null) {
                stored.setId(nextId++);
            }
            users.put(stored.getId(), stored);
            return copy(stored);
        }

        @Override
        public Optional<User> findById(Long id) {
            return Optional.ofNullable(users.get(id)).map(InMemoryUserRepository::copy);
        }

        @Override
        public Optional<User> findByUsername(String username) {
            return users.values().stream()
                    .filter(user -> username.equals(user.getUsername()))
                    .findFirst()
                    .map(InMemoryUserRepository::copy);
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return users.values().stream()
                    .filter(user -> email.equals(user.getEmail()))
                    .findFirst()
                    .map(InMemoryUserRepository::copy);
        }

        @Override
        public boolean existsByUsername(String username) {
            return findByUsername(username).isPresent();
        }

        @Override
        public boolean existsByEmail(String email) {
            return findByEmail(email).isPresent();
        }

        private void seed(User user) {
            User stored = copy(user);
            stored.setId(nextId++);
            users.put(stored.getId(), stored);
        }

        private int count() {
            return users.size();
        }

        private User requireByUsername(String username) {
            return findByUsername(username).orElseThrow();
        }

        private static User copy(User source) {
            return new User(source.getId(), source.getUsername(), source.getEmail(),
                    source.getPasswordHash(), source.getRole(), source.getStatus(),
                    source.getCreatedAt(), source.getUpdatedAt());
        }
    }

    private static final class RecordingEncoder implements PasswordEncoder {

        private final String encodedValue = "encoded-value-" + UUID.randomUUID();
        private String lastRaw;

        @Override
        public String encode(CharSequence rawPassword) {
            lastRaw = rawPassword == null ? null : rawPassword.toString();
            return encodedValue;
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            return false;
        }

        @Override
        public boolean upgradeEncoding(String encodedPassword) {
            return false;
        }
    }
}
