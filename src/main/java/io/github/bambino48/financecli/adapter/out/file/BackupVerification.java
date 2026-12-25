package io.github.bambino48.financecli.adapter.out.file;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Verifies authenticated decryption and archive readability without a plaintext file or database connection. */
public final class BackupVerification {
    private final PostgreSqlBackup.PipelineStarter starter;

    public BackupVerification() {
        this(ProcessBuilder::startPipeline);
    }

    BackupVerification(PostgreSqlBackup.PipelineStarter starter) {
        this.starter = starter;
    }

    public boolean verify(Path file, Path pgRestore, Path gpg, Path keyring, String expectedDigest) throws IOException {
        var inspect = new ProcessBuilder(pgRestore.toString(), "--format=custom", "--file=-", "--exit-on-error");
        inspect.environment().remove("PGPASSWORD");
        return consume(file, gpg, keyring, expectedDigest, inspect);
    }

    boolean consume(Path file, Path gpg, Path keyring, String expectedDigest, ProcessBuilder inspect)
            throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Backup must be a regular file");
        }
        var decrypt = new ProcessBuilder(
                gpg.toString(),
                "--no-options",
                "--homedir",
                ".",
                "--batch",
                "--no-tty",
                "--no-auto-key-retrieve",
                "--auto-key-locate",
                "local",
                "--status-fd=2",
                "--output",
                "-",
                "--decrypt");
        decrypt.directory(keyring.toFile());
        decrypt.environment().remove("PGPASSWORD");
        inspect.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        inspect.redirectError(ProcessBuilder.Redirect.DISCARD);
        for (var builder : List.of(decrypt, inspect)) {
            builder.environment().remove("FINANCECLI_DB_PASSWORD");
        }

        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            return run(input, decrypt, inspect, expectedDigest);
        }
    }

    private boolean run(InputStream input, ProcessBuilder decrypt, ProcessBuilder inspect, String expectedDigest)
            throws IOException {
        var processes = starter.start(List.of(decrypt, inspect));
        var gpg = processes.getFirst();
        var restore = processes.getLast();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            try {
                var digest = CompletableFuture.supplyAsync(() -> feed(input, gpg), executor);
                var authenticated = CompletableFuture.supplyAsync(() -> authenticated(gpg.getErrorStream()), executor);
                CompletableFuture.allOf(gpg.onExit(), restore.onExit(), digest, authenticated)
                        .get(5, TimeUnit.MINUTES);
                return gpg.exitValue() == 0
                        && restore.exitValue() == 0
                        && authenticated.join()
                        && (expectedDigest == null || expectedDigest.equalsIgnoreCase(digest.join()));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IOException("Backup verification interrupted", exception);
            } catch (ExecutionException | TimeoutException exception) {
                throw new IOException("Backup verification did not complete", exception);
            } finally {
                processes.forEach(Process::destroyForcibly);
            }
        }
    }

    private static String feed(InputStream input, Process decrypt) {
        try (var output = decrypt.getOutputStream()) {
            var digest = MessageDigest.getInstance("SHA-256");
            var hashing = new DigestInputStream(input, digest);
            hashing.transferTo(output);
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static boolean authenticated(InputStream status) {
        boolean successful = false;
        boolean authenticated = false;
        try (var lines = new Scanner(status, java.nio.charset.StandardCharsets.UTF_8)) {
            while (lines.hasNextLine()) {
                String line = lines.nextLine();
                if (line.equals("[GNUPG:] DECRYPTION_OKAY")) {
                    successful = true;
                } else if (line.equals("[GNUPG:] GOODMDC")
                        || line.matches("\\[GNUPG:] DECRYPTION_INFO [0-9]+ [0-9]+ [1-9][0-9]*( .*)?")) {
                    authenticated = true;
                }
            }
            return successful && authenticated && lines.ioException() == null;
        }
    }
}
