package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlMigrationManager;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import java.util.concurrent.Callable;
import java.util.function.IntSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.flywaydb.core.api.FlywayException;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "init", description = "Initialize or upgrade the configured PostgreSQL schema with Flyway.")
final class InitCliCommand implements Callable<Integer> {
    private final IntSupplier migrate;

    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    InitCliCommand() {
        this(InitCliCommand::migrateConfiguredDatabase);
    }

    InitCliCommand(IntSupplier migrate) {
        this.migrate = migrate;
    }

    @Override
    public Integer call() {
        try {
            int applied = migrate.getAsInt();
            spec.commandLine().getOut().printf("Database schema is ready. Migrations applied: %d.%n", applied);
            return 0;
        } catch (FlywayException exception) {
            throw new CliErrors.MigrationException();
        }
    }

    private static int migrateConfiguredDatabase() {
        var source = PostgreSqlComposition.dataSource(System.getenv());
        var flyway = Logger.getLogger("org.flywaydb");
        var previous = flyway.getLevel();
        // The CLI emits fixed diagnostics. Flyway may log SQL and server error details.
        flyway.setLevel(Level.OFF);
        try {
            return new PostgreSqlMigrationManager(source).migrateAndValidate();
        } finally {
            flyway.setLevel(previous);
        }
    }
}
