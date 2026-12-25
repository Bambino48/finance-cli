package io.github.bambino48.financecli.adapter.out.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.postgresql.ds.PGSimpleDataSource;

class PostgreSqlBackupTest {
    @TempDir
    Path directory;

    @Test
    void publishesOnlyTheCompleteOutputAndConstrainsToolConfiguration() throws Exception {
        var output = directory.resolve("fixture.dump.gpg");
        var fixture = fixture();
        var backup = new PostgreSqlBackup(database(), commands -> {
            assertThat(commands.getFirst().command())
                    .contains("--host=127.0.0.1", "--dbname=synthetic", "--schema=financecli", "--format=custom");
            assertThat(commands.getFirst().environment()).containsEntry("PGPASSWORD", "fixture");
            assertThat(commands.getLast().command()).contains("--no-options", "--recipient", "A".repeat(40));
            assertThat(commands.getLast().environment()).doesNotContainKeys("PGPASSWORD", "FINANCECLI_DB_PASSWORD");
            assertThat(commands.getLast().directory().toPath()).isEqualTo(directory);
            return ProcessBuilder.startPipeline(List.of(process(fixture, "produce"), process(fixture, "copy")));
        });

        write(backup, output);
        assertThat(Files.readString(output)).isEqualTo("synthetic output");
    }

    @Test
    void refusesFailedOrEmptyPipelinesWithoutLeavingAFile() throws Exception {
        var output = directory.resolve("fixture.dump.gpg");
        var fixture = fixture();
        for (String producer : List.of("fail", "produce", "empty")) {
            String consumer = producer.equals("produce") ? "fail" : "copy";
            var backup = new PostgreSqlBackup(
                    database(),
                    commands -> ProcessBuilder.startPipeline(
                            List.of(process(fixture, producer), process(fixture, consumer))));
            assertThatIOException().isThrownBy(() -> write(backup, output));
            assertThat(output).doesNotExist();
        }
        try (var files = Files.list(directory)) {
            assertThat(files).containsExactly(fixture);
        }
    }

    private void write(PostgreSqlBackup backup, Path output) throws java.io.IOException {
        backup.write(output, directory.resolve("pg_dump"), directory.resolve("gpg"), directory, "A".repeat(40));
    }

    private Path fixture() throws java.io.IOException {
        return Files.writeString(directory.resolve("BackupFixture.java"), """
                public class BackupFixture {
                    public static void main(String[] args) throws Exception {
                        switch (args[0]) {
                            case "produce" -> System.out.print("synthetic output");
                            case "copy" -> System.in.transferTo(System.out);
                            case "fail" -> System.exit(1);
                            default -> { }
                        }
                    }
                }
                """);
    }

    private static ProcessBuilder process(Path fixture, String mode) {
        var bin = Path.of(System.getProperty("java.home"), "bin");
        var java = Files.isRegularFile(bin.resolve("java")) ? bin.resolve("java") : bin.resolve("java.exe");
        return new ProcessBuilder(java.toString(), fixture.toString(), mode)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
    }

    private static PGSimpleDataSource database() {
        var source = new PGSimpleDataSource();
        source.setDatabaseName("synthetic");
        source.setPortNumbers(new int[] {5432});
        source.setUser("fixture");
        source.setPassword("fixture");
        return source;
    }
}
