package com.novara.service.material;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class MaterialStorageTest {
    @TempDir Path temp;

    private MaterialStorage storage(Path root, long limit) {
        return new MaterialStorage(root, limit, UUID::randomUUID);
    }

    private InputStream sample() {
        return new ByteArrayInputStream(new byte[]{1, 2, 3});
    }

    @Test
    void uniqueOpaqueKeysAndBoundedRoundTrip() throws IOException {
        byte[] bytes = new byte[32_769];
        bytes[32_768] = 42;
        var store = storage(temp, bytes.length);
        try (var first = store.store(new ByteArrayInputStream(bytes) {
            @Override
            public int read(byte[] b, int off, int len) {
                assertTrue(len <= 8192);
                return super.read(b, off, len);
            }
        }); var second = store.store(sample())) {
            assertNotEquals(first.storageKey(), second.storageKey());
            assertEquals(4, UUID.fromString(first.storageKey()).version());
            assertEquals(bytes.length, first.sizeBytes());
            first.retainAfterCommit();
            try (var content = store.open(first.storageKey(), first.sizeBytes())) {
                var output = new ByteArrayOutputStream();
                content.writeTo(output);
                assertArrayEquals(bytes, output.toByteArray());
            }
            assertThrows(IOException.class, () -> store.open(first.storageKey(), 2));
        }
        try (var files = Files.list(temp)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void collisionDoesNotReplaceOrRemoveExistingFile() throws IOException {
        UUID key = UUID.randomUUID();
        var store = new MaterialStorage(temp, 10, () -> key);
        Path original = Files.writeString(temp.resolve(key.toString()), "untouched");
        assertThrows(IOException.class, () -> store.store(sample()));
        assertEquals("untouched", Files.readString(original));
    }

    @Test
    void rejectsTraversalAbsoluteAndMalformedKeysWithoutDisclosingPaths() throws IOException {
        var store = storage(temp.resolve("private"), 10);
        UUID key = UUID.randomUUID();
        Path outside = Files.write(temp.resolve(key.toString()), new byte[]{42});
        for (String invalid : List.of("../" + key, "..\\" + key, outside.toString(), "/tmp/" + key,
                "C:\\private\\" + key, key + ".pdf", "file:" + key, key + ":stream", "", "a/b")) {
            var failure = assertThrows(IOException.class, () -> store.open(invalid, 1));
            assertEquals("Material unavailable", failure.getMessage());
            assertNull(failure.getCause());
        }
        assertThrows(IOException.class, () -> store.open(null, 1));
        assertThrows(IOException.class, () -> store.open(key.toString(), 1));
        assertFalse(Files.exists(temp.resolve("private")));
    }

    @Test
    void refusesRepositoryPublicAndRelativeRoots() throws IOException {
        Path repo = Files.createDirectory(temp.resolve("project"));
        Files.createDirectory(repo.resolve(".git"));
        for (Path root : List.of(repo, repo.resolve("uploads"), temp.resolve("static/files"), temp.resolve("public"))) {
            assertThrows(IOException.class, () -> storage(root, 3).store(sample()));
        }
        assertThrows(IllegalArgumentException.class, () -> storage(Path.of("local"), 3));
        assertThrows(IllegalArgumentException.class, () -> storage(temp, 0));
    }

    @Test
    void emptyOversizedInterruptedAndUncommittedWritesLeaveNoFile() throws IOException {
        var store = storage(temp, 8192);
        assertThrows(IOException.class, () -> store.store(InputStream.nullInputStream()));
        assertThrows(IOException.class, () -> store.store(new ByteArrayInputStream(new byte[8193])));
        InputStream interrupted = new InputStream() {
            private boolean first = true;
            @Override
            public int read() throws IOException {
                if (first) {
                    first = false;
                    return 1;
                }
                throw new IOException("synthetic source failure");
            }
        };
        assertThrows(IOException.class, () -> store.store(interrupted));
        try (var pending = store.store(sample())) {
            assertTrue(Files.exists(temp.resolve(pending.storageKey())));
        }
        try (var files = Files.list(temp)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void linkedFileIsNeverReadOrReplaced() throws IOException {
        Path root = Files.createDirectory(temp.resolve("private"));
        UUID key = UUID.randomUUID();
        Path target = Files.writeString(temp.resolve("outside"), "abc");
        try {
            Files.createSymbolicLink(root.resolve(key.toString()), target);
        } catch (UnsupportedOperationException | FileSystemException unavailable) {
            assumeTrue(false, "File symlink creation unavailable to this account");
        }
        var store = new MaterialStorage(root, 10, () -> key);
        assertThrows(IOException.class, () -> store.open(key.toString(), 3));
        assertThrows(IOException.class, () -> store.store(sample()));
        assertEquals("abc", Files.readString(target));
    }

    @Test
    void linkedAncestorCannotRedirectStorage() throws Exception {
        Path outside = Files.createDirectory(temp.resolve("outside"));
        Path link = temp.resolve("link");
        if (File.separatorChar == '\\') {
            var builder = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                    "New-Item -ItemType Junction -Path $env:TEST_LINK -Target $env:TEST_TARGET -ErrorAction Stop");
            builder.environment().put("TEST_LINK", link.toString());
            builder.environment().put("TEST_TARGET", outside.toString());
            assertEquals(0, builder.start().waitFor());
        } else {
            Files.createSymbolicLink(link, outside);
        }
        try {
            var store = storage(link.resolve("files"), 10);
            assertThrows(IOException.class, () -> store.store(sample()));
            assertFalse(Files.exists(outside.resolve("files")));
            String key = UUID.randomUUID().toString();
            Files.createDirectory(outside.resolve("files"));
            Files.writeString(outside.resolve("files").resolve(key), "abc");
            assertThrows(IOException.class, () -> store.open(key, 3));
        } finally {
            Files.delete(link);
        }
    }
}
