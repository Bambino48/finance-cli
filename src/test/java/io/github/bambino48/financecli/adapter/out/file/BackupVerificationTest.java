package io.github.bambino48.financecli.adapter.out.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackupVerificationTest {
    @TempDir
    Path directory;

    @Test
    void checksAuthenticatedOutputAndTheExactInputDigest() throws Exception {
        var file = Files.writeString(directory.resolve("fixture.dump.gpg"), "abc");
        var verification = fixture("mdc", "inspect");

        assertThat(verify(verification, file, "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"))
                .isTrue();
        assertThat(verify(verification, file, "0".repeat(64))).isFalse();
        assertThat(verify(fixture("aead", "inspect"), file, null)).isTrue();
        assertThatIOException().isThrownBy(() -> verify(verification, directory, null));
    }

    @Test
    void rejectsUnauthenticatedOutputAndFailedTools() throws Exception {
        var file = Files.writeString(directory.resolve("fixture.dump.gpg"), "abc");
        assertThat(verify(fixture("plaintext", "inspect"), file, null)).isFalse();
        assertThat(verify(fixture("missing-integrity", "inspect"), file, null)).isFalse();
        assertThat(verify(fixture("failed-decrypt", "inspect"), file, null)).isFalse();
        assertThat(verify(fixture("mdc", "failed-inspect"), file, null)).isFalse();
    }

    @Test
    void restorationChecksAnEncryptedSnapshotBeforeTouchingTheTarget() throws Exception {
        var file = Files.writeString(directory.resolve("fixture.dump.gpg"), "abc");
        var restore = new PostgreSqlRestore(
                target(QueryJdbcStub.returning(java.util.Map.of("ready", true))), fixture("mdc", "inspect"));
        assertThat(restore.restore(file, file, file, directory, "0".repeat(64)))
                .isEqualTo(PostgreSqlRestore.Result.INVALID_BACKUP);
        var digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        assertThat(restore.restore(file, file, file, directory, digest)).isEqualTo(PostgreSqlRestore.Result.RESTORED);
        var blocked = new PostgreSqlRestore(
                target(QueryJdbcStub.returning(java.util.Map.of("ready", false))), fixture("mdc", "inspect"));
        assertThat(blocked.restore(file, file, file, directory, digest))
                .isEqualTo(PostgreSqlRestore.Result.TARGET_UNAVAILABLE);
        var unavailable = new PostgreSqlRestore(target(QueryJdbcStub.failing()), fixture("mdc", "inspect"));
        assertThatIOException().isThrownBy(() -> unavailable.restore(file, file, file, directory, digest));
        assertThatIOException().isThrownBy(() -> restore.restore(directory, file, file, directory, digest));
        assertThat(Files.readString(file)).isEqualTo("abc");
    }

    private static org.postgresql.ds.PGSimpleDataSource target(javax.sql.DataSource source) {
        var target = new org.postgresql.ds.PGSimpleDataSource() {
            @Override
            public java.sql.Connection getConnection() throws java.sql.SQLException {
                return source.getConnection();
            }
        };
        target.setDatabaseName("recovery");
        target.setPortNumbers(new int[] {5432});
        target.setUser("fixture");
        target.setPassword("fixture");
        return target;
    }

    private boolean verify(BackupVerification verification, Path file, String digest) throws java.io.IOException {
        return verification.verify(file, directory.resolve("pg_restore"), directory.resolve("gpg"), directory, digest);
    }

    private BackupVerification fixture(String decryption, String inspection) throws java.io.IOException {
        var source = Files.writeString(directory.resolve("VerifyFixture.java"), """
                public class VerifyFixture {
                    public static void main(String[] args) throws Exception {
                        String mode = args[0];
                        if (mode.equals("inspect") || mode.equals("failed-inspect")) {
                            System.in.transferTo(java.io.OutputStream.nullOutputStream());
                            System.exit(mode.equals("inspect") ? 0 : 1);
                        }
                        System.in.transferTo(System.out);
                        switch (mode) {
                            case "mdc" -> System.err.println("[GNUPG:] GOODMDC");
                            case "aead" -> System.err.println("[GNUPG:] DECRYPTION_INFO 0 9 2 0");
                            case "failed-decrypt" -> System.exit(1);
                            default -> { }
                        }
                        if (!mode.equals("plaintext")) {
                            System.err.println("[GNUPG:] DECRYPTION_OKAY");
                        }
                    }
                }
                """);
        return new BackupVerification(commands -> {
            assertThat(commands.getFirst().command()).contains("--status-fd=2", "--decrypt");
            if (commands.getLast().command().contains("--single-transaction")) {
                assertThat(commands.getLast().command()).contains("--dbname=recovery", "--no-owner", "--no-privileges");
                assertThat(commands.getLast().environment()).containsEntry("PGPASSWORD", "fixture");
            } else {
                assertThat(commands.getLast().command()).contains("--format=custom", "--file=-");
                assertThat(commands.getLast().command()).noneMatch(argument -> argument.startsWith("--dbname"));
            }
            return ProcessBuilder.startPipeline(List.of(process(source, decryption), process(source, inspection)));
        });
    }

    private static ProcessBuilder process(Path source, String mode) {
        var bin = Path.of(System.getProperty("java.home"), "bin");
        var java = Files.isRegularFile(bin.resolve("java")) ? bin.resolve("java") : bin.resolve("java.exe");
        return new ProcessBuilder(java.toString(), source.toString(), mode);
    }
}
