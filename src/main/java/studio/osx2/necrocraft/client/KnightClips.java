package studio.osx2.necrocraft.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import studio.osx2.necrocraft.NecroCraft;

/** The keyframes exported from a knight's Blockbench file, read the way Blockbench plays them (catmullrom). */
final class KnightClips {
    private final JsonObject clips;

    KnightClips(String name) {
        String path = "/assets/" + NecroCraft.ID + "/models/entity/" + name + "_anim.json";
        try (InputStream in = KnightClips.class.getResourceAsStream(path);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            clips = new JsonParser().parse(reader).getAsJsonObject();
        } catch (Exception e) {
            throw new IllegalStateException("No animations at " + path, e);
        }
    }

    boolean has(String clip) { return clips.has(clip); }

    float length(String clip) { return clips.getAsJsonObject(clip).get("length").getAsFloat(); }

    /** {x, y, z} of one channel of one bone; a looping clip wraps round, any other holds its ends. */
    float[] sample(String clip, String bone, String channel, float seconds) {
        JsonObject animation = clips.getAsJsonObject(clip);
        JsonElement bones = animation.getAsJsonObject("bones").get(bone);
        float[] value = new float[3];
        if (bones == null || !bones.getAsJsonObject().has(channel)) return value;
        JsonArray track = bones.getAsJsonObject().getAsJsonArray(channel);
        boolean loop = animation.get("loop").getAsBoolean();
        float length = animation.get("length").getAsFloat();
        float time = loop ? ((seconds % length) + length) % length : Math.max(0, Math.min(length, seconds));
        int next = 0;
        while (next < track.size() && at(track, next, 0) <= time) next++;
        int from = Math.max(0, next - 1), to = Math.min(track.size() - 1, next);
        float span = at(track, to, 0) - at(track, from, 0);
        float t = span <= 0 ? 0 : (time - at(track, from, 0)) / span;
        // In a loop the last key repeats the first, so the neighbours are taken from the other end.
        int before = from > 0 ? from - 1 : loop && track.size() > 2 ? track.size() - 2 : from;
        int after = to < track.size() - 1 ? to + 1 : loop && track.size() > 2 ? 1 : to;
        for (int axis = 1; axis <= 3; axis++) {
            float a = at(track, before, axis), b = at(track, from, axis), c = at(track, to, axis), d = at(track, after, axis);
            value[axis - 1] = .5F * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
        }
        return value;
    }

    private static float at(JsonArray track, int key, int index) { return track.get(key).getAsJsonArray().get(index).getAsFloat(); }
}
