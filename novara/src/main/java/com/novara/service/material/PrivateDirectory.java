package com.novara.service.material;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** A dedicated, application-owned directory with a flat UUID namespace. */
final class PrivateDirectory {
    private static final Pattern KEY = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    private static final Set<String> RESERVED = Set.of(".git", "static", "public", "webapp", "meta-inf");
    private final Path root;

    PrivateDirectory(Path root) {
        if (!root.isAbsolute() || root.getParent() == null || !root.equals(root.normalize())) {
            throw new IllegalArgumentException("Use an absolute private storage directory");
        }
        this.root = root;
    }

    Path file(String key, boolean createRoot) throws IOException {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IOException();
        }
        Path directory = root.getRoot();
        for (Path component : root) {
            if (RESERVED.contains(component.toString().toLowerCase(Locale.ROOT))
                    || !Files.notExists(directory.resolve(".git"), NOFOLLOW_LINKS)) {
                throw new IOException();
            }
            directory = directory.resolve(component);
            if (createRoot && Files.notExists(directory, NOFOLLOW_LINKS)) {
                try {
                    Files.createDirectory(directory, permissions("rwx------"));
                } catch (FileAlreadyExistsException concurrentCreation) {
                    // Verify the directory created by a concurrent first write below.
                }
            }
            var attributes = Files.readAttributes(directory, BasicFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isDirectory() || attributes.isSymbolicLink() || attributes.isOther()
                    || !directory.toRealPath().equals(directory.toRealPath(NOFOLLOW_LINKS))) {
                throw new IOException();
            }
        }
        Path target = directory.resolve(key).normalize();
        if (!target.getParent().equals(root) || !Files.notExists(root.resolve(".git"), NOFOLLOW_LINKS)) {
            throw new IOException();
        }
        return target;
    }

    static FileAttribute<?>[] permissions(String mode) {
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            return new FileAttribute<?>[]{PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(mode))};
        }
        return new FileAttribute<?>[0];
    }
}
