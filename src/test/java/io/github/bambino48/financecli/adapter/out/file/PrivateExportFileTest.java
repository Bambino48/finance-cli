package io.github.bambino48.financecli.adapter.out.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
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
        if (Files.getFileStore(output).supportsFileAttributeView(PosixFileAttributeView.class)) {
            assertThat(Files.getPosixFilePermissions(output)).isEqualTo(PosixFilePermissions.fromString("rw-------"));
        } else {
            var view = Files.getFileAttributeView(output, AclFileAttributeView.class);
            var owner = view.getOwner();
            assertThat(view.getAcl())
                    .singleElement()
                    .satisfies(entry -> assertThat(entry.principal()).isEqualTo(owner));
        }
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
}
