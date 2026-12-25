package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class FinanceCliTest {
    @Test
    void helpShowsExamplesForNestedCommandsAndRejectsUnknownTopicsSafely() {
        assertThat(cli.execute("help", "transaction", "search")).isZero();
        assertThat(output.toString())
                .contains("Usage: finance-cli transaction search", "Example:", "--sort AMOUNT_DESC");
        output.getBuffer().setLength(0);
        assertThat(cli.execute("help", "transaction", "synthetic-secret")).isEqualTo(2);
        assertThat(errors.toString()).contains("Unknown help topic").doesNotContain("synthetic-secret");
        assertThat(output.toString()).isEmpty();
    }

    @Test
    void noColorDisablesForcedAnsiForNestedHelpAndRestoresTheScheme() {
        var scheme = CommandLine.Help.defaultColorScheme(CommandLine.Help.Ansi.ON);
        cli.setColorScheme(scheme);
        assertThat(cli.execute("account", "create", "--no-color", "--help")).isZero();
        assertThat(output.toString()).contains("Example:", "--name Cash").doesNotContain("\u001b");
        assertThat(cli.getColorScheme()).isSameAs(scheme);
    }

    @Test
    void redactsFailuresFromNestedCommandsAndUsesStderr() {
        registerFixture("fixture", () -> {
            throw new IllegalStateException("synthetic sensitive detail");
        });
        assertThat(cli.execute("fixture")).isEqualTo(3);
        assertThat(errors.toString().strip()).isEqualTo("The command failed unexpectedly.");
        assertThat(output.toString()).isEmpty();
    }

    @Test
    void preservesBusinessRejectionsForNestedCommands() {
        registerFixture("duplicate", () -> {
            throw new io.github.bambino48.financecli.application.exception.AccountAlreadyExistsException();
        });
        registerFixture("missing", () -> {
            throw new io.github.bambino48.financecli.application.exception.CategoryNotFoundException();
        });
        assertThat(cli.execute("duplicate")).isEqualTo(1);
        assertThat(cli.execute("missing")).isEqualTo(1);
        assertThat(errors.toString()).contains("already exists", "Category not found");
        assertThat(output.toString()).isEmpty();
    }

    private void registerFixture(String name, Runnable operation) {
        cli.addSubcommand(name, new CommandLine(CommandLine.Model.CommandSpec.wrapWithoutInspection(operation)));
    }

    @Test
    void discoversFinancialCommandsAndShowsNestedHelp() {
        assertThat(cli.execute("--help")).isZero();
        assertThat(output.toString())
                .contains("init", "account", "category", "income", "expense", "transfer", "transaction");
        output.getBuffer().setLength(0);
        assertThat(cli.execute("account")).isZero();
        assertThat(output.toString()).contains("create", "list", "balance");
        assertThat(cli.execute("transaction", "search", "--help")).isZero();
        assertThat(output.toString()).contains("finance-cli transaction search");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void initHelpIsAvailableWithoutDatabaseConfiguration() {
        assertThat(cli.execute("help", "init")).isZero();
        assertThat(output.toString()).contains("Usage: finance-cli init", "Flyway");
        assertThat(errors.toString()).isEmpty();
    }

    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();
    private final CommandLine cli =
            FinanceCli.commandLine().setOut(new PrintWriter(output)).setErr(new PrintWriter(errors));

    @Test
    void displaysHelpWithoutArgumentsAndOnRequest() {
        assertThat(cli.execute()).isZero();
        assertThat(cli.execute("--help")).isZero();
        assertThat(output.toString()).contains("Usage: finance-cli", "--version");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void rejectsUnsafeBackupConfigurationWithoutStartingTools() {
        assertThat(cli.execute("backup", "--help")).isZero();
        assertThat(output.toString()).contains("--recipient", "--pg-dump");
        var options = new String[] {
            "backup",
            "--output",
            "fixture.dump",
            "--pg-dump",
            "pg_dump",
            "--gpg",
            "gpg",
            "--keyring",
            ".",
            "--recipient",
            "fixture"
        };
        assertThat(cli.execute(options)).isEqualTo(2);
        options[2] = "fixture.dump.gpg";
        assertThat(cli.execute(options)).isEqualTo(2);
        options[10] = "A".repeat(40);
        assertThat(cli.execute(options)).isEqualTo(2);
        assertThat(errors.toString()).contains("ending in .dump.gpg", "OpenPGP", "absolute paths");
    }

    @Test
    void backupDispatchesValidatedConfigurationAndRedactsToolErrors(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) {
        var bin = java.nio.file.Path.of(System.getProperty("java.home"), "bin");
        var executable =
                java.nio.file.Files.isRegularFile(bin.resolve("java")) ? bin.resolve("java") : bin.resolve("java.exe");
        var target = folder.resolve("fixture.dump.gpg");
        var recipient = "A".repeat(40);
        var names = new java.util.HashMap<>(java.util.Map.of(
                "FINANCECLI_DB_NAME",
                "synthetic",
                "FINANCECLI_DB_USER",
                "fixture",
                "FINANCECLI_DB_PASSWORD",
                "fixture"));
        var command = new BackupCliCommand(names, (database, output, pgDump, gpg, keyring, fingerprint) -> {
            assertThat(database.getDatabaseName()).isEqualTo("synthetic");
            assertThat(output).isEqualTo(target);
            assertThat(fingerprint).isEqualTo(recipient);
        });
        var root = CliErrors.configure(new CommandLine(command))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
        var args = new String[] {
            "--output",
            target.toString(),
            "--pg-dump",
            executable.toString(),
            "--gpg",
            executable.toString(),
            "--keyring",
            folder.toString(),
            "--recipient",
            recipient
        };
        assertThat(root.execute(args)).isZero();
        assertThat(output.toString()).contains("Encrypted backup created");
        for (String invalid : java.util.List.of("name=fixture", "postgres://fixture", "postgresql://fixture")) {
            names.put("FINANCECLI_DB_NAME", invalid);
            assertThat(root.execute(args)).isEqualTo(2);
        }
        names.put("FINANCECLI_DB_NAME", "synthetic");
        args[7] = folder.resolve("missing-keyring").toString();
        assertThat(root.execute(args)).isEqualTo(2);
        args[7] = folder.toString();

        var failure = new BackupCliCommand(names, (database, output, pgDump, gpg, keyring, fingerprint) -> {
            throw new java.io.IOException("synthetic private detail");
        });
        assertThat(CliErrors.configure(new CommandLine(failure))
                        .setErr(new PrintWriter(errors))
                        .execute(args))
                .isEqualTo(3);
        assertThat(errors.toString()).contains("Encrypted backup failed").doesNotContain("synthetic private detail");
    }

    @Test
    void backupVerificationValidatesDigestAndRedactsToolErrors(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) {
        var bin = java.nio.file.Path.of(System.getProperty("java.home"), "bin");
        var executable =
                java.nio.file.Files.isRegularFile(bin.resolve("java")) ? bin.resolve("java") : bin.resolve("java.exe");
        var args = new String[] {
            "--file",
            folder.resolve("fixture.dump.gpg").toString(),
            "--pg-restore",
            executable.toString(),
            "--gpg",
            executable.toString(),
            "--keyring",
            folder.toString(),
            "--sha256",
            "invalid"
        };
        var verified = new BackupVerifyCliCommand((file, pgRestore, gpg, keyring, digest) -> true);
        assertThat(verifyCli(verified).execute(args)).isEqualTo(2);
        args[9] = "A".repeat(64);
        assertThat(verifyCli(verified).execute(args)).isZero();
        assertThat(output.toString()).contains("Encrypted backup integrity verified.");
        assertThat(verifyCli(new BackupVerifyCliCommand((file, pgRestore, gpg, keyring, digest) -> false))
                        .execute(args))
                .isEqualTo(1);
        var unavailable = new BackupVerifyCliCommand((file, pgRestore, gpg, keyring, digest) -> {
            throw new java.io.IOException("synthetic private diagnostic");
        });
        assertThat(verifyCli(unavailable).execute(args)).isEqualTo(3);
        assertThat(errors.toString())
                .contains("64-character", "integrity verification failed", "Could not verify")
                .doesNotContain("synthetic private diagnostic");
    }

    private CommandLine verifyCli(BackupVerifyCliCommand command) {
        return CliErrors.configure(new CommandLine(command))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    @Test
    void restoreValidatesRecoveryTargetAndKeepsFailuresRedacted(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) {
        var bin = java.nio.file.Path.of(System.getProperty("java.home"), "bin");
        var executable =
                java.nio.file.Files.isRegularFile(bin.resolve("java")) ? bin.resolve("java") : bin.resolve("java.exe");
        var settings = java.util.Map.of(
                "FINANCECLI_DB_NAME", "source", "FINANCECLI_DB_USER", "fixture", "FINANCECLI_DB_PASSWORD", "fixture");
        var args = new String[] {
            "--file",
            folder.resolve("fixture.dump.gpg").toString(),
            "--pg-restore",
            executable.toString(),
            "--gpg",
            executable.toString(),
            "--keyring",
            folder.toString(),
            "--target-database",
            "source",
            "--sha256",
            "A".repeat(64)
        };
        var outcome = new java.util.concurrent.atomic.AtomicReference<>(
                io.github.bambino48.financecli.adapter.out.file.PostgreSqlRestore.Result.RESTORED);
        var command = CliErrors.configure(new CommandLine(
                        new RestoreCliCommand(settings, (target, file, pgRestore, gpg, keyring, digest) -> {
                            assertThat(target.getDatabaseName()).isEqualTo("recovery");
                            return outcome.get();
                        })))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
        for (String invalid : java.util.List.of(
                "",
                "SOURCE",
                "postgres",
                "template0",
                "template1",
                "host=fixture",
                "postgres://fixture",
                "postgresql://fixture")) {
            args[9] = invalid;
            assertThat(command.execute(args)).isEqualTo(2);
        }
        args[9] = "recovery";
        assertThat(command.execute(args)).isZero();
        assertThat(output.toString()).contains("Encrypted backup restored.");
        outcome.set(io.github.bambino48.financecli.adapter.out.file.PostgreSqlRestore.Result.INVALID_BACKUP);
        assertThat(command.execute(args)).isEqualTo(1);
        outcome.set(io.github.bambino48.financecli.adapter.out.file.PostgreSqlRestore.Result.TARGET_UNAVAILABLE);
        assertThat(command.execute(args)).isEqualTo(1);
        var broken = CliErrors.configure(new CommandLine(
                        new RestoreCliCommand(settings, (target, file, pgRestore, gpg, keyring, digest) -> {
                            throw new java.io.IOException("synthetic private detail");
                        })))
                .setErr(new PrintWriter(errors));
        assertThat(broken.execute(args)).isEqualTo(3);
        assertThat(errors.toString())
                .contains("must be empty", "integrity verification failed", "restoration failed")
                .doesNotContain("synthetic private detail");
    }

    @Test
    void displaysTheApplicationVersion() {
        assertThat(cli.execute("--version")).isZero();
        assertThat(output.toString()).contains("FinanceCLI 0.3.0");
    }

    @Test
    void rejectsInvalidInputWithoutEchoingItsValue() {
        assertThat(cli.execute("--password=synthetic-secret")).isEqualTo(2);
        assertThat(errors.toString()).contains("Use --help").doesNotContain("synthetic-secret");
        assertThat(output.toString()).isEmpty();
    }
}
