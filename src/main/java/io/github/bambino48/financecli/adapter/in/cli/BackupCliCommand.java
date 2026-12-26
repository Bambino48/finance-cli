package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.file.PostgreSqlBackup;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import org.postgresql.ds.PGSimpleDataSource;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "backup", description = "Create a private, encrypted PostgreSQL backup.")
final class BackupCliCommand implements Callable<Integer> {
    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--output", required = true, description = "New file ending in .dump.gpg.")
    private Path output;

    @Option(names = "--pg-dump", required = true, description = "Absolute path to a trusted pg_dump executable.")
    private Path pgDump;

    @Option(names = "--gpg", required = true, description = "Absolute path to a trusted GnuPG executable.")
    private Path gpg;

    @Option(names = "--keyring", required = true, description = "Absolute path to the approved GnuPG home.")
    private Path keyring;

    @Option(names = "--recipient", required = true, description = "Verified full OpenPGP recipient fingerprint.")
    private String fingerprint;

    @FunctionalInterface
    interface Backup {
        void write(PGSimpleDataSource database, Path output, Path pgDump, Path gpg, Path keyring, String fingerprint)
                throws IOException;
    }

    private final Map<String, String> environment;
    private final Backup backup;

    BackupCliCommand() {
        this(
                System.getenv(),
                (database, output, pgDump, gpg, keyring, fingerprint) ->
                        new PostgreSqlBackup(database).write(output, pgDump, gpg, keyring, fingerprint));
    }

    BackupCliCommand(Map<String, String> environment, Backup backup) {
        this.environment = environment;
        this.backup = backup;
    }

    @Override
    public Integer call() {
        requireBackupName(output);
        if (!fingerprint.matches("[0-9a-fA-F]{40}|[0-9a-fA-F]{64}")) {
            throw new CliErrors.InputException("Use a full hexadecimal OpenPGP recipient fingerprint.");
        }
        requireTools(pgDump, gpg, keyring);

        var database = PostgreSqlComposition.dataSource(environment);
        String name = database.getDatabaseName().toLowerCase(Locale.ROOT);
        if (name.contains("=") || name.startsWith("postgres://") || name.startsWith("postgresql://")) {
            throw new CliErrors.InputException("The backup requires a database name rather than a connection string.");
        }
        try {
            backup.write(database, output, pgDump, gpg, keyring, fingerprint);
        } catch (IOException exception) {
            throw new CliErrors.BackupException();
        }
        spec.commandLine().getOut().println("Encrypted backup created.");
        return 0;
    }

    static void requireBackupName(Path file) {
        if (file.getFileName() == null || !file.getFileName().toString().endsWith(".dump.gpg")) {
            throw new CliErrors.InputException("Use a filename ending in .dump.gpg.");
        }
    }

    static void requireTools(Path postgres, Path gpg, Path keyring) {
        if (!postgres.isAbsolute()
                || !Files.isRegularFile(postgres)
                || !Files.isExecutable(postgres)
                || !gpg.isAbsolute()
                || !Files.isRegularFile(gpg)
                || !Files.isExecutable(gpg)
                || !keyring.isAbsolute()
                || !Files.isDirectory(keyring)) {
            throw new CliErrors.InputException("Use absolute paths to trusted tools and an existing GnuPG home.");
        }
    }
}
