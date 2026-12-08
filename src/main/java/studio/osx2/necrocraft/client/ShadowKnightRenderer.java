package studio.osx2.necrocraft.client;

import java.util.List;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import studio.osx2.necrocraft.EntityBellion;
import studio.osx2.necrocraft.EntityIgris;
import studio.osx2.necrocraft.NecroCraft;

/** Igris and Bellion: their own armoured bodies, with the weapon part of the model and a glow of their own. */
final class ShadowKnightRenderer extends RenderLiving<EntityWitherSkeleton> {
    private final ResourceLocation texture;
    private final float size;

    ShadowKnightRenderer(RenderManager manager, String name, List<NamedShadowDesign.Box> boxes, float size) {
        super(manager, new Knight(boxes, name), .6F);
        this.size = size;
        texture = new ResourceLocation(NecroCraft.ID, "textures/entity/" + name + ".png");
        ResourceLocation glow = new ResourceLocation(NecroCraft.ID, "textures/entity/" + name + "_glow.png");
        boolean marshal = "shadow_bellion".equals(name);
        addLayer(new LayerRenderer<EntityWitherSkeleton>() {
            @Override public void doRenderLayer(EntityWitherSkeleton knight, float step, float speed, float partial, float age,
                                                float yaw, float pitch, float scale) {
                if (!(knight instanceof EntityBellion) || knight.isInvisible()) return;
                bindTexture(texture);
                ((Knight) getMainModel()).chain((EntityBellion) knight, partial, scale, size);
            }

            @Override public boolean shouldCombineTextures() { return false; }
        });
        addLayer(new LayerRenderer<EntityWitherSkeleton>() {
            @Override public void doRenderLayer(EntityWitherSkeleton knight, float step, float speed, float partial, float age,
                                                float yaw, float pitch, float scale) {
                if (knight.isInvisible()) return;
                ((Knight) getMainModel()).trail(scale, marshal ? -26 : -20, marshal ? .7F : 1F, marshal ? .45F : .18F, marshal ? 1F : .12F);
            }

            @Override public boolean shouldCombineTextures() { return false; }
        });
        addLayer(new LayerRenderer<EntityWitherSkeleton>() {
            @Override public void doRenderLayer(EntityWitherSkeleton knight, float step, float speed, float partial, float age,
                                                float yaw, float pitch, float scale) {
                if (knight.isInvisible()) return;
                float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
                bindTexture(glow);
                GlStateManager.disableLighting();
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
                GlStateManager.depthFunc(515);
                getMainModel().render(knight, step, speed, age, yaw, pitch, scale);
                if (knight instanceof EntityBellion) ((Knight) getMainModel()).chain((EntityBellion) knight, partial, scale, size);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
                GlStateManager.enableLighting();
            }

            @Override public boolean shouldCombineTextures() { return false; }
        });
    }

    @Override protected ResourceLocation getEntityTexture(EntityWitherSkeleton knight) { return texture; }

    /** Behind a step of Igris the places he has just left still stand for a moment, red and fading. */
    @Override public void doRender(EntityWitherSkeleton knight, double x, double y, double z, float yaw, float partial) {
        super.doRender(knight, x, y, z, yaw, partial);
        if (!(knight instanceof EntityIgris) || knight.isInvisible()) return;
        List<IgrisEffects.Ghost> ghosts = IgrisEffects.ghosts((EntityIgris) knight);
        if (ghosts.isEmpty()) return;
        double camX = renderManager.viewerPosX, camY = renderManager.viewerPosY, camZ = renderManager.viewerPosZ;
        float age = knight.ticksExisted + partial, scale = .0625F;
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        for (IgrisEffects.Ghost ghost : ghosts) {
            float left = 1 - (age - ghost.born) / IgrisEffects.GHOST_TICKS;
            if (left <= 0) continue;
            GlStateManager.pushMatrix();
            GlStateManager.translate(ghost.x - camX, ghost.y - camY, ghost.z - camZ);
            GlStateManager.rotate(180 - ghost.yaw, 0, 1, 0);
            GlStateManager.scale(-size, -size, size);
            GlStateManager.translate(0, -1.501F, 0);
            GlStateManager.color(1F, .12F, .1F, .32F * left);
            getMainModel().render(knight, knight.limbSwing, knight.limbSwingAmount, age, 0, 0, scale);
            GlStateManager.popMatrix();
        }
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
    }

    /** The knight kneels instead of tipping over like a skeleton. */
    @Override protected float getDeathMaxRotation(EntityWitherSkeleton knight) { return 0; }

    @Override protected void preRenderCallback(EntityWitherSkeleton knight, float partial) { GlStateManager.scale(size, size, size); }

    /** The boxes hang on the limbs of a biped, cut at the elbows and knees; KnightMotion says how they move. */
    private static final class Knight extends ModelBiped {
        /** Where the elbow and the knee are, from the pivot of the whole limb. */
        private static final float ELBOW_Y = 5, KNEE_Y = 6;
        private final ModelRenderer[] parts;
        private final KnightMotion motion;
        private KnightMotion.Pose pose;
        /** The weapon hangs on the right forearm as a part of its own, so that it can be put away. */
        private final ModelRenderer sword;
        /** Bellion's blade in pieces, and one piece of it for when it is thrown. */
        private ModelRenderer blade, link;
        private final java.util.Map<EntityBellion, float[]> casts = new java.util.WeakHashMap<>();

        Knight(List<NamedShadowDesign.Box> boxes, String name) {
            super(0, 0, NamedShadowDesign.SIZE, NamedShadowDesign.SIZE);
            motion = new KnightMotion(name);
            parts = new ModelRenderer[]{bipedHead, bipedBody, bipedRightArm, bipedLeftArm, bipedRightLeg, bipedLeftLeg,
                    new ModelRenderer(this), new ModelRenderer(this), new ModelRenderer(this), new ModelRenderer(this), new ModelRenderer(this)};
            for (int i = 0; i < NamedShadowDesign.PIVOTS.length; i++) {
                parts[i].cubeList.clear();
                float[] pivot = NamedShadowDesign.PIVOTS[i];
                parts[i].setRotationPoint(pivot[0], pivot[1], pivot[2]);
            }
            bipedHeadwear.cubeList.clear();
            join(KnightMotion.RIGHT_ARM, KnightMotion.RIGHT_FOREARM, -1, ELBOW_Y);
            join(KnightMotion.LEFT_ARM, KnightMotion.LEFT_FOREARM, 1, ELBOW_Y);
            join(KnightMotion.RIGHT_LEG, KnightMotion.RIGHT_SHIN, 0, KNEE_Y);
            join(KnightMotion.LEFT_LEG, KnightMotion.LEFT_SHIN, 0, KNEE_Y);
            sword = new ModelRenderer(this);
            sword.setTextureSize(NamedShadowDesign.SIZE, NamedShadowDesign.SIZE);
            parts[KnightMotion.RIGHT_FOREARM].addChild(sword);
            for (NamedShadowDesign.Box box : boxes) {
                int limb = box.limb;
                float dx = 0, dy = 0;
                if ((limb == NamedShadowDesign.RIGHT_ARM || limb == NamedShadowDesign.LEFT_ARM) && box.y >= ELBOW_Y) {
                    dx = limb == NamedShadowDesign.RIGHT_ARM ? -1 : 1;
                    dy = ELBOW_Y;
                    limb = limb == NamedShadowDesign.RIGHT_ARM ? KnightMotion.RIGHT_FOREARM : KnightMotion.LEFT_FOREARM;
                } else if ((limb == NamedShadowDesign.RIGHT_LEG || limb == NamedShadowDesign.LEFT_LEG) && box.y >= 4.5F) {
                    dy = KNEE_Y;
                    limb = limb == NamedShadowDesign.RIGHT_LEG ? KnightMotion.RIGHT_SHIN : KnightMotion.LEFT_SHIN;
                }
                boolean steel = box.limb == NamedShadowDesign.RIGHT_ARM && (box.skin == NamedShadowDesign.Skin.GRIP
                        || box.skin == NamedShadowDesign.Skin.BLADE || box.skin == NamedShadowDesign.Skin.GLOW
                        || box.skin == NamedShadowDesign.Skin.TRIM && box.d == 1);
                ModelRenderer on = steel ? sword : parts[limb];
                // Bellion's blade and its lights hang apart from the hilt, so that they can leave the hand.
                if (steel && "shadow_bellion".equals(name) && (box.skin == NamedShadowDesign.Skin.BLADE || box.skin == NamedShadowDesign.Skin.GLOW)) {
                    if (blade == null) {
                        blade = new ModelRenderer(this);
                        blade.setTextureSize(NamedShadowDesign.SIZE, NamedShadowDesign.SIZE);
                        sword.addChild(blade);
                    }
                    on = blade;
                    if (link == null && box.skin == NamedShadowDesign.Skin.BLADE) {
                        link = new ModelRenderer(this);
                        link.setTextureSize(NamedShadowDesign.SIZE, NamedShadowDesign.SIZE);
                        link.setTextureOffset(box.u, box.v).addBox(-.5F, -1, -2, box.w, box.h, box.d);
                    }
                }
                on.setTextureOffset(box.u, box.v).addBox(box.x - dx, box.y - dy, box.z, box.w, box.h, box.d);
            }
            // As in the Blockbench file, the chest carries the head, the arms and the cape.
            for (int i : new int[]{KnightMotion.HEAD, KnightMotion.RIGHT_ARM, KnightMotion.LEFT_ARM, KnightMotion.CAPE}) {
                float[] pivot = NamedShadowDesign.PIVOTS[i], chest = NamedShadowDesign.PIVOTS[KnightMotion.BODY];
                parts[i].setRotationPoint(pivot[0] - chest[0], pivot[1] - chest[1], pivot[2] - chest[2]);
                bipedBody.addChild(parts[i]);
            }
        }

        private void join(int upper, int lower, float x, float y) {
            parts[lower].setRotationPoint(x, y, 0);
            parts[upper].addChild(parts[lower]);
        }

        @Override public void render(Entity entity, float step, float speed, float age, float yaw, float pitch, float scale) {
            setRotationAngles(step, speed, age, yaw, pitch, scale, entity);
            GlStateManager.pushMatrix();
            // The whole body turns about itself and leans from the feet; y grows downwards here.
            GlStateManager.translate(0, pose.drop * scale, pose.slide * scale);
            GlStateManager.rotate(pose.spin, 0, 1, 0);
            GlStateManager.translate(0, 24 * scale, 0);
            GlStateManager.rotate(pose.roll, 0, 0, 1);
            GlStateManager.rotate(pose.lean, 1, 0, 0);
            GlStateManager.translate(0, -24 * scale, 0);
            bipedBody.render(scale);
            bipedRightLeg.render(scale);
            bipedLeftLeg.render(scale);
            GlStateManager.popMatrix();
        }

        @Override public void setRotationAngles(float step, float speed, float age, float yaw, float pitch, float scale, Entity entity) {
            float turn = (float) Math.PI / 180;
            pose = motion.pose((EntityLivingBase) entity, step, speed, age, yaw * turn, pitch * turn);
            sword.showModel = !(entity instanceof EntityIgris && ((EntityIgris) entity).bare());
            if (blade != null) blade.showModel = !(entity instanceof EntityBellion && out((EntityBellion) entity, age) > 0);
            for (int i = 0; i < parts.length; i++) {
                parts[i].rotateAngleX = pose.limb[i][0];
                parts[i].rotateAngleY = pose.limb[i][1];
                parts[i].rotateAngleZ = pose.limb[i][2];
            }
        }

        // -------------------------------------------------------------------------------------------- the chain

        /** How far, in blocks, the chain is out of the hilt just now. */
        private float out(EntityBellion knight, float age) {
            float[] cast = casts.computeIfAbsent(knight, k -> new float[]{0, -1000});
            if (cast[0] != knight.moveWord()) {
                cast[0] = knight.moveWord();
                cast[1] = age;
            }
            float t = age - cast[1];
            if (knight.deathTime > 0) return 0;
            if (knight.move() == EntityBellion.LASH && t > 8 && t < 22)
                return knight.chain() * Math.min(1, Math.min((t - 8) / 2.5F, (22 - t) / 4));
            if (knight.move() == EntityBellion.TEMPEST && t > 4 && t < 18)
                return knight.chain() * Math.min(1, Math.min((t - 4) / 3, (18 - t) / 4));
            return 0;
        }

        /** Piece after piece from the hand to the point, with a ripple running along them. */
        void chain(EntityBellion knight, float partial, float scale, float size) {
            if (pose == null || link == null) return;
            float age = knight.ticksExisted + partial, length = out(knight, age);
            if (length <= 0) return;
            // Blocks to pixels of the model, which is drawn larger than life.
            float reach = length * 16 / size;
            Point3f hand = place(pose, -4);
            Vector3f way;
            if (knight.move() == EntityBellion.LASH) {
                // Level with a man's chest.
                way = new Vector3f(-hand.x, 10 - hand.y, -reach);
            } else {
                // Whirled, it stands straight out from him the way the arm points.
                way = new Vector3f(hand.x, 0, hand.z);
                if (way.lengthSquared() < 1) way.set(0, 0, -1);
            }
            way.normalize();
            way.scale(reach);
            Vector3f side = new Vector3f(-way.z, 0, way.x);
            side.normalize();
            int pieces = Math.max(2, (int) (reach / 6F));
            Point3f last = hand;
            for (int i = 1; i <= pieces; i++) {
                float along = i / (float) pieces, wave = MathHelper.sin(along * 11 - age * 1.7F) * 3.5F * MathHelper.sin(along * (float) Math.PI);
                Point3f next = new Point3f(hand.x + way.x * along + side.x * wave, hand.y + way.y * along, hand.z + way.z * along + side.z * wave);
                float dx = next.x - last.x, dy = next.y - last.y, dz = next.z - last.z;
                GlStateManager.pushMatrix();
                GlStateManager.translate((last.x + dx / 2) * scale, (last.y + dy / 2) * scale, (last.z + dz / 2) * scale);
                GlStateManager.rotate((float) Math.toDegrees(Math.atan2(dx, dz)), 0, 1, 0);
                GlStateManager.rotate((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), 1, 0, 0);
                // Thick pieces turned one against the next, with a little dark between them; the last is the point.
                GlStateManager.rotate(i % 2 == 0 ? 28 : -28, 0, 0, 1);
                float thick = i == pieces ? 4.2F : 3.1F;
                GlStateManager.scale(i == pieces ? 3.4F : 2.4F, thick, Math.sqrt(dx * dx + dy * dy + dz * dz) / 4.6);
                link.render(scale);
                GlStateManager.popMatrix();
                last = next;
            }
        }

        // -------------------------------------------------------------------------------------------- the trail

        /** Where a point of the right forearm is, in model pixels, in the given pose: the same turns as the drawing. */
        private static Point3f place(KnightMotion.Pose p, float z) {
            Matrix4f m = new Matrix4f();
            m.setIdentity();
            move(m, 0, p.drop, p.slide);
            turn(m, 1, p.spin);
            move(m, 0, 24, 0);
            turn(m, 2, p.roll);
            turn(m, 0, p.lean);
            move(m, 0, -24, 0);
            for (int part : new int[]{KnightMotion.BODY, KnightMotion.RIGHT_ARM, KnightMotion.RIGHT_FOREARM}) {
                if (part == KnightMotion.RIGHT_ARM) move(m, NamedShadowDesign.PIVOTS[part][0], NamedShadowDesign.PIVOTS[part][1], 0);
                if (part == KnightMotion.RIGHT_FOREARM) move(m, -1, ELBOW_Y, 0);
                turn(m, 2, (float) Math.toDegrees(p.limb[part][2]));
                turn(m, 1, (float) Math.toDegrees(p.limb[part][1]));
                turn(m, 0, (float) Math.toDegrees(p.limb[part][0]));
            }
            Point3f point = new Point3f(0, 5.5F, z);
            m.transform(point);
            return point;
        }

        private static void move(Matrix4f m, float x, float y, float z) {
            Matrix4f step = new Matrix4f();
            step.setIdentity();
            step.setTranslation(new Vector3f(x, y, z));
            m.mul(step);
        }

        private static void turn(Matrix4f m, int axis, float degrees) {
            Matrix4f step = new Matrix4f();
            float angle = (float) Math.toRadians(degrees);
            if (axis == 0) step.rotX(angle);
            else if (axis == 1) step.rotY(angle);
            else step.rotZ(angle);
            m.mul(step);
        }

        /** A glowing ribbon behind the blade wherever it has just been moving fast. */
        void trail(float scale, float tip, float red, float green, float blue) {
            if (pose == null || pose.strike == null) return;
            int steps = 14;
            Point3f[] inner = new Point3f[steps], outer = new Point3f[steps];
            for (int i = 0; i < steps; i++) {
                KnightMotion.Pose before = motion.play(pose.strike, Math.max(0, pose.strikeAt - i * .22F));
                inner[i] = place(before, -5);
                outer[i] = place(before, tip);
            }
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthMask(false);
            GlStateManager.shadeModel(7425);
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i + 1 < steps; i++) {
                float speed = MathHelper.clamp((outer[i].distance(outer[i + 1]) - 1.2F) / 3.5F, 0, 1);
                float near = (1 - i / (float) steps) * speed, far = (1 - (i + 1) / (float) steps) * speed;
                if (near <= 0) continue;
                vertex(buffer, inner[i], scale, red, green, blue, near * .15F);
                vertex(buffer, outer[i], scale, red, green, blue, near * .85F);
                vertex(buffer, outer[i + 1], scale, red, green, blue, far * .85F);
                vertex(buffer, inner[i + 1], scale, red, green, blue, far * .15F);
                // A hot edge along the point of the blade.
                Point3f edge = new Point3f(), next = new Point3f();
                edge.interpolate(inner[i], outer[i], .82F);
                next.interpolate(inner[i + 1], outer[i + 1], .82F);
                float warm = Math.min(1, green + .6F), pale = Math.min(1, blue + .45F);
                vertex(buffer, edge, scale, 1, warm, pale, near);
                vertex(buffer, outer[i], scale, 1, warm, pale, near);
                vertex(buffer, outer[i + 1], scale, 1, warm, pale, far);
                vertex(buffer, next, scale, 1, warm, pale, far);
            }
            tessellator.draw();
            GlStateManager.shadeModel(7424);
            GlStateManager.depthMask(true);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
        }

        private static void vertex(BufferBuilder buffer, Point3f p, float scale, float red, float green, float blue, float alpha) {
            buffer.pos(p.x * scale, p.y * scale, p.z * scale).color(red, green, blue, alpha).endVertex();
        }
    }
}