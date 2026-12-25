package io.github.bambino48.financecli.adapter.in.cli;

import io.github.bambino48.financecli.adapter.out.file.BackupVerification;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

@Command(name = "backup-verify", description = "Verify an encrypted PostgreSQL backup without restoring it.")
final class BackupVerifyCliCommand implements Callable<Integer> {
    @Spec
    private CommandSpec spec;

    @Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Show this help message and exit.")
    private boolean help;

    @Option(names = "--file", required = true, description = "Existing encrypted .dump.gpg backup.")
    private Path file;

    @Option(names = "--pg-restore", required = true, description = "Absolute path to a trusted pg_restore executable.")
    private Path pgRestore;

    @Option(names = "--gpg", required = true, description = "Absolute path to a trusted GnuPG executable.")
    private Path gpg;

    @Option(names = "--keyring", required = true, description = "Absolute path to the recovery GnuPG home.")
    private Path keyring;

    @Option(names = "--sha256", description = "Optional expected SHA-256 from a trusted record.")
    private String digest;

    @FunctionalInterface
    interface Verification {
        boolean verify(Path file, Path pgRestore, Path gpg, Path keyring, String digest) throws IOException;
    }

    private final Verification verification;

    BackupVerifyCliCommand() {
        this(new BackupVerification()::verify);
    }

    BackupVerifyCliCommand(Verification verification) {
        this.verification = verification;
    }

    static void requireDigest(String digest) {
        if (!digest.matches("[0-9a-fA-F]{64}")) {
            throw new CliErrors.InputException("Use a 64-character hexadecimal SHA-256 digest.");
        }
    }

    @Override
    public Integer call() {
        BackupCliCommand.requireBackupName(file);
        BackupCliCommand.requireTools(pgRestore, gpg, keyring);
        if (digest != null) {
            requireDigest(digest);
        }
        try {
            if (!verification.verify(file, pgRestore, gpg, keyring, digest)) {
                throw new CliErrors.OperationRejectedException("Backup integrity verification failed.");
            }
        } catch (IOException exception) {
            throw new CliErrors.BackupVerificationException();
        }
        spec.commandLine().getOut().println("Encrypted backup integrity verified.");
        return 0;
    }
}
