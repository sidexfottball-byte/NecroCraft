import math, sys
sys.path.insert(0, __import__("os").path.dirname(__import__("os").path.abspath(__file__)))
from model import BONES, CUBES, ANIMS, cube_size

out = sys.argv[1]
f = lambda x: f"{x:.4g}F" if not float(x).is_integer() else f"{float(x):.1f}F"
absrp = {n: (-p[0], 24 - p[1], p[2]) for n, _, p in BONES}
idx = {n: i for i, (n, _, _) in enumerate(BONES)}
camel = lambda n: n.split("_")[0] + "".join(w.title() for w in n.split("_")[1:])

L = []
w = L.append
w("package studio.osx2.necrocraft.client;")
w("")
w("import net.minecraft.client.model.ModelBase;")
w("import net.minecraft.client.model.ModelBox;")
w("import net.minecraft.client.model.ModelRenderer;")
w("import net.minecraft.client.renderer.GlStateManager;")
w("import net.minecraft.entity.Entity;")
w("import studio.osx2.necrocraft.EntityCryptLanternkeeper;")
w("")
w("/**")
w(" * Crypt Lanternkeeper (Фонарщик Склепов) - Forge 1.12.2, texture 64x64.")
w(" * Generated from crypt_lanternkeeper.bbmodel. Animations are the same keyframes as in Blockbench")
w(" * (idle, float, attack, soul_harvest), sampled with Catmull-Rom like Blockbench does.")
w(" * Generator and Blockbench source: models/blockbench/crypt_lanternkeeper.bbmodel, docs/art/crypt_lanternkeeper/.")
w(" */")
w("public final class ModelCryptLanternkeeper extends ModelBase {")

for n, _, _ in BONES:
    w(f"    public final ModelRenderer {camel(n)};")
w("    private final ModelRenderer[] bones;")
w("    private final float[][] basePoint;")
w("    private final float[][] rot = new float[%d][3], pos = new float[%d][3], scl = new float[%d][3];" % ((len(BONES),) * 3))
w("")
w("    public ModelCryptLanternkeeper() {")
w("        textureWidth = 64;")
w("        textureHeight = 64;")
for n, parent, _ in BONES:
    v = camel(n)
    rp = absrp[n]
    if parent:
        pr = absrp[parent]
        rp = tuple(rp[i] - pr[i] for i in range(3))
    w(f"        {v} = new ModelRenderer(this);")
    w(f"        {v}.setRotationPoint({f(rp[0])}, {f(rp[1])}, {f(rp[2])});")
    if parent:
        w(f"        {camel(parent)}.addChild({v});")
    for c in CUBES:
        if c[1] != n:
            continue
        sz = cube_size(c)
        a, b = c[2], c[3]
        mn = (-b[0], 24 - b[1], a[2])
        o = tuple(mn[i] - absrp[n][i] for i in range(3))
        w(f"        {v}.cubeList.add(new ModelBox({v}, {c[4][0]}, {c[4][1]}, {f(o[0])}, {f(o[1])}, {f(o[2])}, "
          f"{int(sz[0])}, {int(sz[1])}, {int(sz[2])}, 0.0F, false)); // {c[0]}")
    w("")
w("        bones = new ModelRenderer[] {" + ", ".join(camel(n) for n, _, _ in BONES) + "};")
w("        basePoint = new float[bones.length][];")
w("        for (int i = 0; i < bones.length; i++)")
w("            basePoint[i] = new float[] {bones[i].rotationPointX, bones[i].rotationPointY, bones[i].rotationPointZ};")
w("    }")
w("")
w("    @Override")
w("    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale) {")
w("        setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);")
w("        body.render(scale);")
w(f"        int w = {idx['wisps']};")
w("        GlStateManager.pushMatrix();")
w("        GlStateManager.translate(wisps.rotationPointX * scale, wisps.rotationPointY * scale, wisps.rotationPointZ * scale);")
w("        GlStateManager.scale(scl[w][0], scl[w][1], scl[w][2]);")
w("        GlStateManager.translate(-wisps.rotationPointX * scale, -wisps.rotationPointY * scale, -wisps.rotationPointZ * scale);")
w("        wisps.render(scale);")
w("        GlStateManager.popMatrix();")
w("    }")
w("")
w("    @Override")
w("    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scaleFactor, Entity entity) {")
w("        for (int i = 0; i < bones.length; i++) {")
w("            rot[i][0] = rot[i][1] = rot[i][2] = 0; pos[i][0] = pos[i][1] = pos[i][2] = 0; scl[i][0] = scl[i][1] = scl[i][2] = 1;")
w("        }")
w("        float partial = ageInTicks - entity.ticksExisted;")
w("        apply(IDLE, (ageInTicks / 20F) % 2.0F, 1F);")
w("        float move = Math.min(1F, limbSwingAmount * 2F);")
w("        if (move > 0.01F) apply(FLOAT, (ageInTicks / 20F) % 1.0F, move);")
w("        if (entity instanceof EntityCryptLanternkeeper) {")
w("            EntityCryptLanternkeeper k = (EntityCryptLanternkeeper) entity;")
w("            if (k.harvestTick() >= 0) apply(HARVEST, Math.min(2.4F, (k.harvestTick() + partial) / 20F), 1F);")
w("            if (k.attackTick() >= 0) apply(ATTACK, Math.min(0.8F, (k.attackTick() + partial) / 20F), 1F);")
w("        }")
w("        for (int i = 0; i < bones.length; i++) {")
w("            ModelRenderer b = bones[i];")
w("            b.rotateAngleX = rot[i][0] * DEG;")
w("            b.rotateAngleY = rot[i][1] * DEG;")
w("            b.rotateAngleZ = rot[i][2] * DEG;")
w("            b.rotationPointX = basePoint[i][0] + pos[i][0];")
w("            b.rotationPointY = basePoint[i][1] - pos[i][1];")
w("            b.rotationPointZ = basePoint[i][2] + pos[i][2];")
w("        }")
w(f"        // the head follows where the mob looks")
w(f"        head.rotateAngleY += netHeadYaw * DEG * 0.6F;")
w(f"        head.rotateAngleX += headPitch * DEG * 0.6F;")
w("    }")
w("")
w("    private static final float DEG = (float) Math.PI / 180F;")
w("")
w("    private void apply(float[][][][] anim, float t, float weight) {")
w("        for (int b = 0; b < anim.length; b++) {")
w("            float[][][] chans = anim[b];")
w("            if (chans == null) continue;")
w("            float[] target;")
w("            for (int c = 0; c < 3; c++) {")
w("                if (chans[c] == null) continue;")
w("                float[] v = sample(chans[c], t);")
w("                target = c == 0 ? rot[b] : c == 1 ? pos[b] : scl[b];")
w("                for (int k = 0; k < 3; k++) target[k] += (v[k] - target[k]) * weight;")
w("            }")
w("        }")
w("    }")
w("")
w("    /** keys: {time, x, y, z, linear(1)/catmullrom(0)} */")
w("    private static float[] sample(float[][] k, float t) {")
w("        int n = k.length;")
w("        if (t <= k[0][0]) return new float[] {k[0][1], k[0][2], k[0][3]};")
w("        if (t >= k[n - 1][0]) return new float[] {k[n - 1][1], k[n - 1][2], k[n - 1][3]};")
w("        int i = 0;")
w("        while (i < n - 2 && t > k[i + 1][0]) i++;")
w("        float[] a = k[i], b = k[i + 1];")
w("        float s = (t - a[0]) / (b[0] - a[0]);")
w("        float[] r = new float[3];")
w("        boolean linear = a[4] > 0.5F && b[4] > 0.5F;")
w("        float[] p0 = k[Math.max(0, i - 1)], p3 = k[Math.min(n - 1, i + 2)];")
w("        for (int c = 1; c <= 3; c++) {")
w("            if (linear) { r[c - 1] = a[c] + (b[c] - a[c]) * s; continue; }")
w("            float q0 = p0[c], q1 = a[c], q2 = b[c], q3 = p3[c];")
w("            r[c - 1] = 0.5F * (2 * q1 + (-q0 + q2) * s + (2 * q0 - 5 * q1 + 4 * q2 - q3) * s * s + (-q0 + 3 * q1 - 3 * q2 + q3) * s * s * s);")
w("        }")
w("        return r;")
w("    }")
w("")
w("    // ---- keyframes (degrees / pixels), bone order: " + ", ".join(n for n, _, _ in BONES) + " ----")
names = {"idle": "IDLE", "float": "FLOAT", "attack": "ATTACK", "soul_harvest": "HARVEST"}
for an, jn in names.items():
    a = ANIMS[an]["bones"]
    w(f"    private static final float[][][][] {jn} = {{")
    for n, _, _ in BONES:
        if n not in a:
            w(f"        null, // {n}")
            continue
        parts = []
        for ch in ("rotation", "position", "scale"):
            if ch in a[n]:
                ks = ", ".join("{" + ", ".join(f(x) for x in [t] + v + [1 if ip == "linear" else 0]) + "}" for t, v, ip in a[n][ch])
                parts.append("{" + ks + "}")
            else:
                parts.append("null")
        w(f"        {{{', '.join(parts)}}}, // {n}")
    w("    };")
w("}")
open(f"{out}/ModelCryptLanternkeeper.java", "w").write("\n".join(L) + "\n")
print("ok")
