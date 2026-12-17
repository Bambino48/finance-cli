package io.github.bambino48.financecli.adapter.out.persistence;

import java.util.Objects;
import org.flywaydb.core.Flyway;

/** Applies and verifies the immutable PostgreSQL schema history. */
public final class PostgreSqlMigrationManager {
    private static final String SCHEMA = "financecli";

    private final Flyway flyway;

    public PostgreSqlMigrationManager(String jdbcUrl, String username, String password) {
        flyway = Flyway.configure()
                .dataSource(
                        requireText(jdbcUrl, "jdbcUrl"),
                        requireText(username, "username"),
                        Objects.requireNonNull(password, "password must not be null"))
                .schemas(SCHEMA)
                .defaultSchema(SCHEMA)
                .locations("classpath:db/migration")
                .validateMigrationNaming(true)
                .cleanDisabled(true)
                .baselineOnMigrate(false)
                .load();
    }

    /** Migrates pending versions, then verifies every applied checksum. */
    public int migrateAndValidate() {
        int migrationsExecuted = flyway.migrate().migrationsExecuted;
        flyway.validate();
        return migrationsExecuted;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
