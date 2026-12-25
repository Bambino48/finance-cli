package io.github.bambino48.financecli.adapter.out.file;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.postgresql.ds.PGSimpleDataSource;

/** Streams a PostgreSQL logical dump into GnuPG before anything is written to the backup file. */
public final class PostgreSqlBackup {
    @FunctionalInterface
    interface PipelineStarter {
        List<Process> start(List<ProcessBuilder> commands) throws IOException;
    }

    private final PGSimpleDataSource database;
    private final PipelineStarter starter;

    public PostgreSqlBackup(PGSimpleDataSource database) {
        this(database, ProcessBuilder::startPipeline);
    }

    PostgreSqlBackup(PGSimpleDataSource database, PipelineStarter starter) {
        this.database = database;
        this.starter = starter;
    }

    public void write(Path output, Path pgDump, Path gpg, Path keyring, String fingerprint) throws IOException {
        var dump = new ProcessBuilder(
                pgDump.toString(),
                "--host=127.0.0.1",
                "--port=" + database.getPortNumbers()[0],
                "--username=" + database.getUser(),
                "--dbname=" + database.getDatabaseName(),
                "--schema=financecli",
                "--format=custom",
                "--no-password",
                "--lock-wait-timeout=5s");
        dump.environment().keySet().removeIf(key -> key.toUpperCase(Locale.ROOT).startsWith("PG"));
        dump.environment().put("PGPASSWORD", database.getPassword());
        dump.environment().put("PGCONNECT_TIMEOUT", "5");

        var encrypt = new ProcessBuilder(
                gpg.toString(),
                "--no-options",
                "--homedir",
                ".",
                "--batch",
                "--no-tty",
                "--no-auto-key-retrieve",
                "--auto-key-locate",
                "local",
                "--trust-model",
                "always",
                "--recipient",
                fingerprint,
                "--output",
                "-",
                "--encrypt");
        encrypt.directory(keyring.toFile());
        for (var builder : List.of(dump, encrypt)) {
            builder.environment().remove("FINANCECLI_DB_PASSWORD");
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        }
        encrypt.environment().remove("PGPASSWORD");

        PrivateExportFile.writeBytes(output, stream -> run(dump, encrypt, stream));
    }

    private void run(ProcessBuilder dump, ProcessBuilder encrypt, OutputStream stream) throws IOException {
        var processes = starter.start(List.of(dump, encrypt));
        var producer = processes.getFirst();
        var consumer = processes.getLast();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            try {
                producer.getOutputStream().close();
                var copied = CompletableFuture.supplyAsync(() -> copy(consumer, stream), executor);
                CompletableFuture.allOf(producer.onExit(), consumer.onExit(), copied)
                        .get(5, TimeUnit.MINUTES);
                if (producer.exitValue() != 0 || consumer.exitValue() != 0 || copied.join() == 0) {
                    throw new IOException("Backup processes failed");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IOException("Backup interrupted", exception);
            } catch (ExecutionException | TimeoutException exception) {
                throw new IOException("Backup pipeline did not complete", exception);
            } finally {
                processes.forEach(Process::destroyForcibly);
            }
        }
    }

    private static long copy(Process encrypted, OutputStream stream) {
        try (var input = encrypted.getInputStream()) {
            return input.transferTo(stream);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
