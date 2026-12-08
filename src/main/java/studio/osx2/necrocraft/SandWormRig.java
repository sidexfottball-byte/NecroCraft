package studio.osx2.necrocraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import net.minecraft.util.math.Vec3d;

/**
 * The bones and movements exported from Blockbench (docs/art/export_worm.js). Server and client read the same file,
 * so that the hits land where the picture shows them. Model units are sixteenths of a block; the worm faces -Z.
 */
public final class SandWormRig {
    public static final class Bone {
        public String name;
        public int parent;
        public float[] origin, rest, quads, glow;
    }

    private static final class Track {
        int bone;
        char channel;
        float[] keys;
    }

    public static final class Anim {
        public float length;
        private Track[] tracks;
    }

    public final Bone[] bones;
    private final Map<String, Anim> anims = new HashMap<>();
    private final Map<String, Integer> names = new HashMap<>();

    private static SandWormRig worm, organs;
    private static final Map<String, SandWormRig> OTHERS = new HashMap<>();

    /** Any other model exported from Blockbench, such as a weapon. */
    public static synchronized SandWormRig of(String file) { return OTHERS.computeIfAbsent(file, SandWormRig::new); }

    public static synchronized SandWormRig worm() {
        if (worm == null) worm = new SandWormRig("sand_worm");
        return worm;
    }

    public static synchronized SandWormRig organs() {
        if (organs == null) organs = new SandWormRig("worm_organs");
        return organs;
    }

    private SandWormRig(String file) {
        String path = "/assets/necrocraft/models/entity/" + file + ".json.gz";
        try (InputStream raw = SandWormRig.class.getResourceAsStream(path);
             Reader reader = new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8)) {
            JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
            JsonArray list = root.getAsJsonArray("bones");
            bones = new Bone[list.size()];
            for (int i = 0; i < bones.length; i++) {
                JsonObject json = list.get(i).getAsJsonObject();
                Bone bone = bones[i] = new Bone();
                bone.name = json.get("n").getAsString();
                bone.parent = json.get("p").getAsInt();
                bone.origin = floats(json.getAsJsonArray("o"));
                bone.rest = floats(json.getAsJsonArray("r"));
                bone.quads = floats(json.getAsJsonArray("q"));
                bone.glow = floats(json.getAsJsonArray("g"));
                names.put(bone.name, i);
            }
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("anims").entrySet()) {
                JsonObject json = entry.getValue().getAsJsonObject();
                Anim anim = new Anim();
                anim.length = json.get("len").getAsFloat();
                JsonArray tracks = json.getAsJsonArray("tracks");
                anim.tracks = new Track[tracks.size()];
                for (int i = 0; i < anim.tracks.length; i++) {
                    JsonObject one = tracks.get(i).getAsJsonObject();
                    Track track = anim.tracks[i] = new Track();
                    track.bone = one.get("b").getAsInt();
                    track.channel = one.get("c").getAsString().charAt(0);
                    track.keys = floats(one.getAsJsonArray("k"));
                }
                anims.put(entry.getKey(), anim);
            }
        } catch (IOException | RuntimeException error) {
            throw new IllegalStateException("Missing model " + path, error);
        }
    }

    private static float[] floats(JsonArray array) {
        float[] result = new float[array.size()];
        for (int i = 0; i < result.length; i++) result[i] = array.get(i).getAsFloat();
        return result;
    }

    public float length(String animation) {
        Anim anim = anims.get(animation);
        return anim == null ? 0 : anim.length;
    }

    public int bone(String name) {
        Integer index = names.get(name);
        return index == null ? -1 : index;
    }

    /** Per bone: position x y z, rotation x y z (degrees, added to the rest pose), scale x y z. */
    public float[][] pose(String name, float time) {
        float[][] pose = new float[bones.length][];
        for (int i = 0; i < bones.length; i++) pose[i] = new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1};
        Anim anim = anims.get(name);
        if (anim == null) return pose;
        for (Track track : anim.tracks) {
            float[] keys = track.keys;
            int count = keys.length / 4, next = 0;
            while (next < count && keys[next * 4] <= time) next++;
            int from = Math.max(0, next - 1) * 4, to = Math.min(count - 1, next) * 4;
            float span = keys[to] - keys[from];
            float f = span <= 0 ? 0 : Math.max(0, Math.min(1, (time - keys[from]) / span));
            int at = track.channel == 'p' ? 0 : track.channel == 'r' ? 3 : 6;
            for (int q = 0; q < 3; q++) pose[track.bone][at + q] = keys[from + 1 + q] + (keys[to + 1 + q] - keys[from + 1 + q]) * f;
        }
        return pose;
    }

    /** Where a point of one bone is, in model units, under the given pose. */
    public Vec3d point(float[][] pose, int index, double x, double y, double z) {
        for (int i = index; i >= 0; i = bones[i].parent) {
            Bone bone = bones[i];
            float[] p = pose[i];
            double dx = (x - bone.origin[0]) * p[6], dy = (y - bone.origin[1]) * p[7], dz = (z - bone.origin[2]) * p[8];
            double angle = Math.toRadians(bone.rest[0] + p[3]), c = Math.cos(angle), s = Math.sin(angle), t = dy;
            dy = c * t - s * dz;
            dz = s * t + c * dz;
            angle = Math.toRadians(bone.rest[1] + p[4]);
            c = Math.cos(angle);
            s = Math.sin(angle);
            t = dx;
            dx = c * t + s * dz;
            dz = -s * t + c * dz;
            angle = Math.toRadians(bone.rest[2] + p[5]);
            c = Math.cos(angle);
            s = Math.sin(angle);
            t = dx;
            dx = c * t - s * dy;
            dy = s * t + c * dy;
            x = dx + bone.origin[0] + p[0];
            y = dy + bone.origin[1] + p[1];
            z = dz + bone.origin[2] + p[2];
        }
        return new Vec3d(x, y, z);
    }

    /** A model point turned the way the worm looks, as an offset in blocks. */
    public static Vec3d turned(Vec3d model, float yaw) {
        double angle = Math.toRadians(yaw), sin = Math.sin(angle), cos = Math.cos(angle);
        double ahead = -model.z / 16, side = model.x / 16;
        return new Vec3d(-sin * ahead - cos * side, model.y / 16, cos * ahead - sin * side);
    }
}
