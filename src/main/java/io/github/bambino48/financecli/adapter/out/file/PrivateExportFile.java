package io.github.bambino48.financecli.adapter.out.file;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.EnumSet;
import java.util.List;

/** Publishes a completed private file under a new name on the same filesystem. */
public final class PrivateExportFile {
    @FunctionalInterface
    public interface Content {
        void write(Writer writer) throws IOException;
    }

    private PrivateExportFile() {}

    public static void write(Path output, Content content) throws IOException {
        var requested = output.toAbsolutePath();
        var directory = requested.getParent().toRealPath();
        var target = directory.resolve(requested.getFileName());
        var posix = Files.getFileStore(directory).supportsFileAttributeView(PosixFileAttributeView.class);
        var temporary = posix
                ? Files.createTempFile(
                        directory,
                        ".financecli-",
                        ".tmp",
                        PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
                : Files.createTempFile(directory, ".financecli-", ".tmp");
        try {
            if (!posix) {
                restrictAcl(temporary);
            }
            try (var writer = Files.newBufferedWriter(temporary)) {
                content.write(writer);
            }
            // Creating a new link publishes the complete file and fails if the target already exists.
            Files.createLink(target, temporary);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void restrictAcl(Path file) throws IOException {
        var attributes = Files.getFileAttributeView(file, AclFileAttributeView.class);
        if (attributes == null) {
            throw new IOException("The filesystem does not support private export permissions");
        }
        var ownerAccess = AclEntry.newBuilder()
                .setType(AclEntryType.ALLOW)
                .setPrincipal(attributes.getOwner())
                .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                .build();
        attributes.setAcl(List.of(ownerAccess));
    }
}
