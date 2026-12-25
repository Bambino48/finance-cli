package io.github.bambino48.financecli.adapter.out.file;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import org.postgresql.ds.PGSimpleDataSource;

/** Restores only a verified encrypted snapshot into an isolated PostgreSQL database. */
public final class PostgreSqlRestore {
    private static final String LOCK = "SELECT pg_try_advisory_lock(18594231, 101) AS ready";
    private static final String EMPTY = """
            SELECT NOT EXISTS (
                SELECT 1 FROM pg_catalog.pg_namespace WHERE nspname NOT IN
                    ('pg_catalog', 'information_schema', 'public', 'pg_toast')
                    AND nspname NOT LIKE 'pg_temp_%' AND nspname NOT LIKE 'pg_toast_temp_%'
                UNION ALL
                SELECT 1 FROM pg_catalog.pg_class c JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace
                    WHERE n.nspname = 'public'
                UNION ALL
                SELECT 1 FROM pg_catalog.pg_proc p JOIN pg_catalog.pg_namespace n ON n.oid = p.pronamespace
                    WHERE n.nspname = 'public'
                UNION ALL
                SELECT 1 FROM pg_catalog.pg_type t JOIN pg_catalog.pg_namespace n ON n.oid = t.typnamespace
                    WHERE n.nspname = 'public'
            ) AS ready
            """;

    public enum Result {
        RESTORED,
        INVALID_BACKUP,
        TARGET_UNAVAILABLE
    }

    private final PGSimpleDataSource target;
    private final BackupVerification verification;

    public PostgreSqlRestore(PGSimpleDataSource target) {
        this(target, new BackupVerification());
    }

    PostgreSqlRestore(PGSimpleDataSource target, BackupVerification verification) {
        this.target = target;
        this.verification = verification;
    }

    public Result restore(Path file, Path pgRestore, Path gpg, Path keyring, String digest) throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Backup must be a regular file");
        }
        var workspace = Files.createTempDirectory("financecli-restore-");
        var snapshot = workspace.resolve("snapshot.dump.gpg");
        try {
            PrivateExportFile.writeBytes(snapshot, output -> {
                try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                    input.transferTo(output);
                }
            });
            if (!verification.verify(snapshot, pgRestore, gpg, keyring, digest)) {
                return Result.INVALID_BACKUP;
            }
            return restoreVerified(snapshot, pgRestore, gpg, keyring, digest);
        } finally {
            Files.deleteIfExists(snapshot);
            Files.deleteIfExists(workspace);
        }
    }

    private Result restoreVerified(Path snapshot, Path pgRestore, Path gpg, Path keyring, String digest)
            throws IOException {
        try (var connection = target.getConnection()) {
            if (!check(connection, LOCK) || !check(connection, EMPTY)) {
                return Result.TARGET_UNAVAILABLE;
            }
            var restore = new ProcessBuilder(
                    pgRestore.toString(),
                    "--host=127.0.0.1",
                    "--port=" + target.getPortNumbers()[0],
                    "--username=" + target.getUser(),
                    "--dbname=" + target.getDatabaseName(),
                    "--format=custom",
                    "--no-password",
                    "--no-owner",
                    "--no-privileges",
                    "--single-transaction");
            restore.environment()
                    .keySet()
                    .removeIf(key -> key.toUpperCase(Locale.ROOT).startsWith("PG"));
            restore.environment().put("PGPASSWORD", target.getPassword());
            restore.environment().put("PGCONNECT_TIMEOUT", "5");
            restore.environment().put("PGOPTIONS", "-c lock_timeout=3000");
            if (!verification.consume(snapshot, gpg, keyring, digest, restore)) {
                throw new IOException("Database restoration failed");
            }
            return Result.RESTORED;
        } catch (SQLException exception) {
            throw new IOException("Recovery database is unavailable", exception);
        }
    }

    private static boolean check(Connection connection, String sql) throws SQLException {
        try (var statement = connection.prepareStatement(sql);
                var result = statement.executeQuery()) {
            return result.next() && result.getBoolean("ready");
        }
    }
}
