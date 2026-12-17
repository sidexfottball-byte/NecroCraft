package studio.osx2.necrocraft.client;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import studio.osx2.necrocraft.EntityElf;
import studio.osx2.necrocraft.NecroCraft;

/** The three gate elves, each a Blockbench rig made by docs/art/elves.js. */
final class ElfRenderer extends RenderLiving<EntityElf> {
    private static final Map<String, BlockbenchModel> MODELS = new HashMap<>();
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

    ElfRenderer(RenderManager manager) { super(manager, new Pose(), .5F); }

    @Override protected ResourceLocation getEntityTexture(EntityElf elf) {
        return TEXTURES.computeIfAbsent(elf.id(), id -> new ResourceLocation(NecroCraft.ID, "textures/entity/" + id + ".png"));
    }

    /** They fall by their own clip, not by being tipped over. */
    @Override protected float getDeathMaxRotation(EntityElf elf) { return 0; }

    @Override protected void preRenderCallback(EntityElf elf, float partial) {
        float size = elf instanceof EntityElf.King ? 1.12F : elf instanceof EntityElf.Dark ? 1.04F : 1F;
        GlStateManager.scale(size, size, size);
    }

    @Override public void doRender(EntityElf elf, double x, double y, double z, float yaw, float partial) {
        // the only tell between the dark one and his copies: a copy casts no shadow
        shadowSize = elf.isInvisible() || elf instanceof EntityElf.Dark && ((EntityElf.Dark) elf).clone_() ? 0
                : elf instanceof EntityElf.King ? 1.1F : .5F;
        super.doRender(elf, x, y, z, yaw, partial);
    }

    private static final class Playing {
        String name, from;
        double time, fromTime;
        float changedAt;
        boolean running;
    }

    private static final class Pose extends ModelBase {
        private final Map<Entity, Playing> playing = new WeakHashMap<>();

        @Override public void render(Entity entity, float step, float speed, float age, float yaw, float pitch, float scale) {
            EntityElf elf = (EntityElf) entity;
            BlockbenchModel data = MODELS.computeIfAbsent(elf.id(),
                    id -> BlockbenchModel.load(new ResourceLocation(NecroCraft.ID, "models/entity/" + id + ".bbmodel"), true));
            if (data == null) return;
            float partial = Math.max(0, Math.min(1, age - elf.ticksExisted));
            boolean king = elf instanceof EntityElf.King;
            Playing now = playing.computeIfAbsent(entity, key -> new Playing());
            String name = "idle";
            double time = (age + elf.getEntityId() * 7) / 20.0;
            String move = elf.clip();
            boolean acting = false;
            if (elf.deathTime > 0) {
                name = "death";
                time = (elf.deathTime + partial) / 20.0;
                acting = true;
            } else if (move != null && data.animation(move) != null) {
                name = move;
                time = elf.actTicks(partial) / 20.0;
                acting = true;
            } else if (speed > ("walk".equals(now.name) || "run".equals(now.name) ? .035F : .065F)) {
                // a little slack between the two gaits, so that one at the boundary does not flicker
                now.running = speed > (now.running ? .5F : .68F);
                name = now.running ? "run" : "walk";
                time = step * (now.running ? (king ? .05 : .062) : king ? .075 : .103);
            } else now.running = false;
            if (!name.equals(now.name)) {
                now.from = now.name;
                now.fromTime = now.time;
                now.changedAt = age;
                now.name = name;
            }
            now.time = time;
            double fadeTicks = acting ? 1.8 : 3.2;
            double mix = now.from == null ? 1 : Math.max(0, Math.min(1, (age - now.changedAt) / fadeTicks));
            mix = mix * mix * (3 - 2 * mix);
            BlockbenchModel.Animation from = now.from == null || mix >= 1 ? null : data.animation(now.from);
            GlStateManager.translate(0, 1.501F, 0);
            GlStateManager.scale(-1, -1, 1);
            if ("spin".equals(name)) {
                double t = Math.max(0, Math.min(1, (time - .3) / .75));
                GlStateManager.rotate((float) (720 * t * t * (3 - 2 * t)), 0, 1, 0);
            }
            GlStateManager.disableCull();
            data.draw(data.animation(name), time, from, now.fromTime, mix);
            GlStateManager.enableCull();
        }
    }
}
