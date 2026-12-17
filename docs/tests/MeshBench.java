package studio.osx2.necrocraft.client;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Stand-alone Java 8 QA. Not part of Forge or the production archive. */
public final class MeshBench {
    private static final String DIR = "assets/necrocraft/models/entity/";
    private static final String[] NAMES = {
        "acid_spider", "boulder_spider", "crystal_spider", "drill_spider", "hammer_spider",
        "hook_spider", "incubator", "parasite_spider", "scorpion_spider", "shieldbearer"
    };
    private static final int[] MAGIC = {
        0x41434431, 0x424F5531, 0x43525931, 0x44524931, 0x48414D31,
        0x48535031, 0x494e4331, 0x50415231, 0x53435033, 0x53484231
    };
    private static final int PACKED_MAGIC = 0x4e43504d;
    private static volatile Object retained;
    private static volatile int sink;

    private static ZipEntry entry(ZipFile zip, int index) throws IOException {
        String path = DIR + NAMES[index] + ".mesh.gz";
        ZipEntry entry = zip.getEntry(path);
        if (entry == null || entry.isDirectory()) throw new IOException("Missing " + path);
        return entry;
    }
    private static DataInputStream inner(ZipFile zip, int index) throws IOException {
        return new DataInputStream(new GZIPInputStream(zip.getInputStream(entry(zip, index))));
    }
    private static String hex(byte[] data) {
        char[] digits = "0123456789abcdef".toCharArray();
        char[] result = new char[data.length * 2];
        for (int i = 0; i < data.length; i++) {
            result[i * 2] = digits[(data[i] >>> 4) & 15];
            result[i * 2 + 1] = digits[data[i] & 15];
        }
        return new String(result);
    }
    private static String fingerprint(InputStream input) throws Exception {
        try (InputStream in = input) {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int len;
            long bytes = 0;
            while ((len = in.read(buf)) != -1) {
                if (len == 0) throw new IOException("Stream returned zero for non-empty read");
                bytes += len;
                sha.update(buf, 0, len);
            }
            return bytes + " " + hex(sha.digest());
        }
    }
    private static void verify(String original, String candidate) throws Exception {
        long packedBefore = 0, packedAfter = 0;
        try (ZipFile old = new ZipFile(original); ZipFile next = new ZipFile(candidate)) {
            for (int i = 0; i < NAMES.length; i++) {
                try (DataInputStream src = inner(old, i); DataInputStream dst = inner(next, i)) {
                    if (src.readInt() != MAGIC[i] || dst.readInt() != PACKED_MAGIC
                            || dst.readUnsignedByte() != 1) {
                        throw new IOException("Wrong archive/asset format: " + NAMES[i]);
                    }
                }
                ZipEntry a = entry(old, i), b = entry(next, i);
                String expected = fingerprint(inner(old, i));
                String fallback = fingerprint(PackedSpiderMesh.open(old.getInputStream(a)));
                String actual = fingerprint(PackedSpiderMesh.open(next.getInputStream(b)));
                if (!expected.equals(fallback) || !expected.equals(actual))
                    throw new IOException("Exact decode/fallback mismatch: " + NAMES[i]
                            + " expected=" + expected + " fallback=" + fallback + " packed=" + actual);
                packedBefore += a.getCompressedSize();
                packedAfter += b.getCompressedSize();
                System.out.printf(Locale.ROOT, "PASS %s raw-bytes sha256=%s ZIP=%,d->%,d%n",
                        NAMES[i], expected, a.getCompressedSize(), b.getCompressedSize());
            }
        }
        System.out.printf(Locale.ROOT, "PASS exact Java SHA-256 + legacy fallback: %d+%d; ZIP payload %,d->%,d%n",
                NAMES.length, NAMES.length, packedBefore, packedAfter);
    }
    // A compact-format fixture with one group, one clip, one lane, one frame.
    private static byte[] example(int version, int flags, int size, int width, int index) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeInt(PACKED_MAGIC);
            out.writeByte(version);
            out.writeByte(flags);
            out.writeShort(1);
            out.writeInt(size);
            out.writeInt(1);
            out.writeByte(0x61);
            out.writeShort(width);
            out.writeShort(1);
            out.writeShort(1);
            out.writeShort(1);
            out.writeShort(1);
            out.writeShort(1);
            out.writeByte(0x62);
            out.writeShort(index);
            out.writeInt(0x3f800000);
        }
        return bytes.toByteArray();
    }
    private static void rejected(String name, byte[] input) throws IOException {
        try (DataInputStream in = PackedSpiderMesh.open(new ByteArrayInputStream(input))) {
            byte[] buf = new byte[64];
            while (in.read(buf) != -1) { }
        } catch (IOException expected) {
            System.out.println("PASS malformed " + name + " rejected: " + expected.getMessage());
            return;
        }
        throw new AssertionError("Corruption accepted: " + name);
    }
    private static void malformed() throws IOException {
        byte[] valid = example(1, 0, 6, 1, 0);
        try (DataInputStream in = PackedSpiderMesh.open(new ByteArrayInputStream(valid))) {
            if (in.readUnsignedByte() != 0x61 || in.readUnsignedByte() != 0x62
                    || in.readInt() != 0x3f800000 || in.read() != -1)
                throw new AssertionError("Tiny control fixture did not round-trip");
        }
        rejected("gzip header", new byte[]{1, 2, 3});
        rejected("version", example(2, 0, 6, 1, 0));
        rejected("flags", example(1, 1, 6, 1, 0));
        rejected("oversized raw length", example(1, 0, Integer.MAX_VALUE, 1, 0));
        rejected("invalid lane width", example(1, 0, 6, 65535, 0));
        rejected("invalid lane mapping", example(1, 0, 6, 1, 1));
        rejected("incorrect raw length", example(1, 0, 7, 1, 0));
        rejected("truncated gzip", Arrays.copyOf(valid, valid.length - 7));
        valid[valid.length - 8] ^= 1;
        rejected("gzip CRC", valid);
    }

    private static float[] readFloats(DataInputStream in, int count) throws IOException {
        float[] values = new float[count];
        for (int i = 0; i < values.length; i++) {
            float value = in.readFloat();
            if (!Float.isFinite(value)) throw new IOException("Non-finite mesh payload");
            values[i] = value;
        }
        return values;
    }
    private static final class Decoded {
        final Object prelude;
        final float[][][] clips;
        final long floatCount;
        Decoded(Object prelude, float[][][] clips, long floatCount) {
            this.prelude = prelude;
            this.clips = clips;
            this.floatCount = floatCount;
        }
    }
    private static Decoded parse(DataInputStream in, int i) throws IOException {
        if (in.readInt() != MAGIC[i]) throw new IOException("Invalid legacy signature: " + NAMES[i]);
        int framesPerClip, points = 0, count;
        long values = 0;
        Object prelude = null;
        final boolean indexed = i == 1 || i == 3 || i == 4 || i == 5 || i == 9;
        if (indexed) {
            points = in.readUnsignedShort();
            count = in.readUnsignedByte();
            if (points < 1 || points > 9000) throw new IOException("Invalid vertex count");
            prelude = readFloats(in, points * 3);
            values += points * 3;
        } else {
            count = in.readUnsignedByte();
            if (i == 8) {
                int quads = in.readUnsignedShort();
                if (quads < 1 || quads > 900) throw new IOException("Invalid scorpion weight count");
                byte[] weights = new byte[quads * 4];
                in.readFully(weights);
                prelude = weights;
            }
        }
        if (count < 1 || count > 64) throw new IOException("Invalid clip count");
        float[][][] clips = new float[count][][];
        for (int c = 0; c < count; c++) {
            framesPerClip = in.readUnsignedByte();
            int lanes = indexed ? points * 3 : in.readUnsignedShort() * 16;
            if (i == 0) in.readUnsignedShort(); // Original count of solid Acid quads.
            if (framesPerClip < 1 || lanes < 1 || lanes > 32768
                    || (long) lanes * framesPerClip > 8_000_000L)
                throw new IOException("Invalid frame shape");
            clips[c] = new float[framesPerClip][];
            for (int f = 0; f < framesPerClip; f++) clips[c][f] = readFloats(in, lanes);
            values += (long) framesPerClip * lanes;
        }
        if (in.read() != -1) throw new IOException("Unexpected legacy trailer");
        return new Decoded(prelude, clips, values);
    }
    private static void bench(boolean legacy, String jar, int warmup, int iterations) throws Exception {
        if (warmup < 0 || iterations < 1 || warmup + iterations > 100)
            throw new IllegalArgumentException("Invalid benchmark iterations");
        long[] times = new long[iterations];
        long count = 0;
        long sampledHeap = 0;
        long allActual = 0;
        int allSink = 0;
        Runtime rt = Runtime.getRuntime();
        try (ZipFile zip = new ZipFile(jar)) {
            for (int k = -warmup; k < iterations; k++) {
                retained = null;
                long start = System.nanoTime();
                Decoded[] current = new Decoded[NAMES.length];
                int localSink = 0;
                long localCount = 0;
                for (int i = 0; i < NAMES.length; i++) {
                    try (InputStream raw = zip.getInputStream(entry(zip, i));
                         DataInputStream in = legacy ? new DataInputStream(new GZIPInputStream(raw))
                                 : PackedSpiderMesh.open(raw)) {
                        Decoded d = current[i] = parse(in, i);
                        localCount += d.floatCount;
                        for (float[][] clip : d.clips) {
                            for (float[] f : clip) localSink = 31 * localSink + Float.floatToRawIntBits(f[f.length - 1]);
                        }
                    }
                    if (k >= 0) sampledHeap = Math.max(sampledHeap, rt.totalMemory() - rt.freeMemory());
                }
                retained = current;
                sink = localSink;
                long elapsed = System.nanoTime() - start;
                if (k >= 0) {
                    count = localCount;
                    allSink = sink;
                    times[k] = elapsed;
                    allActual += elapsed;
                    System.out.printf(Locale.ROOT, "run=%d ms=%.3f floats=%d checksum=%08x%n",
                            k + 1, elapsed / 1e6, localCount, sink);
                }
            }
        }
        Arrays.sort(times);
        double median = (times[(iterations - 1) / 2] + times[iterations / 2]) / 2e6;
        System.out.printf(Locale.ROOT, "%s iterations=%d warmup=%d min_ms=%.3f median_ms=%.3f mean_ms=%.3f max_ms=%.3f floats=%d checksum=%08x sampled_used_heap_bytes=%d%n",
                legacy ? "legacy" : "candidate", iterations, warmup, times[0] / 1e6,
                median, allActual / (iterations * 1e6), times[iterations - 1] / 1e6, count, allSink, sampledHeap);
    }
    public static void main(String[] args) throws Exception {
        if (args.length == 3 && args[0].equals("verify")) verify(args[1], args[2]);
        else if (args.length == 1 && args[0].equals("malformed")) malformed();
        else if (args.length == 5 && args[0].equals("bench")
                && (args[1].equals("legacy") || args[1].equals("candidate")))
            bench(args[1].equals("legacy"), args[2], Integer.parseInt(args[3]), Integer.parseInt(args[4]));
        else throw new IllegalArgumentException("verify old.jar new.jar | malformed | bench legacy|candidate jar warmup iterations");
    }
}
