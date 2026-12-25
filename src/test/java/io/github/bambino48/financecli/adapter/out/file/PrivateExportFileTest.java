package io.github.bambino48.financecli.adapter.out.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PrivateExportFileTest {
    @TempDir
    Path directory;

    @Test
    void publishesWithPrivatePermissionsAndDoesNotOverwrite() throws IOException {
        var output = directory.resolve("history.csv");
        PrivateExportFile.write(output, writer -> writer.write("existing content"));
        assertThatThrownBy(() -> PrivateExportFile.write(output, writer -> writer.write("replacement")))
                .isInstanceOf(FileAlreadyExistsException.class);
        assertThat(Files.readString(output)).isEqualTo("existing content");
        assertPrivatePermissions(output);
        try (var children = Files.list(directory)) {
            assertThat(children).containsExactly(output);
        }
    }

    @Test
    void restrictsTheTemporaryFileBeforeWritingAndPublishesItPrivately() throws IOException {
        var output = directory.resolve("history.json");
        PrivateExportFile.write(output, writer -> {
            assertThat(output).doesNotExist();
            try (var children = Files.list(directory)) {
                assertThat(children.toList()).singleElement().satisfies(temporary -> {
                    assertThat(temporary.getFileName().toString())
                            .startsWith(".financecli-")
                            .endsWith(".tmp");
                    assertThat(Files.size(temporary)).isZero();
                    assertPrivatePermissions(temporary);
                });
            }
            writer.write("synthetic financial data");
        });

        assertPrivatePermissions(output);
        assertThat(Files.readString(output)).isEqualTo("synthetic financial data");
        try (var children = Files.list(directory)) {
            assertThat(children).containsExactly(output);
        }
    }

    @Test
    void discardsIncompleteOutputAfterAWriteFailure() throws IOException {
        var output = directory.resolve("history.csv");
        assertThatThrownBy(() -> PrivateExportFile.write(output, writer -> {
                    writer.write("partial");
                    throw new IOException("fixture");
                }))
                .isInstanceOf(IOException.class);
        try (var children = Files.list(directory)) {
            assertThat(children).isEmpty();
        }
    }

    @Test
    void refusesPublicationIfPermissionsChangeDuringWriting() throws IOException {
        var output = directory.resolve("history.csv");
        assertThatThrownBy(() -> PrivateExportFile.write(output, writer -> {
                    writer.write("synthetic");
                    Path temporary;
                    try (var children = Files.list(directory)) {
                        temporary = children.findFirst().orElseThrow();
                    }
                    if (Files.getFileStore(temporary).supportsFileAttributeView(PosixFileAttributeView.class)) {
                        Files.setPosixFilePermissions(temporary, PosixFilePermissions.fromString("rw-r--r--"));
                    } else {
                        var view = Files.getFileAttributeView(temporary, AclFileAttributeView.class);
                        var entry = view.getAcl().getFirst();
                        view.setAcl(java.util.List.of(java.nio.file.attribute.AclEntry.newBuilder(entry)
                                .setPermissions(
                                        AclEntryPermission.READ_DATA,
                                        AclEntryPermission.WRITE_DATA,
                                        AclEntryPermission.READ_ACL,
                                        AclEntryPermission.DELETE)
                                .build()));
                    }
                }))
                .isInstanceOf(IOException.class)
                .hasMessage("The export file does not have private permissions");
        try (var children = Files.list(directory)) {
            assertThat(children).isEmpty();
        }
    }

    @Test
    void refusesPosixDirectoryWritableByOtherUsers() throws IOException {
        assumeTrue(Files.getFileStore(directory).supportsFileAttributeView(PosixFileAttributeView.class));
        Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwxrwx---"));
        try {
            assertThatThrownBy(() -> PrivateExportFile.write(directory.resolve("history.csv"), writer -> {
                        throw new AssertionError("Content must not be opened");
                    }))
                    .isInstanceOf(IOException.class)
                    .hasMessage("The export directory must not be writable by other users");
            try (var children = Files.list(directory)) {
                assertThat(children).isEmpty();
            }
        } finally {
            Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------"));
        }
    }

    private static void assertPrivatePermissions(Path file) throws IOException {
        if (Files.getFileStore(file).supportsFileAttributeView(PosixFileAttributeView.class)) {
            assertThat(Files.getPosixFilePermissions(file)).isEqualTo(PosixFilePermissions.fromString("rw-------"));
        } else {
            var view = Files.getFileAttributeView(file, AclFileAttributeView.class);
            assertThat(view).isNotNull();
            var owner = view.getOwner();
            assertThat(view.getAcl()).singleElement().satisfies(entry -> {
                assertThat(entry.principal()).isEqualTo(owner);
                assertThat(entry.type()).isEqualTo(AclEntryType.ALLOW);
                assertThat(entry.permissions()).contains(AclEntryPermission.READ_DATA, AclEntryPermission.WRITE_DATA);
            });
        }
    }
}
