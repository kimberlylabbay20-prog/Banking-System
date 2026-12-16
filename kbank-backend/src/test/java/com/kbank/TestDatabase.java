package com.kbank;

import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Single place that decides which PostgreSQL instance the integration tests
 * talk to.
 * <p>
 * Default (unchanged): a disposable {@code postgres:17-alpine} container is
 * started and stopped by the JUnit Testcontainers extension.
 * <p>
 * Docker-free fallback: when {@code KBANK_TEST_DB_URL} is set, the same tests
 * run against an already-running PostgreSQL database. The matching
 * {@code KBANK_TEST_DB_USERNAME} and {@code KBANK_TEST_DB_PASSWORD} variables
 * are then required. Only the datasource wiring changes - the Flyway
 * migrations, production code and every assertion are identical, so no test
 * is skipped or weakened.
 */
final class TestDatabase {

    private static final String IMAGE = "postgres:17-alpine";

    private static final String URL_ENV = "KBANK_TEST_DB_URL";
    private static final String USERNAME_ENV = "KBANK_TEST_DB_USERNAME";
    private static final String PASSWORD_ENV = "KBANK_TEST_DB_PASSWORD";

    private TestDatabase() {
    }

    /**
     * The database handle expected by the test classes: a real container when
     * Docker is the chosen mechanism, otherwise a passive adapter for the
     * externally managed database.
     */
    static PostgreSQLContainer<?> postgres() {
        String url = value(URL_ENV);
        if (url == null) {
            return new PostgreSQLContainer<>(IMAGE);
        }
        String username = required(USERNAME_ENV);
        String password = required(PASSWORD_ENV);
        return new ExternalPostgres(url, username, password);
    }

    private static String value(String name) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String required(String name) {
        String value = value(name);
        if (value == null) {
            throw new IllegalStateException(name + " must be set when " + URL_ENV + " is set");
        }
        return value;
    }

    /**
     * Reports the connection details of a database that is already running and
     * never starts or stops anything, so no Docker daemon is contacted.
     */
    private static final class ExternalPostgres extends PostgreSQLContainer<ExternalPostgres> {

        private final String url;
        private final String username;
        private final String password;

        private ExternalPostgres(String url, String username, String password) {
            super(IMAGE);
            this.url = url;
            this.username = username;
            this.password = password;
        }

        @Override
        public void start() {
            // The external database is managed outside this test run.
        }

        @Override
        public void stop() {
            // Never terminate a database this process did not create.
        }

        @Override
        public boolean isRunning() {
            return true;
        }

        @Override
        public String getJdbcUrl() {
            return url;
        }

        @Override
        public String getUsername() {
            return username;
        }

        @Override
        public String getPassword() {
            return password;
        }
    }
}
