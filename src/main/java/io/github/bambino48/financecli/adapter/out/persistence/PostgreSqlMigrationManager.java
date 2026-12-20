package io.github.bambino48.financecli.adapter.out.persistence;

import java.util.Objects;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;

/** Applies and verifies the immutable PostgreSQL schema history. */
public final class PostgreSqlMigrationManager {
    private static final String SCHEMA = "financecli";

    private final Flyway flyway;

    public PostgreSqlMigrationManager(String jdbcUrl, String username, String password) {
        this(configuration()
                .dataSource(
                        requireText(jdbcUrl, "jdbcUrl"),
                        requireText(username, "username"),
                        Objects.requireNonNull(password, "password must not be null")));
    }

    public PostgreSqlMigrationManager(DataSource source) {
        this(configuration().dataSource(Objects.requireNonNull(source, "source must not be null")));
    }

    private PostgreSqlMigrationManager(FluentConfiguration configuration) {
        flyway = configuration.load();
    }

    private static FluentConfiguration configuration() {
        return Flyway.configure()
                .schemas(SCHEMA)
                .defaultSchema(SCHEMA)
                .locations("classpath:db/migration")
                .createSchemas(true)
                .validateOnMigrate(true)
                .validateMigrationNaming(true)
                .cleanDisabled(true)
                .baselineOnMigrate(false);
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
