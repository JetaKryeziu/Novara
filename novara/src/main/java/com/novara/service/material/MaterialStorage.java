package com.novara.service.material;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

@Component
public class MaterialStorage {
    private final PrivateDirectory directory;
    private final long limit;
    private final Supplier<UUID> keys;

    @Autowired
    MaterialStorage(@Value("${novara.storage.root}") String root,
                    @Value("${novara.storage.max-bytes}") long limit) {
        this(Path.of(root), limit, UUID::randomUUID);
    }

    MaterialStorage(Path root, long limit, Supplier<UUID> keys) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Storage limit must be positive");
        }
        this.directory = new PrivateDirectory(root);
        this.limit = limit;
        this.keys = keys;
    }

    /** The caller owns the validated input and must close the pending handle. */
    public PendingFile store(InputStream input) throws IOException {
        String key = keys.get().toString();
        boolean created = false;
        boolean complete = false;
        try {
            Path target = directory.file(key, true);
            long count = 0;
            try (var output = Files.newByteChannel(target, Set.of(CREATE_NEW, WRITE, NOFOLLOW_LINKS),
                    PrivateDirectory.permissions("rw-------"))) {
                created = true;
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (read <= 0 || read > limit - count) {
                        throw new IOException();
                    }
                    ByteBuffer chunk = ByteBuffer.wrap(buffer, 0, read);
                    while (chunk.hasRemaining()) {
                        output.write(chunk);
                    }
                    count += read;
                }
                if (count == 0) {
                    throw new IOException();
                }
            }
            complete = true;
            return new PendingFile(key, count);
        } catch (IOException | SecurityException failure) {
            throw new IOException("Material could not be stored");
        } finally {
            if (created && !complete) {
                discard(key);
            }
        }
    }

    private void discard(String key) throws IOException {
        try {
            Files.deleteIfExists(directory.file(key, false));
        } catch (IOException | SecurityException failure) {
            throw new IOException("Pending material cleanup failed");
        }
    }

    public final class PendingFile implements AutoCloseable {
        private final String key;
        private final long size;
        private boolean pending = true;

        private PendingFile(String key, long size) {
            this.key = key;
            this.size = size;
        }

        public String storageKey() {
            return key;
        }

        public long sizeBytes() {
            return size;
        }

        public void retainAfterCommit() {
            pending = false;
        }

        @Override
        public void close() throws IOException {
            if (pending) {
                discard(key);
                pending = false;
            }
        }
    }

    // Only the ownership-checked retrieval service opens stored files.
    MaterialContent open(String key, long expectedSize) throws IOException {
        try {
            if (expectedSize <= 0 || expectedSize > limit) {
                throw new IOException();
            }
            Path file = directory.file(key, false);
            var attributes = Files.readAttributes(file, BasicFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile() || attributes.isOther() || attributes.isSymbolicLink()
                    || !file.toRealPath().equals(file.toRealPath(NOFOLLOW_LINKS))) {
                throw new IOException();
            }
            SeekableByteChannel channel = Files.newByteChannel(file, READ, NOFOLLOW_LINKS);
            try {
                if (channel.size() != expectedSize) {
                    throw new IOException();
                }
                return new MaterialContent(channel, expectedSize);
            } catch (IOException | RuntimeException failure) {
                channel.close();
                throw failure;
            }
        } catch (IOException | SecurityException failure) {
            throw new IOException("Material unavailable");
        }
    }
}
