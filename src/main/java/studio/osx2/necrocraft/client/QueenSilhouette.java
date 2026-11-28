package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import studio.osx2.necrocraft.QueenVariant;

import java.util.ArrayList;
import java.util.List;

/** Baked shell meshes in the existing head, body, and articulated leg coordinate spaces. */
final class QueenSilhouette {
    private static final int HEAD = 0, THORAX = 1, ABDOMEN = 2;
    private static final int UPPER = 3, SHIN = 11, FOOT = 19, PARTS = 27;
    private static final int SIDES = 8;
    private static final float ATLAS_SIZE = 128F;

    // Each tile is a separate hand-shaped material swatch in the diffuse/emissive atlases.
    private enum Tile {
        SHELL(0), TRIM(1), JOINT(2), MARK(3, true), GEM(4, true), CORE(5, true),
        BONE(6), LUMEN(7, true), BANNER(8, true), CLOTH(9), RUNE(10, true),
        TOXIN(11, true), PLATE(12), EDGE(13), SPIRE(14, true);

        final int x, y;
        final boolean glow;

        Tile(int index) { this(index, false); }

        Tile(int index, boolean glow) {
            x = index % 8 * 16;
            y = index / 8 * 16;
            this.glow = glow;
        }
    }

    private final Attachment[][] shells = new Attachment[QueenVariant.values().length][];

    QueenSilhouette(ModelBase model, ModelRenderer head, ModelRenderer thorax, ModelRenderer abdomen,
                    ModelRenderer[] upper, ModelRenderer[] shins, ModelRenderer[] feet) {
        for (QueenVariant variant : QueenVariant.values()) {
            Form form = new Form();
            switch (variant) {
                case CRIMSON: crimson(form); break;
                case PLAGUE: plague(form); break;
                case ABYSS: abyss(form); break;
                case VOID: voidShell(form); break;
            }
            List<Attachment> pieces = new ArrayList<>(PARTS);
            add(pieces, model, form.meshes[HEAD], head, null, null);
            add(pieces, model, form.meshes[THORAX], thorax, null, null);
            add(pieces, model, form.meshes[ABDOMEN], abdomen, null, null);
            for (int i = 0; i < upper.length; i++) {
                add(pieces, model, form.meshes[UPPER + i], upper[i], null, null);
                add(pieces, model, form.meshes[SHIN + i], upper[i], shins[i], null);
                add(pieces, model, form.meshes[FOOT + i], upper[i], shins[i], feet[i]);
            }
            shells[variant.ordinal()] = pieces.toArray(new Attachment[0]);
        }
    }

    private static void add(List<Attachment> pieces, ModelBase model, Mesh mesh,
                            ModelRenderer root, ModelRenderer child, ModelRenderer toe) {
        if (mesh == null) return;
        pieces.add(new Attachment(root, child, toe, mesh.bake(model, mesh.faces), mesh.bake(model, mesh.luminous)));
    }

    void render(QueenVariant variant, float scale, boolean emissive) {
        for (Attachment piece : shells[variant.ordinal()]) piece.render(scale, emissive);
    }

    private static final class Form {
        final Mesh[] meshes = new Mesh[PARTS];

        Mesh at(int slot) {
            if (meshes[slot] == null) meshes[slot] = new Mesh();
            return meshes[slot];
        }
    }

    private static final class Attachment {
        final ModelRenderer root, child, toe, shell, glow;

        Attachment(ModelRenderer root, ModelRenderer child, ModelRenderer toe,
                   ModelRenderer shell, ModelRenderer glow) {
            this.root = root;
            this.child = child;
            this.toe = toe;
            this.shell = shell;
            this.glow = glow;
        }

        void render(float scale, boolean emissive) {
            ModelRenderer mesh = emissive ? glow : shell;
            if (mesh == null) return;
            GlStateManager.pushMatrix();
            root.postRender(scale);
            if (child != null) child.postRender(scale);
            if (toe != null) toe.postRender(scale);
            mesh.render(scale);
            GlStateManager.popMatrix();
        }
    }

    private static void crimson(Form form) {
        Mesh shell = form.at(ABDOMEN);
        shell.plate(0, -9.6F, 11, 9.7F, 2.7F, 9.9F, Tile.SHELL, Tile.TRIM, Tile.MARK);
        for (int ridge = 0; ridge < 4; ridge++) {
            float z = 4.5F + ridge * 4.7F;
            float height = 6.5F - Math.abs(1.3F - ridge) * 1.12F;
            shell.thorn(0, -10, z, 2.35F, 2.15F, .35F, height, 4.5F, Tile.PLATE, Tile.EDGE, Tile.LUMEN);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int row = 0; row < 3; row++) {
                float x = side * (7.2F + (row == 1 ? 1.1F : 0));
                float z = 5.3F + row * 5.8F;
                shell.plate(x, -6.3F, z, 3.1F, 2.5F, 3.5F, Tile.PLATE, Tile.EDGE, Tile.MARK);
                shell.thorn(x, -7, z, 2.15F, 2.3F, side * 3.9F, 5.4F, 3.1F, Tile.SHELL, Tile.EDGE, Tile.MARK);
            }
            form.at(THORAX).plate(side * 6.1F, -3.1F, -2.1F, 2.25F, 1.7F, 3.4F, Tile.SHELL, Tile.EDGE, Tile.MARK);
            Mesh head = form.at(HEAD);
            head.plate(side * 3.15F, -3.9F, -6.55F, 2.6F, 1.05F, 2.7F, Tile.PLATE, Tile.EDGE, Tile.MARK);
            head.thorn(side * 3.35F, -3.5F, -6.05F, 1.9F, 2.2F, side * 3, 4.6F, 1.5F, Tile.PLATE, Tile.EDGE, Tile.MARK);
        }
        form.at(HEAD).thorn(0, -3.35F, -7.3F, 2.05F, 1.55F, 0, 4.05F, 2.3F, Tile.SHELL, Tile.EDGE, Tile.CORE);
        for (int i = 0; i < 8; i++) {
            int side = i < 4 ? 1 : -1;
            boolean front = i % 4 < 2;
            Mesh upper = form.at(UPPER + i);
            upper.plate(side * 7.5F, -1.1F, 0, front ? 4.5F : 3.25F, front ? 2.5F : 1.65F,
                    front ? 2.8F : 2F, Tile.PLATE, Tile.EDGE, Tile.MARK);
            upper.thorn(side * 10.2F, -2.2F, 0, 1.95F, 1.85F, side * 1.9F, front ? 3.7F : 2.3F,
                    .8F, Tile.SHELL, Tile.TRIM, Tile.MARK);
            if (!front) continue;
            Mesh shin = form.at(SHIN + i);
            shin.plate(side * 3, -.6F, 0, 3.6F, 2.9F, 3.3F, Tile.PLATE, Tile.EDGE, Tile.MARK);
            shin.plate(side * 6.25F, -.35F, -.15F, 3.25F, 2.35F, 2.8F, Tile.PLATE, Tile.EDGE, Tile.MARK);
            shin.plate(side * 9.5F, -.15F, -.25F, 2.6F, 1.7F, 2.2F, Tile.SHELL, Tile.EDGE, Tile.MARK);
        }
    }

    private static void plague(Form form) {
        Mesh shell = form.at(ABDOMEN);
        shell.plate(.5F, -5.5F, 12, 10.7F, 6, 10.8F, Tile.SHELL, Tile.TRIM, Tile.MARK);
        shell.sac(5.1F, -12.15F, 13.9F, 6.85F, 6.15F, 6.5F, Tile.TOXIN);
        shell.sac(9.8F, -5.4F, 9.25F, 4.9F, 4.5F, 4.85F, Tile.CORE);
        shell.sac(8.8F, -2.9F, 18.5F, 3.55F, 3.7F, 4.1F, Tile.TOXIN);
        shell.sac(-8.9F, -6.8F, 13.25F, 4.8F, 4F, 4.05F, Tile.TOXIN);
        shell.sac(-4.4F, -11.25F, 20.05F, 4.15F, 3.4F, 4.4F, Tile.TOXIN);
        shell.sac(2.8F, -13.65F, 6.2F, 2.3F, 2.1F, 2.85F, Tile.CORE);
        shell.sac(-8.05F, -8.9F, 6.15F, 2.4F, 2.45F, 2.7F, Tile.TOXIN);
        shell.sac(10.25F, -12.45F, 4.7F, 1.95F, 1.85F, 2.25F, Tile.TOXIN);
        for (int i = 0; i < 5; i++) {
            shell.thorn(-5.6F + i * .37F, -10.65F, 4.1F + i * 3.8F, 1.75F, 1.6F,
                    -3.4F - .21F * i, 4.5F + .85F * (i % 3), 2.2F, Tile.BONE, Tile.JOINT, Tile.BONE);
        }
        shell.thorn(8, -8, 19.4F, 2.05F, 2.1F, 4.2F, 5.1F, 3.4F, Tile.BONE, Tile.JOINT, Tile.BONE);
        shell.thorn(7.5F, -9.15F, 3.85F, 1.55F, 1.25F, 3.2F, 3.5F, 1.7F, Tile.BONE, Tile.JOINT, Tile.BONE);
        Mesh head = form.at(HEAD);
        head.plate(0, -4.15F, -5.65F, 4.65F, 1.35F, 2.55F, Tile.SHELL, Tile.TRIM, Tile.MARK);
        head.sac(.65F, -4.8F, -6.8F, 1.35F, 1.22F, 1.35F, Tile.CORE);
        for (int side = -1; side <= 1; side += 2) {
            head.thorn(side * 3.55F, -3.9F, -6.78F, 1.35F, 1.9F, side * 2.15F, 4.15F, 1.1F, Tile.BONE, Tile.JOINT, Tile.BONE);
            head.thorn(side * 4.5F, -3.1F, -3.75F, 1.58F, 1.65F, side * 2.5F, 2.9F, 1.75F, Tile.BONE, Tile.JOINT, Tile.BONE);
        }
        for (int i = 0; i < 8; i++) {
            int side = i < 4 ? 1 : -1;
            Mesh upper = form.at(UPPER + i);
            upper.plate(side * 7.75F, -.8F, 0, 3.65F, 1.8F, 2.1F, Tile.SHELL, Tile.BONE, Tile.MARK);
            upper.thorn(side * 9.6F, -1.95F, 0, 1.7F, 1.65F, side * 2.25F, 3.25F, 1.45F,
                    Tile.BONE, Tile.JOINT, Tile.BONE);
            form.at(SHIN + i).plate(side * 4.25F, -.25F, 0, 3.1F, 1.3F, 1.85F, Tile.SHELL, Tile.JOINT, Tile.MARK);
            if (i % 4 == 0 || i == 2 || i == 5) upper.sac(side * 6.15F, -.85F, -1.35F, 1.95F, 1.8F, 1.5F, Tile.CORE);
        }
    }

    private static void abyss(Form form) {
        Mesh shell = form.at(ABDOMEN);
        shell.plate(0, -6.5F, 11.25F, 12.1F, 4.2F, 11.2F, Tile.SHELL, Tile.TRIM, Tile.PLATE);
        shell.plate(0, -10.3F, 12.5F, 8.25F, 3F, 10.55F, Tile.PLATE, Tile.EDGE, Tile.RUNE);
        for (int row = 0; row < 3; row++) {
            float z = 3.55F + row * 7.15F;
            shell.plate(0, -13.2F + row * .24F, z, 3.75F, 1.55F, 3.35F, Tile.PLATE, Tile.EDGE, Tile.RUNE);
            for (int side = -1; side <= 1; side += 2) {
                shell.plate(side * 6.3F, -10.7F, z + 1F, 2.75F, 1.8F, 3.75F, Tile.SHELL, Tile.TRIM, Tile.PLATE);
                shell.plate(side * 9.25F, -7.65F, z, 2.9F, 2F, 3.1F, Tile.PLATE, Tile.EDGE, Tile.RUNE);
                shell.plate(side * 11.4F, -4.35F, z + .45F, 2.8F, 2.25F, 3.7F, Tile.SHELL, Tile.TRIM, Tile.RUNE);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            form.at(THORAX).plate(side * 6.95F, -2.9F, -2.25F, 2.9F, 2.6F, 3.95F, Tile.SHELL, Tile.TRIM, Tile.RUNE);
            form.at(HEAD).plate(side * 3.1F, -4.45F, -5.85F, 2.45F, 1.05F, 2.65F, Tile.SHELL, Tile.TRIM, Tile.RUNE);
        }
        form.at(HEAD).plate(0, -5.65F, -6.45F, 2.8F, 1.35F, 1.95F, Tile.PLATE, Tile.EDGE, Tile.RUNE);
        for (int i = 0; i < 8; i++) {
            int side = i < 4 ? 1 : -1;
            Mesh upper = form.at(UPPER + i);
            upper.plate(side * 4.5F, -.6F, 0, 4.25F, 2.4F, 2.8F, Tile.SHELL, Tile.TRIM, Tile.PLATE);
            upper.plate(side * 9, -.5F, 0, 3.7F, 2.85F, 3.35F, Tile.PLATE, Tile.EDGE, Tile.RUNE);
            Mesh shin = form.at(SHIN + i);
            shin.plate(side * 3.2F, -.1F, 0, 3.35F, 2.65F, 3.4F, Tile.SHELL, Tile.TRIM, Tile.RUNE);
            shin.plate(side * 7.65F, 0, 0, 3.5F, 2F, 2.65F, Tile.PLATE, Tile.EDGE, Tile.PLATE);
            shin.plate(side * 11, -.1F, 0, 2.65F, 2.25F, 2.95F, Tile.SHELL, Tile.TRIM, Tile.RUNE);
            form.at(FOOT + i).plate(side * 1.4F, -.2F, 0, 1.65F, 1.57F, 2.3F, Tile.SHELL, Tile.EDGE, Tile.PLATE);
        }
    }

    private static void voidShell(Form form) {
        Mesh shell = form.at(ABDOMEN);
        shell.plate(0, -9.7F, 12, 8.8F, 3.45F, 9.7F, Tile.SHELL, Tile.EDGE, Tile.MARK);
        shell.crystal(0, -11.5F, 14.45F, 2.9F, 2.95F, .3F, 13.6F, 1.1F);
        shell.crystal(4.6F, -10.5F, 14.6F, 2.4F, 2.3F, 2.8F, 9.35F, 1.1F);
        shell.crystal(-5.25F, -10.25F, 15.55F, 2.1F, 2.5F, -3.4F, 7.9F, 1.55F);
        shell.crystal(2.25F, -9.9F, 20.1F, 2F, 2.4F, 1.2F, 8.55F, 3.1F);
        shell.crystal(-3.7F, -9.7F, 8.9F, 2F, 1.75F, -1.55F, 6.8F, -.15F);
        shell.crystal(4.5F, -9.55F, 7.2F, 2F, 1.8F, 1.9F, 5.7F, .6F);
        Mesh head = form.at(HEAD);
        head.plate(0, -4.45F, -7.22F, 2.65F, 1.55F, 1.65F, Tile.SHELL, Tile.EDGE, Tile.CORE);
        head.crystal(0, -4.55F, -6.72F, 1.27F, 1.28F, 0, 4.95F, .85F);
        for (int side = -1; side <= 1; side += 2) {
            head.thorn(side * 3.65F, -3.65F, -6.8F, 2F, 1.55F, side * 3.6F, 4.5F, .8F, Tile.SHELL, Tile.EDGE, Tile.MARK);
            head.thorn(side * 4.55F, -3, -4.7F, 1.4F, 1.55F, side * 2.6F, 3.35F, 2.05F, Tile.SHELL, Tile.TRIM, Tile.MARK);
            Mesh thorax = form.at(THORAX);
            thorax.plate(side * 7.65F, -.25F, -6.55F, 2.05F, 1.25F, 1.4F, Tile.SHELL, Tile.EDGE, Tile.CORE);
            thorax.pennant(side * 8.4F, .5F, -7.4F, 9.2F);
        }
        for (int i = 0; i < 8; i++) {
            int side = i < 4 ? 1 : -1;
            float height = i % 4 < 2 ? 7.8F : 4.25F;
            Mesh upper = form.at(UPPER + i);
            upper.plate(side * 7.25F, -.55F, 0, 4.05F, 1.35F, 1.78F, Tile.SHELL, Tile.EDGE, Tile.MARK);
            upper.thorn(side * 10.8F, -.45F, 0, 1.5F, 1.72F, side * 3.55F, height, 1.45F,
                    Tile.SHELL, Tile.EDGE, Tile.SPIRE);
            Mesh shin = form.at(SHIN + i);
            shin.plate(side * 3.35F, -.55F, -.13F, 2.3F, 1.5F, 1.85F, Tile.SHELL, Tile.EDGE, Tile.RUNE);
            shin.plate(side * 7.85F, -.5F, -.1F, 3.3F, 1.24F, 1.62F, Tile.SHELL, Tile.EDGE, Tile.MARK);
        }
    }

    private static Ring ring(float x, float y, float z, float rx, float rz) { return new Ring(x, y, z, rx, rz); }

    /** Octagonal cross-section seen from above; radius zero is a single shared tip. */
    private static final class Ring {
        final PositionTextureVertex[] rim;

        Ring(float x, float y, float z, float rx, float rz) {
            if (rx == 0) {
                rim = new PositionTextureVertex[]{vertex(x, y, z)};
                return;
            }
            float bx = rx * .60F, bz = rz * .60F;
            rim = new PositionTextureVertex[]{
                    vertex(x - bx, y, z - rz), vertex(x + bx, y, z - rz),
                    vertex(x + rx, y, z - bz), vertex(x + rx, y, z + bz),
                    vertex(x + bx, y, z + rz), vertex(x - bx, y, z + rz),
                    vertex(x - rx, y, z + bz), vertex(x - rx, y, z - bz)
            };
        }

        boolean pointed() { return rim.length == 1; }
    }

    private static PositionTextureVertex vertex(float x, float y, float z) {
        return new PositionTextureVertex(x, y, z, 0, 0);
    }

    private static final class Mesh {
        final List<TexturedQuad> faces = new ArrayList<>();
        final List<TexturedQuad> luminous = new ArrayList<>();

        void plate(float x, float y, float z, float rx, float ry, float rz, Tile body, Tile bevel, Tile face) {
            shell(body, bevel, face, ring(x, y - ry, z, rx * .84F, rz * .84F),
                    ring(x, y - ry * .48F, z, rx, rz), ring(x, y + ry * .51F, z, rx, rz),
                    ring(x, y + ry, z, rx * .85F, rz * .85F));
        }

        void sac(float x, float y, float z, float rx, float ry, float rz, Tile fluid) {
            shell(fluid, Tile.JOINT, fluid, ring(x - rx * .08F, y - ry, z, rx * .46F, rz * .46F),
                    ring(x, y - ry * .49F, z, rx * .92F, rz * .94F), ring(x + rx * .06F, y + ry * .04F, z, rx, rz),
                    ring(x + rx * .10F, y + ry * .63F, z, rx * .84F, rz * .82F),
                    ring(x + rx * .08F, y + ry, z, rx * .56F, rz * .56F));
        }

        void thorn(float x, float y, float z, float rx, float rz, float dx, float height, float dz,
                   Tile body, Tile bevel, Tile face) {
            shell(body, bevel, face, ring(x + dx, y - height, z + dz, 0, 0),
                    ring(x + dx * .63F, y - height * .66F, z + dz * .71F, rx * .42F, rz * .42F),
                    ring(x + dx * .28F, y - height * .37F, z + dz * .36F, rx * .73F, rz * .83F),
                    ring(x, y, z, rx, rz));
        }

        void crystal(float x, float y, float z, float rx, float rz, float dx, float height, float dz) {
            shell(Tile.GEM, Tile.SPIRE, Tile.CORE, ring(x + dx, y - height, z + dz, 0, 0),
                    ring(x + dx * .75F, y - height * .73F, z + dz * .75F, rx * .69F, rz * .69F),
                    ring(x + dx * .28F, y - height * .28F, z + dz * .28F, rx, rz),
                    ring(x, y, z, rx * .72F, rz * .72F));
        }

        void pennant(float x, float y, float z, float height) {
            shell(Tile.CLOTH, Tile.CLOTH, Tile.BANNER, ring(x, y, z, 1.2F, .18F),
                    ring(x, y + .55F, z, 1.2F, .12F), ring(x - .16F, y + height - 1.75F, z + .65F, .94F, .12F),
                    ring(x + .15F, y + height, z + .4F, 0, 0));
        }

        void shell(Tile body, Tile bevel, Tile front, Ring... rings) {
            cap(rings[0], body, false);
            cap(rings[rings.length - 1], bevel, true);
            for (int band = 0; band < rings.length - 1; band++) {
                Ring top = rings[band], base = rings[band + 1];
                for (int edge = 0; edge < SIDES; edge++) {
                    int next = (edge + 1) % SIDES;
                    Tile tile = band == 0 || band == rings.length - 2 ? bevel
                            : edge % 4 == 0 ? front : edge % 2 == 0 ? body : bevel;
                    if (top.pointed()) quad(top.rim[0], base.rim[edge], base.rim[next], base.rim[next], tile, 1);
                    else if (base.pointed()) quad(top.rim[next], top.rim[edge], base.rim[0], base.rim[0], tile, -1);
                    else quad(top.rim[next], top.rim[edge], base.rim[edge], base.rim[next], tile, 0);
                }
            }
        }

        private void cap(Ring ring, Tile tile, boolean flip) {
            if (ring.pointed()) return;
            PositionTextureVertex[] r = ring.rim;
            capQuad(r[0], r[1], r[2], r[7], tile, flip);
            capQuad(r[7], r[2], r[3], r[6], tile, flip);
            capQuad(r[6], r[3], r[4], r[5], tile, flip);
        }

        private void capQuad(PositionTextureVertex a, PositionTextureVertex b,
                             PositionTextureVertex c, PositionTextureVertex d, Tile tile, boolean flip) {
            if (flip) quad(d, c, b, a, tile, 0);
            else quad(a, b, c, d, tile, 0);
        }

        private void quad(PositionTextureVertex a, PositionTextureVertex b, PositionTextureVertex c,
                          PositionTextureVertex d, Tile tile, int pointed) {
            float u0 = (tile.x + .04F) / ATLAS_SIZE, u1 = (tile.x + 15.96F) / ATLAS_SIZE;
            float v0 = (tile.y + .04F) / ATLAS_SIZE, v1 = (tile.y + 15.96F) / ATLAS_SIZE;
            float middle = (u0 + u1) * .5F;
            PositionTextureVertex[] vertices;
            if (pointed > 0) {
                vertices = new PositionTextureVertex[]{a.setTexturePosition(middle, v0), b.setTexturePosition(u0, v1),
                        c.setTexturePosition(u1, v1), d.setTexturePosition(u1, v1)};
            } else {
                vertices = new PositionTextureVertex[]{a.setTexturePosition(u1, v0), b.setTexturePosition(u0, v0),
                        c.setTexturePosition(pointed < 0 ? middle : u0, v1), d.setTexturePosition(pointed < 0 ? middle : u1, v1)};
            }
            TexturedQuad face = new TexturedQuad(vertices);
            faces.add(face);
            if (tile.glow) luminous.add(face);
        }

        ModelRenderer bake(ModelBase model, List<TexturedQuad> quads) {
            if (quads.isEmpty()) return null;
            ModelRenderer result = new ModelRenderer(model);
            result.cubeList.add(new Facets(result, quads.toArray(new TexturedQuad[0])));
            return result;
        }
    }

    private static final class Facets extends ModelBox {
        private final TexturedQuad[] faces;

        Facets(ModelRenderer renderer, TexturedQuad[] faces) {
            super(renderer, 0, 0, 0, 0, 0, 0, 0, 0, 0);
            this.faces = faces;
        }

        @Override public void render(BufferBuilder buffer, float scale) {
            for (TexturedQuad face : faces) face.draw(buffer, scale);
        }
    }
}
