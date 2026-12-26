package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.file.PostgreSqlRestore;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import org.postgresql.ds.PGSimpleDataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "restore", description = "Restore a verified encrypted backup into an empty recovery database.")
final class RestoreCliCommand implements Callable<Integer> {
    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--file", required = true, description = "Existing encrypted .dump.gpg backup.")
    private Path file;

    @Option(names = "--target-database", required = true, description = "Name of a distinct empty recovery database.")
    private String target;

    @Option(names = "--sha256", required = true, description = "Expected SHA-256 from a trusted backup record.")
    private String digest;

    @Option(names = "--pg-restore", required = true, description = "Absolute path to a trusted pg_restore executable.")
    private Path pgRestore;

    @Option(names = "--gpg", required = true, description = "Absolute path to a trusted GnuPG executable.")
    private Path gpg;

    @Option(names = "--keyring", required = true, description = "Absolute path to the recovery GnuPG home.")
    private Path keyring;

    @FunctionalInterface
    interface Recovery {
        PostgreSqlRestore.Result restore(
                PGSimpleDataSource target, Path file, Path pgRestore, Path gpg, Path keyring, String digest)
                throws IOException;
    }

    private final Map<String, String> environment;
    private final Recovery recovery;

    RestoreCliCommand() {
        this(
                System.getenv(),
                (target, file, pgRestore, gpg, keyring, digest) ->
                        new PostgreSqlRestore(target).restore(file, pgRestore, gpg, keyring, digest));
    }

    RestoreCliCommand(Map<String, String> environment, Recovery recovery) {
        this.environment = environment;
        this.recovery = recovery;
    }

    @Override
    public Integer call() {
        BackupCliCommand.requireBackupName(file);
        BackupCliCommand.requireTools(pgRestore, gpg, keyring);
        BackupVerifyCliCommand.requireDigest(digest);
        var source = PostgreSqlComposition.dataSource(environment);
        var name = target.toLowerCase(Locale.ROOT);
        if (name.isBlank()
                || name.equalsIgnoreCase(source.getDatabaseName())
                || name.equals("postgres")
                || name.equals("template0")
                || name.equals("template1")
                || name.contains("=")
                || name.startsWith("postgres://")
                || name.startsWith("postgresql://")) {
            throw new CliErrors.InputException("Use the name of a distinct empty recovery database.");
        }
        var settings = new HashMap<>(environment);
        settings.put("FINANCECLI_DB_NAME", target);
        try {
            return switch (recovery.restore(
                    PostgreSqlComposition.dataSource(settings), file, pgRestore, gpg, keyring, digest)) {
                case INVALID_BACKUP ->
                    throw new CliErrors.OperationRejectedException("Backup integrity verification failed.");
                case TARGET_UNAVAILABLE ->
                    throw new CliErrors.OperationRejectedException("Recovery database must be empty and available.");
                case RESTORED -> {
                    spec.commandLine().getOut().println("Encrypted backup restored.");
                    yield 0;
                }
            };
        } catch (IOException exception) {
            throw new CliErrors.RestoreException();
        }
    }
}
