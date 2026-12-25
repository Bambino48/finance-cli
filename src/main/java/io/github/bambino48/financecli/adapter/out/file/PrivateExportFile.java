package io.github.bambino48.financecli.adapter.out.file;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Publishes a completed private file under a new name on the same filesystem. */
public final class PrivateExportFile {
    @FunctionalInterface
    public interface Content {
        void write(Writer writer) throws IOException;
    }

    @FunctionalInterface
    public interface BinaryContent {
        void write(OutputStream stream) throws IOException;
    }

    private static final Set<PosixFilePermission> PRIVATE_MODE = PosixFilePermissions.fromString("rw-------");

    private PrivateExportFile() {}

    public static void write(Path output, Content content) throws IOException {
        writeBytes(output, stream -> {
            try (var writer = new BufferedWriter(new OutputStreamWriter(stream, StandardCharsets.UTF_8))) {
                content.write(writer);
            }
        });
    }

    public static void writeBytes(Path output, BinaryContent content) throws IOException {
        var requested = output.toAbsolutePath();
        var directory = requested.getParent().toRealPath();
        var target = directory.resolve(requested.getFileName());
        var posix = Files.getFileStore(directory).supportsFileAttributeView(PosixFileAttributeView.class);
        if (posix) {
            var permissions = Files.getPosixFilePermissions(directory);
            if (permissions.contains(PosixFilePermission.GROUP_WRITE)
                    || permissions.contains(PosixFilePermission.OTHERS_WRITE)) {
                throw new IOException("The export directory must not be writable by other users");
            }
        }
        var temporary = posix
                ? Files.createTempFile(
                        directory, ".financecli-", ".tmp", PosixFilePermissions.asFileAttribute(PRIVATE_MODE))
                : Files.createTempFile(directory, ".financecli-", ".tmp");
        try {
            if (!Files.getOwner(directory).equals(Files.getOwner(temporary, LinkOption.NOFOLLOW_LINKS))) {
                throw new IOException("The export directory must be owned by the file owner");
            }
            if (!posix) {
                restrictAcl(temporary);
            }
            verifyPermissions(temporary, posix);
            try (var stream = Files.newOutputStream(temporary, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
                content.write(stream);
            }
            verifyPermissions(temporary, posix);
            // Creating a new link publishes the complete file and fails if the target already exists.
            Files.createLink(target, temporary);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void verifyPermissions(Path file, boolean posix) throws IOException {
        boolean privateFile;
        if (posix) {
            privateFile = Files.getPosixFilePermissions(file, LinkOption.NOFOLLOW_LINKS)
                    .equals(PRIVATE_MODE);
        } else {
            var attributes = acl(file);
            privateFile = attributes.getAcl().equals(List.of(ownerAccess(attributes)));
        }
        if (!privateFile) {
            throw new IOException("The export file does not have private permissions");
        }
    }

    private static AclFileAttributeView acl(Path file) throws IOException {
        var attributes = Files.getFileAttributeView(file, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
        if (attributes == null) {
            throw new IOException("The filesystem does not support private export permissions");
        }
        return attributes;
    }

    private static void restrictAcl(Path file) throws IOException {
        var attributes = acl(file);
        attributes.setAcl(List.of(ownerAccess(attributes)));
    }

    private static AclEntry ownerAccess(AclFileAttributeView attributes) throws IOException {
        return AclEntry.newBuilder()
                .setType(AclEntryType.ALLOW)
                .setPrincipal(attributes.getOwner())
                .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                .build();
    }
}
