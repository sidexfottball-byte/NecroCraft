package studio.osx2.necrocraft.client;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * Opens an existing .mesh.gz resource. The caller still chooses the resource through Minecraft,
 * so installed resource-pack priority and legacy gzip meshes are unchanged.
 * NCPM1 stores original headers and an indexed, byte-planed stream of exact float bit patterns.
 */
final class PackedSpiderMesh {
    private static final int BUFFER = 8192;
    private static final int MAGIC = 0x4e43504d; // "NCPM" inside the gzip envelope
    private static final int VERSION = 1;
    private static final int MAX_LEGACY_BYTES = 24 * 1024 * 1024;
    private static final int MAX_PRELUDE = 128 * 1024;
    private static final int MAX_GROUPS = 32;
    private static final int MAX_LANES = 32768;
    private static final int MAX_ROWS = 1024;
    private static final int MAX_CLIPS_PER_GROUP = 64;
    private static final int MAX_CLIP_HEADER = 64;

    private PackedSpiderMesh() {}

    static DataInputStream open(InputStream compressed) throws IOException {
        BufferedInputStream plain = null;
        try {
            plain = new BufferedInputStream(new GZIPInputStream(compressed, BUFFER), BUFFER);
            plain.mark(4);
            int a = plain.read(), b = plain.read(), c = plain.read(), d = plain.read();
            if (a == (MAGIC >>> 24) && b == ((MAGIC >>> 16) & 255)
                    && c == ((MAGIC >>> 8) & 255) && d == (MAGIC & 255)) {
                return new DataInputStream(new BufferedInputStream(
                        new UnpackedStream(new DataInputStream(plain)), BUFFER));
            }
            plain.reset();
            return new DataInputStream(plain);
        } catch (IOException | RuntimeException failure) {
            try {
                (plain == null ? compressed : plain).close();
            } catch (IOException closing) {
                failure.addSuppressed(closing);
            }
            throw failure;
        }
    }

    private static IOException invalid(String detail) {
        return new IOException("Packed spider mesh: " + detail);
    }

    private static final class UnpackedStream extends InputStream {
        private final DataInputStream encoded;
        private int groupsLeft;
        private int remainingBytes;
        private boolean closed;

        private byte[] chunk;
        private int offset;
        private byte[][] headers;
        private int[] clipFrames;
        private byte[] planes, row;
        private char[] lanes;
        private int[] values;
        private int groupFrames, planeWidth, frame, clip, within;

        UnpackedStream(DataInputStream encoded) throws IOException {
            this.encoded = encoded;
            int version = encoded.readUnsignedByte(), flags = encoded.readUnsignedByte();
            if (version != VERSION || flags != 0) throw invalid("unsupported version or flags");
            groupsLeft = encoded.readUnsignedShort();
            int originalBytes = encoded.readInt(), prelude = encoded.readInt();
            if (groupsLeft < 1 || groupsLeft > MAX_GROUPS || originalBytes < 2
                    || originalBytes > MAX_LEGACY_BYTES || prelude < 1 || prelude >= originalBytes
                    || prelude > MAX_PRELUDE) throw invalid("invalid prelude or length");
            remainingBytes = originalBytes - prelude;
            chunk = new byte[prelude];
            encoded.readFully(chunk);
        }

        private void nextGroup() throws IOException {
            // Release the previous compact block before allocating the next one.
            planes = null;
            int width = encoded.readUnsignedShort(), unique = encoded.readUnsignedShort();
            int rows = encoded.readUnsignedShort(), clips = encoded.readUnsignedShort();
            if (width < 1 || width > MAX_LANES || unique < 1 || unique > width
                    || rows < 1 || rows > MAX_ROWS || clips < 1 || clips > MAX_CLIPS_PER_GROUP)
                throw invalid("invalid group shape");
            long frameBytes = 4L * width * rows;
            if (frameBytes > remainingBytes) throw invalid("group exceeds declared length");

            byte[][] newHeaders = new byte[clips][];
            int[] newClipFrames = new int[clips];
            int sumRows = 0, sumHeaders = 0;
            for (int i = 0; i < clips; i++) {
                int headerLength = encoded.readUnsignedShort(), count = encoded.readUnsignedShort();
                if (headerLength < 1 || headerLength > MAX_CLIP_HEADER || count < 1
                        || count > rows - sumRows) throw invalid("invalid clip shape");
                newClipFrames[i] = count;
                sumRows += count;
                sumHeaders += headerLength;
                newHeaders[i] = new byte[headerLength];
                encoded.readFully(newHeaders[i]);
            }
            if (sumRows != rows || frameBytes + sumHeaders > remainingBytes)
                throw invalid("clip totals do not match group");
            remainingBytes -= (int) (frameBytes + sumHeaders);
            if ((--groupsLeft == 0) != (remainingBytes == 0))
                throw invalid("groups do not match declared length");

            char[] map = new char[width];
            for (int lane = 0; lane < width; lane++) {
                int index = encoded.readUnsignedShort();
                if (index >= unique) throw invalid("lane index outside table");
                map[lane] = (char) index;
            }
            int stride = unique * rows; // product already bounded by frameBytes
            byte[] compact = new byte[stride * 4];
            encoded.readFully(compact);
            // Reading EOF verifies the gzip trailer, even when a legacy model reader stops after its last float.
            if (groupsLeft == 0 && encoded.read() != -1) throw invalid("unexpected trailing data");

            headers = newHeaders;
            clipFrames = newClipFrames;
            lanes = map;
            planes = compact;
            values = new int[unique];
            row = new byte[width * 4];
            groupFrames = rows;
            planeWidth = stride;
            frame = clip = 0;
            within = -1;
        }

        private boolean nextChunk() throws IOException {
            while (true) {
                if (headers == null || clip == headers.length) {
                    if (groupsLeft == 0) {
                        chunk = planes = row = null;
                        headers = null;
                        clipFrames = values = null;
                        lanes = null;
                        return false;
                    }
                    nextGroup();
                }
                if (within < 0) {
                    chunk = headers[clip];
                    offset = 0;
                    within = 0;
                    return true;
                }
                if (within == clipFrames[clip]) {
                    clip++;
                    within = -1;
                    continue;
                }

                // Difference arithmetic deliberately wraps in 32 bits. No float operation occurs here.
                for (int u = 0, at = frame; u < values.length; u++, at += groupFrames) {
                    int delta = (planes[at] & 255) << 24
                            | (planes[at + planeWidth] & 255) << 16
                            | (planes[at + 2 * planeWidth] & 255) << 8
                            | planes[at + 3 * planeWidth] & 255;
                    values[u] += delta;
                }
                for (int lane = 0, at = 0; lane < lanes.length; lane++) {
                    int bits = values[lanes[lane]];
                    row[at++] = (byte) (bits >>> 24);
                    row[at++] = (byte) (bits >>> 16);
                    row[at++] = (byte) (bits >>> 8);
                    row[at++] = (byte) bits;
                }
                frame++;
                within++;
                chunk = row;
                offset = 0;
                return true;
            }
        }

        private boolean readable() throws IOException {
            if (closed) throw invalid("stream is closed");
            return (chunk != null && offset < chunk.length) || nextChunk();
        }

        @Override public int read() throws IOException {
            return readable() ? chunk[offset++] & 255 : -1;
        }

        @Override public int read(byte[] out, int start, int count) throws IOException {
            if (start < 0 || count < 0 || start > out.length - count) throw new IndexOutOfBoundsException();
            if (count == 0) return 0;
            int done = 0;
            while (done < count && readable()) {
                int size = Math.min(count - done, chunk.length - offset);
                System.arraycopy(chunk, offset, out, start + done, size);
                done += size;
                offset += size;
            }
            return done == 0 ? -1 : done;
        }

        @Override public void close() throws IOException {
            if (closed) return;
            closed = true;
            headers = null;
            chunk = planes = row = null;
            clipFrames = values = null;
            lanes = null;
            encoded.close();
        }
    }
}
