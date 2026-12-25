package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DistributionLicensesIT {

    @Test
    void preservesTheEmbeddedPgJdbcLicensesByteForByte(@TempDir Path directory) throws Exception {
        var driverJar = Path.of(org.postgresql.Driver.class
                .getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());
        var cliJar = Path.of(System.getProperty("financecli.it.jar"));
        var zipName = cliJar.getFileName().toString().replace("-cli.jar", "-distribution.zip");
        var bundledJar = directory.resolve("finance-cli.jar");

        try (var distribution = new ZipFile(cliJar.resolveSibling(zipName).toFile())) {
            var executable = distribution.stream()
                    .filter(entry -> entry.getName().endsWith("/finance-cli.jar"))
                    .findFirst()
                    .orElseThrow();
            try (var contents = distribution.getInputStream(executable)) {
                Files.copy(contents, bundledJar);
            }
        }

        assertThat(Files.mismatch(cliJar, bundledJar)).isEqualTo(-1L);
        try (var upstream = new ZipFile(driverJar.toFile());
                var executable = new ZipFile(bundledJar.toFile())) {
            var licenses = Collections.list(upstream.entries()).stream()
                    .filter(entry -> entry.getName().startsWith("META-INF/licenses/com.ongres."))
                    .filter(entry -> entry.getName().endsWith("/META-INF/LICENSE"))
                    .toList();
            assertThat(licenses).hasSizeGreaterThanOrEqualTo(4);
            for (var upstreamEntry : licenses) {
                var name = upstreamEntry.getName();
                var bundledEntry = executable.getEntry(name);
                assertThat(bundledEntry).as("packaged license %s", name).isNotNull();
                try (var expected = upstream.getInputStream(upstreamEntry);
                        var actual = executable.getInputStream(bundledEntry)) {
                    assertThat(actual.readAllBytes())
                            .as("license contents %s", name)
                            .isEqualTo(expected.readAllBytes());
                }
            }
        }
    }
}
