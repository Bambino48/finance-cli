package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class CliJarProcess {
    private static final List<String> CONFIGURATION_VARIABLES = List.of(
            "FINANCECLI_DB_NAME",
            "FINANCECLI_DB_USER",
            "FINANCECLI_DB_PASSWORD",
            "FINANCECLI_DB_PORT",
            "FINANCECLI_DEFAULT_CURRENCY",
            "FINANCECLI_AUDIT");

    private final Path directory;

    CliJarProcess(Path directory) {
        this.directory = directory;
    }

    Result run(Map<String, String> configuration, String... args) throws IOException, InterruptedException {
        Path jar = Path.of(System.getProperty("financecli.it.jar")).toAbsolutePath();
        assertThat(jar).isRegularFile();
        Path bin = Path.of(System.getProperty("java.home"), "bin");
        Path java = bin.resolve("java");
        if (!Files.isRegularFile(java)) {
            java = bin.resolve("java.exe");
        }
        var command = new ArrayList<>(List.of(java.toString(), "-jar", jar.toString()));
        command.addAll(List.of(args));
        Path stdout = Files.createTempFile(directory, "cli-", ".out");
        Path stderr = Files.createTempFile(directory, "cli-", ".err");
        var builder = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectOutput(stdout.toFile())
                .redirectError(stderr.toFile());
        CONFIGURATION_VARIABLES.forEach(builder.environment()::remove);
        builder.environment().putAll(configuration);
        Process process = builder.start();
        try {
            process.getOutputStream().close();
            assertThat(process.waitFor(20, TimeUnit.SECONDS))
                    .as("CLI process completed")
                    .isTrue();
            return new Result(process.exitValue(), Files.readString(stdout), Files.readString(stderr));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    record Result(int code, String stdout, String stderr) {
        String success() {
            assertThat(code).as(stderr).isZero();
            assertThat(stderr).isEmpty();
            return stdout.strip();
        }

        void rejected(int expectedCode, String message) {
            assertThat(code).isEqualTo(expectedCode);
            assertThat(stdout).isEmpty();
            assertThat(stderr).contains(message);
        }
    }
}
