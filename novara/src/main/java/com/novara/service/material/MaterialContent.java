package com.novara.service.material;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.ReadableByteChannel;

/** A one-shot, bounded response body. The consumer closes this handle, not the destination. */
public final class MaterialContent implements AutoCloseable {
    private final ReadableByteChannel channel;
    private final long size;

    MaterialContent(ReadableByteChannel channel, long size) {
        this.channel = channel;
        this.size = size;
    }

    public long sizeBytes() {
        return size;
    }

    public void writeTo(OutputStream destination) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(8192);
        long remaining = size;
        while (remaining > 0) {
            buffer.clear().limit((int) Math.min(remaining, buffer.capacity()));
            int count;
            try {
                count = channel.read(buffer);
            } catch (IOException failure) {
                throw new IOException("Material unavailable");
            }
            if (count <= 0) {
                throw new IOException("Material unavailable");
            }
            destination.write(buffer.array(), 0, count);
            remaining -= count;
        }
    }

    @Override
    public void close() throws IOException {
        try {
            channel.close();
        } catch (IOException failure) {
            throw new IOException("Material stream close failed");
        }
    }
}
