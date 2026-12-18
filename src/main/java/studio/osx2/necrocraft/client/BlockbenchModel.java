package studio.osx2.necrocraft.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws a Blockbench "free model" (.bbmodel) with its keyframe animations.
 *
 * <p>Conventions: Y up, one block is 16 units, the front is -Z, group rotations are applied in Z, Y, X order. Only
 * cubes, groups and the rotation, position and scale keyframes are read; the file's embedded texture is ignored and
 * the entity texture is bound by the renderer.
 */
final class BlockbenchModel {
    private static final String[] FACES = {"north", "east", "south", "west", "up", "down"};

    private static final class Cube {
        double[] from, to, origin, rotation;
        /** Pixels: each cube is swollen a hair, differently from the next, so that faces lying in one plane do not flicker. */
        double lift;
        final double[][] uv = new double[6][];
    }

    private static final class Group {
        String name;
        double[] origin = new double[3], rotation = new double[3];
        final List<Group> groups = new ArrayList<>();
        final List<Cube> cubes = new ArrayList<>();
    }

    private static final class Key {
        final double time;
        final double[] value;
        /** A key on a curve ("catmullrom" in Blockbench): the motion runs through it instead of stopping there. */
        final boolean curved;

        Key(double time, double[] value, boolean curved) {
            this.time = time;
            this.value = value;
            this.curved = curved;
        }
    }

    private static final class Track {
        final List<Key> rotation = new ArrayList<>(), position = new ArrayList<>(), scale = new ArrayList<>();
    }

    static final class Animation {
        final String name;
        final double length;
        final boolean loops;
        private final Map<String, Track> tracks = new HashMap<>();

        Animation(String name, double length, boolean loops) {
            this.name = name;
            this.length = length;
            this.loops = loops;
        }

        double length() { return length; }
    }

    private final Group root = new Group();
    private final Map<String, Animation> animations = new HashMap<>();
    private final double textureWidth, textureHeight;

    private BlockbenchModel(JsonObject json, boolean invertTurns) {
        JsonObject resolution = json.has("resolution") ? json.getAsJsonObject("resolution") : null;
        textureWidth = resolution == null ? 64 : resolution.get("width").getAsDouble();
        textureHeight = resolution == null ? 64 : resolution.get("height").getAsDouble();
        Map<String, Cube> cubes = new HashMap<>();
        int cubeCount = 0;
        for (JsonElement element : json.getAsJsonArray("elements")) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("type") && !"cube".equals(object.get("type").getAsString())) continue;
            Cube cube = new Cube();
            cube.lift = ((cubeCount++ * 5) % 6) * .012;
            cube.from = vector(object.get("from"), 0);
            cube.to = vector(object.get("to"), 0);
            cube.origin = object.has("origin") ? vector(object.get("origin"), 0) : new double[]{
                    (cube.from[0] + cube.to[0]) / 2, (cube.from[1] + cube.to[1]) / 2, (cube.from[2] + cube.to[2]) / 2};
            cube.rotation = object.has("rotation") ? vector(object.get("rotation"), 0) : new double[3];
            JsonObject faces = object.has("faces") ? object.getAsJsonObject("faces") : new JsonObject();
            for (int i = 0; i < FACES.length; i++) {
                if (!faces.has(FACES[i])) continue;
                JsonObject face = faces.getAsJsonObject(FACES[i]);
                if (!face.has("uv") || (face.has("texture") && face.get("texture").isJsonNull())) continue;
                JsonArray uv = face.getAsJsonArray("uv");
                cube.uv[i] = new double[]{uv.get(0).getAsDouble(), uv.get(1).getAsDouble(), uv.get(2).getAsDouble(), uv.get(3).getAsDouble()};
            }
            cubes.put(object.get("uuid").getAsString(), cube);
        }
        // Blockbench 5 stores rig names/transforms in a separate UUID-indexed groups table.
        // The outliner contains only the tree shape and UUIDs. Older files embed both inline.
        Map<String, JsonObject> groupMetadata = new HashMap<>();
        if (json.has("groups") && json.get("groups").isJsonArray()) {
            for (JsonElement entry : json.getAsJsonArray("groups")) {
                if (!entry.isJsonObject()) continue;
                JsonObject group = entry.getAsJsonObject();
                if (group.has("uuid") && group.get("uuid").isJsonPrimitive())
                    groupMetadata.put(group.get("uuid").getAsString(), group);
            }
        }
        for (JsonElement child : json.getAsJsonArray("outliner")) attach(root, child, cubes, groupMetadata);
        if (json.has("animations")) {
            for (JsonElement element : json.getAsJsonArray("animations")) {
                JsonObject object = element.getAsJsonObject();
                String loop = object.has("loop") ? object.get("loop").getAsString() : "once";
                Animation animation = new Animation(object.get("name").getAsString(), object.get("length").getAsDouble(), "loop".equals(loop));
                if (object.has("animators")) {
                    for (Map.Entry<String, JsonElement> animator : object.getAsJsonObject("animators").entrySet()) {
                        JsonObject data = animator.getValue().getAsJsonObject();
                        if (!data.has("keyframes") || data.getAsJsonArray("keyframes").size() == 0) continue;
                        JsonObject metadata = groupMetadata.get(animator.getKey());
                        JsonElement name = metadata != null && metadata.has("name") ? metadata.get("name") : data.get("name");
                        if (name == null || !name.isJsonPrimitive()) continue;
                        Track track = animation.tracks.computeIfAbsent(name.getAsString(), k -> new Track());
                        for (JsonElement frame : data.getAsJsonArray("keyframes")) {
                            JsonObject key = frame.getAsJsonObject();
                            JsonArray points = key.getAsJsonArray("data_points");
                            if (points.size() == 0) continue;
                            JsonObject point = points.get(0).getAsJsonObject();
                            double[] value = {number(point.get("x")), number(point.get("y")), number(point.get("z"))};
                            String channel = key.get("channel").getAsString();
                            if (invertTurns && "rotation".equals(channel)) {
                                value[0] = -value[0];
                                value[1] = -value[1];
                            }
                            List<Key> list = "position".equals(channel) ? track.position : "scale".equals(channel) ? track.scale : track.rotation;
                            if ("rotation".equals(channel) || "position".equals(channel) || "scale".equals(channel))
                                list.add(new Key(key.get("time").getAsDouble(), value,
                                        key.has("interpolation") && "catmullrom".equals(key.get("interpolation").getAsString())));
                        }
                        for (List<Key> list : new List[]{track.rotation, track.position, track.scale})
                            list.sort((a, b) -> Double.compare(a.time, b.time));
                    }
                }
                animations.put(animation.name, animation);
            }
        }
    }

    private static void attach(Group parent, JsonElement child, Map<String, Cube> cubes, Map<String, JsonObject> groupMetadata) {
        if (child.isJsonPrimitive()) {
            Cube cube = cubes.get(child.getAsString());
            if (cube != null) parent.cubes.add(cube);
            return;
        }
        JsonObject object = child.getAsJsonObject();
        Group group = new Group();
        JsonElement id = object.get("uuid");
        JsonObject metadata = id != null && id.isJsonPrimitive() ? groupMetadata.get(id.getAsString()) : null;
        JsonElement name = inlineOrMetadata(object, metadata, "name");
        group.name = name != null && name.isJsonPrimitive() ? name.getAsString() : "";
        group.origin = vector(inlineOrMetadata(object, metadata, "origin"), 0);
        group.rotation = vector(inlineOrMetadata(object, metadata, "rotation"), 0);
        if (object.has("children")) for (JsonElement grandchild : object.getAsJsonArray("children"))
            attach(group, grandchild, cubes, groupMetadata);
        parent.groups.add(group);
    }

    @Nullable
    private static JsonElement inlineOrMetadata(JsonObject inline, @Nullable JsonObject metadata, String field) {
        JsonElement value = inline.get(field);
        if (value != null && !value.isJsonNull()) return value;
        return metadata == null ? null : metadata.get(field);
    }

    private static double number(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) return 0;
        try {
            return element.getAsDouble();
        } catch (RuntimeException notANumber) {
            return 0;
        }
    }

    private static double[] vector(@Nullable JsonElement element, double fallback) {
        double[] result = {fallback, fallback, fallback};
        if (element == null || !element.isJsonArray()) return result;
        JsonArray array = element.getAsJsonArray();
        for (int i = 0; i < 3 && i < array.size(); i++) result[i] = number(array.get(i));
        return result;
    }

    @Nullable
    static BlockbenchModel load(ResourceLocation location) { return load(location, false); }

    /**
     * @param invertTurns for files saved by Blockbench's own animator, which shows x and y keyframe turns negated:
     *                    the x and y rotation keyframes are flipped so the pose matches what Blockbench displays
     */
    @Nullable
    static BlockbenchModel load(ResourceLocation location, boolean invertTurns) {
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location);
             Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            return new BlockbenchModel(new JsonParser().parse(reader).getAsJsonObject(), invertTurns);
        } catch (Exception failure) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Could not load model " + location, failure);
            return null;
        }
    }

    @Nullable
    Animation animation(String name) { return animations.get(name); }

    // ---------------------------------------------------------------------------------------------- sampling

    /** The speed through a key between two slopes: none where they disagree, else their harmonic mean. */
    private static double tangent(double a, double b) { return a * b <= 0 ? 0 : 2 * a * b / (a + b); }

    private static double[] sample(List<Key> keys, double time, double length, boolean loops, double[] fallback) {
        if (keys.isEmpty()) return fallback;
        if (keys.size() == 1) return keys.get(0).value;
        double t = loops && length > 0 ? ((time % length) + length) % length : Math.max(0, Math.min(length, time));
        Key previous = keys.get(0);
        if (t <= previous.time) return previous.value;
        for (int i = 1; i < keys.size(); i++) {
            Key next = keys.get(i);
            if (t <= next.time) {
                double span = next.time - previous.time;
                double f = span <= 0 ? 1 : (t - previous.time) / span;
                double[] result = new double[3];
                if (span > 0 && (previous.curved || next.curved)) {
                    // A Hermite curve through the keys, with no overshoot: the speed carries across a key that lies on
                    // the way, and eases to nothing where the motion turns back or holds.
                    Key before = i >= 2 ? keys.get(i - 2) : loops && keys.size() > 2 ? keys.get(keys.size() - 2) : null;
                    Key after = i + 1 < keys.size() ? keys.get(i + 1) : loops && keys.size() > 2 ? keys.get(1) : null;
                    double beforeSpan = before == null ? 0 : i >= 2 ? previous.time - before.time : length - before.time + previous.time;
                    double afterSpan = after == null ? 0 : i + 1 < keys.size() ? after.time - next.time : length - next.time + after.time;
                    double f2 = f * f, f3 = f2 * f;
                    for (int k = 0; k < 3; k++) {
                        double slope = (next.value[k] - previous.value[k]) / span;
                        double in = beforeSpan <= 0 ? 0 : tangent((previous.value[k] - before.value[k]) / beforeSpan, slope);
                        double out = afterSpan <= 0 ? 0 : tangent(slope, (after.value[k] - next.value[k]) / afterSpan);
                        result[k] = (2 * f3 - 3 * f2 + 1) * previous.value[k] + (f3 - 2 * f2 + f) * span * in
                                + (-2 * f3 + 3 * f2) * next.value[k] + (f3 - f2) * span * out;
                    }
                    return result;
                }
                f = f * f * (3 - 2 * f);
                for (int k = 0; k < 3; k++) result[k] = previous.value[k] + (next.value[k] - previous.value[k]) * f;
                return result;
            }
            previous = next;
        }
        return previous.value;
    }

    // ------------------------------------------------------------------------------------------------ drawing

    /** Draws the model with the given animation at {@code time} seconds. The texture must already be bound. */
    void draw(@Nullable Animation animation, double time) { draw(animation, time, null, 0, 1); }

    /**
     * Draws a cross-fade: {@code mix} is how far the pose has moved from {@code from} (at {@code fromTime}) to
     * {@code animation} (at {@code time}); 1 draws only the latter.
     */
    void draw(@Nullable Animation animation, double time, @Nullable Animation from, double fromTime, double mix) {
        this.fade = from;
        this.fadeTime = fromTime;
        this.fadeMix = mix;
        for (Group group : root.groups) drawGroup(group, animation, time);
        for (Cube cube : root.cubes) drawCube(cube);
    }

    /** Named branch in bind space. A procedural chain can place each rigid shell
     * independently and keep the original animation tree for the head and jaws. */
    void drawBranch(String name,boolean descendants,@Nullable Animation anim,double time,
                    @Nullable Animation from,double fromTime,double mix) {
        Group g=find(root,name);
        if(g==null)return;
        if(!descendants) {
            for(Cube cube:g.cubes)drawCube(cube);
            return;
        }
        fade=from;fadeTime=fromTime;fadeMix=mix;
        drawGroup(g,anim,time,true);
    }

    @Nullable private static Group find(Group g,String name) {
        if(name.equals(g.name))return g;
        for(Group child:g.groups) {
            Group result=find(child,name);
            if(result!=null)return result;
        }
        return null;
    }

    private Animation fade;
    private double fadeTime, fadeMix = 1;

    /** Rotation, position and scale of a group in one animation; neutral values when it does not move the group. */
    private static double[][] pose(@Nullable Animation animation, String group, double time) {
        double[][] result = {new double[3], new double[3], {1, 1, 1}};
        if (animation == null) return result;
        Track track = animation.tracks.get(group);
        if (track == null) return result;
        result[0] = sample(track.rotation, time, animation.length, animation.loops, new double[3]);
        result[1] = sample(track.position, time, animation.length, animation.loops, new double[3]);
        result[2] = sample(track.scale, time, animation.length, animation.loops, new double[]{1, 1, 1});
        return result;
    }

    /** Effect groups (names starting with fx_) are only drawn while the playing animation has a track for them. */
    private boolean effectHidden(Group group, @Nullable Animation animation) {
        if (!group.name.startsWith("fx_")) return false;
        if (animation != null && animation.tracks.containsKey(group.name)) return false;
        return !(fade != null && fadeMix < 1 && fade.tracks.containsKey(group.name));
    }

    /** Locate an authored point on an animated node without sampling GL state. Coordinates here are in model pixels. */
    @Nullable
    Vec3d socket(String name, Vec3d point, @Nullable Animation anim, double time,
                 @Nullable Animation from, double fromTime, double mix) {
        for (Group group : root.groups) {
            Vec3d result = anchor(group,name,point,anim,time,from,fromTime,mix);
            if (result != null) return result.scale(1.0 / 16);
        }
        return null;
    }

    @Nullable
    private Vec3d anchor(Group group,String name,Vec3d point,@Nullable Animation anim,double time,
                         @Nullable Animation from,double fromTime,double mix) {
        Vec3d child = group.name.equals(name) ? point : null;
        if (child == null) for (Group next : group.groups) {
            child = anchor(next,name,point,anim,time,from,fromTime,mix);
            if (child != null) break;
        }
        if (child == null) return null;
        double[][] animPose = pose(anim,group.name,time);
        if (from != null && mix < 1) {
            // Held/single-key samples can reference the immutable source key arrays.
            animPose = new double[][]{animPose[0].clone(),animPose[1].clone(),animPose[2].clone()};
            double[][] before = pose(from,group.name,fromTime);
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                double d = animPose[i][j] - before[i][j];
                if (i == 0) d -= 360 * Math.rint(d / 360);
                animPose[i][j] = before[i][j] + d * mix;
            }
        }
        Vec3d origin = new Vec3d(group.origin[0],group.origin[1],group.origin[2]);
        Vec3d p = child.subtract(origin);
        p = new Vec3d(p.x*animPose[2][0],p.y*animPose[2][1],p.z*animPose[2][2]);
        double rx = Math.toRadians(animPose[0][0]+group.rotation[0]);
        double ry = Math.toRadians(animPose[0][1]+group.rotation[1]);
        double rz = Math.toRadians(animPose[0][2]+group.rotation[2]);
        double c = Math.cos(rx), s = Math.sin(rx);
        p = new Vec3d(p.x,p.y*c-p.z*s,p.y*s+p.z*c);
        c = Math.cos(ry); s = Math.sin(ry);
        p = new Vec3d(p.x*c+p.z*s,p.y,-p.x*s+p.z*c);
        c = Math.cos(rz); s = Math.sin(rz);
        p = new Vec3d(p.x*c-p.y*s,p.x*s+p.y*c,p.z);
        return p.add(origin).addVector(animPose[1][0],animPose[1][1],animPose[1][2]);
    }

    private void drawGroup(Group group, @Nullable Animation animation, double time) {
        drawGroup(group,animation,time,false);
    }

    private void drawGroup(Group group,@Nullable Animation animation,double time,boolean detachedBranch) {
        if (effectHidden(group, animation)) return;
        double[] rotation = group.rotation.clone(), position = {0, 0, 0}, scale = {1, 1, 1};
        if (animation != null || fade != null) {
            double[][] now = pose(animation, group.name, time);
            if (fade != null && fadeMix < 1) {
                // Detached pieces are sampled twice (pose + rear socket).
                // Never blend into the station rig's immutable key arrays.
                if(detachedBranch) now=new double[][]{now[0].clone(),now[1].clone(),now[2].clone()};
                double[][] before = pose(fade, group.name, fadeTime);
                for (int part = 0; part < 3; part++)
                    for (int i = 0; i < 3; i++) {
                        double delta = now[part][i] - before[part][i];
                        if (part == 0) delta -= 360 * Math.rint(delta / 360); // turn the short way round
                        now[part][i] = before[part][i] + delta * fadeMix;
                    }
            }
            for (int i = 0; i < 3; i++) {
                rotation[i] += now[0][i];
                position[i] = now[1][i];
                scale[i] = now[2][i];
            }
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate((group.origin[0] + position[0]) / 16, (group.origin[1] + position[1]) / 16, (group.origin[2] + position[2]) / 16);
        if (rotation[2] != 0) GlStateManager.rotate((float) rotation[2], 0, 0, 1);
        if (rotation[1] != 0) GlStateManager.rotate((float) rotation[1], 0, 1, 0);
        if (rotation[0] != 0) GlStateManager.rotate((float) rotation[0], 1, 0, 0);
        if (scale[0] != 1 || scale[1] != 1 || scale[2] != 1) GlStateManager.scale((float) scale[0], (float) scale[1], (float) scale[2]);
        GlStateManager.translate(-group.origin[0] / 16, -group.origin[1] / 16, -group.origin[2] / 16);
        for (Cube cube : group.cubes) drawCube(cube);
        for (Group child : group.groups) drawGroup(child, animation, time,detachedBranch);
        GlStateManager.popMatrix();
    }

    private void drawCube(Cube cube) {
        boolean turned = cube.rotation[0] != 0 || cube.rotation[1] != 0 || cube.rotation[2] != 0;
        if (turned) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(cube.origin[0] / 16, cube.origin[1] / 16, cube.origin[2] / 16);
            if (cube.rotation[2] != 0) GlStateManager.rotate((float) cube.rotation[2], 0, 0, 1);
            if (cube.rotation[1] != 0) GlStateManager.rotate((float) cube.rotation[1], 0, 1, 0);
            if (cube.rotation[0] != 0) GlStateManager.rotate((float) cube.rotation[0], 1, 0, 0);
            GlStateManager.translate(-cube.origin[0] / 16, -cube.origin[1] / 16, -cube.origin[2] / 16);
        }
        double x1 = (cube.from[0] - cube.lift) / 16, y1 = (cube.from[1] - cube.lift) / 16, z1 = (cube.from[2] - cube.lift) / 16;
        double x2 = (cube.to[0] + cube.lift) / 16, y2 = (cube.to[1] + cube.lift) / 16, z2 = (cube.to[2] + cube.lift) / 16;
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int i = 0; i < FACES.length; i++) {
            double[] uv = cube.uv[i];
            if (uv == null) continue;
            double u1 = uv[0] / textureWidth, v1 = uv[1] / textureHeight, u2 = uv[2] / textureWidth, v2 = uv[3] / textureHeight;
            switch (i) {
                case 0: quad(buffer, 0, 0, -1, x2, y2, z1, x1, y2, z1, x1, y1, z1, x2, y1, z1, u1, v1, u2, v2); break;
                case 1: quad(buffer, 1, 0, 0, x2, y2, z2, x2, y2, z1, x2, y1, z1, x2, y1, z2, u1, v1, u2, v2); break;
                case 2: quad(buffer, 0, 0, 1, x1, y2, z2, x2, y2, z2, x2, y1, z2, x1, y1, z2, u1, v1, u2, v2); break;
                case 3: quad(buffer, -1, 0, 0, x1, y2, z1, x1, y2, z2, x1, y1, z2, x1, y1, z1, u1, v1, u2, v2); break;
                case 4: quad(buffer, 0, 1, 0, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, u1, v1, u2, v2); break;
                default: quad(buffer, 0, -1, 0, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, u1, v1, u2, v2); break;
            }
        }
        Tessellator.getInstance().draw();
        if (turned) GlStateManager.popMatrix();
    }

    /** Corners are given top-left, top-right, bottom-right, bottom-left as seen from outside the face. */
    private static void quad(BufferBuilder b, float nx, float ny, float nz,
                             double ax, double ay, double az, double bx, double by, double bz,
                             double cx, double cy, double cz, double dx, double dy, double dz,
                             double u1, double v1, double u2, double v2) {
        b.pos(ax, ay, az).tex(u1, v1).normal(nx, ny, nz).endVertex();
        b.pos(bx, by, bz).tex(u2, v1).normal(nx, ny, nz).endVertex();
        b.pos(cx, cy, cz).tex(u2, v2).normal(nx, ny, nz).endVertex();
        b.pos(dx, dy, dz).tex(u1, v2).normal(nx, ny, nz).endVertex();
    }
}
