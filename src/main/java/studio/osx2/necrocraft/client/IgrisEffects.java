package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntityIgris;
import studio.osx2.necrocraft.NecroCraft;

/** What the fight with Igris looks and feels like: the shaking view, rings in the dust, red afterimages. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class IgrisEffects {
    static final float GHOST_TICKS = 7;

    static final class Ghost {
        double x, y, z;
        float yaw, born;
    }

    private static final class Track {
        double x, y, z;
        float yaw;
        /** When the server last said he stepped. */
        int stepAt = -100;
        final List<Ghost> ghosts = new ArrayList<>();
    }

    private static final Map<EntityIgris, Track> TRACKS = new WeakHashMap<>();
    private static float shake;
    private static long shakeStarted;

    private IgrisEffects() {}

    static List<Ghost> ghosts(EntityIgris igris) {
        Track track = TRACKS.get(igris);
        return track == null ? Collections.emptyList() : track.ghosts;
    }

    public static void status(EntityIgris igris, byte id) { status(igris, igris.serves(), id); }

    /** Bellion's blows are felt the same way. */
    public static void status(net.minecraft.entity.EntityLivingBase igris, boolean serves, byte id) {
        Minecraft mc = Minecraft.getMinecraft();
        if (id == EntityIgris.STEP && igris instanceof EntityIgris) {
            // Only a real step leaves the red afterimages; see tick.
            Track track = TRACKS.get(igris);
            if (track != null) track.stepAt = igris.ticksExisted;
        }
        if (mc.player == null || id == EntityIgris.STEP) return;
        double distance = mc.player.getDistance(igris);
        if (distance < 9 && !serves) {
            shake = id == EntityIgris.HEAVY ? 1.7F : id == EntityIgris.SEIZE ? 1F : .75F;
            shakeStarted = System.nanoTime();
        }
        if (id == EntityIgris.SEIZE) return;
        World world = igris.world;
        double yaw = Math.toRadians(igris.renderYawOffset);
        double x = igris.posX - Math.sin(yaw) * 2, z = igris.posZ + Math.cos(yaw) * 2;
        // Only the heavy blow raises a ring of dust; the quick ones must not hide the fighters.
        if (id == EntityIgris.HEAVY) for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10;
            world.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, x, igris.posY + .1, z, Math.cos(a) * .35, .01, Math.sin(a) * .35);
        }
        for (int i = 0; i < 14; i++)
            world.spawnParticle(EnumParticleTypes.REDSTONE, x + world.rand.nextGaussian() * .5, igris.posY + 1.2 + world.rand.nextGaussian() * .5,
                    z + world.rand.nextGaussian() * .5, 0, 0, 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || mc.world == null || mc.isGamePaused()) return;
        for (Entity entity : mc.world.loadedEntityList) {
            if (!(entity instanceof EntityIgris)) continue;
            EntityIgris igris = (EntityIgris) entity;
            Track track = TRACKS.get(igris);
            if (track == null) {
                track = new Track();
                TRACKS.put(igris, track);
            } else {
                double dx = igris.posX - track.x, dy = igris.posY - track.y, dz = igris.posZ - track.z, far = dx * dx + dy * dy + dz * dz;
                // A jump this long right after his step is the step itself. Not a servant catching up with its master by a
                // teleport, nor a late position from the server: those left whole rows of solid red figures behind.
                if (far > 1.7 * 1.7 && far < 14 * 14 && igris.ticksExisted - track.stepAt <= 4) for (int i = 0; i < 4; i++) {
                    Ghost ghost = new Ghost();
                    ghost.x = track.x + dx * i / 4;
                    ghost.y = track.y + dy * i / 4;
                    ghost.z = track.z + dz * i / 4;
                    ghost.yaw = track.yaw;
                    ghost.born = igris.ticksExisted - (3 - i);
                    track.ghosts.add(ghost);
                }
            }
            float age = igris.ticksExisted;
            track.ghosts.removeIf(ghost -> age - ghost.born > GHOST_TICKS);
            track.x = igris.posX;
            track.y = igris.posY;
            track.z = igris.posZ;
            track.yaw = igris.renderYawOffset;
            // His own presence: embers rise from him, thicker when he fights with his hands.
            for (int i = 0; i < (igris.bare() ? 4 : 1); i++)
                mc.world.spawnParticle(EnumParticleTypes.REDSTONE, igris.posX + (mc.world.rand.nextDouble() - .5) * 1.1,
                        igris.posY + mc.world.rand.nextDouble() * 2.3, igris.posZ + (mc.world.rand.nextDouble() - .5) * 1.1, 0, 0, 0);
            if (igris.move() == EntityIgris.CHOKE) {
                double yaw = Math.toRadians(igris.renderYawOffset);
                mc.world.spawnParticle(EnumParticleTypes.SPELL_WITCH, igris.posX - Math.sin(yaw), igris.posY + 2,
                        igris.posZ + Math.cos(yaw), 0, 0, 0);
            }
        }
    }

    @SubscribeEvent
    public static void camera(EntityViewRenderEvent.CameraSetup event) {
        if (shake <= 0) return;
        double age = (System.nanoTime() - shakeStarted) * 1e-9;
        float fade = (float) MathHelper.clamp(1 - age / .45, 0, 1);
        if (fade <= 0) {
            shake = 0;
            return;
        }
        float power = shake * fade * fade;
        event.setRoll(event.getRoll() + (float) (power * 5 * Math.cos(age * 47)));
        event.setPitch(event.getPitch() + (float) (power * 3 * Math.sin(age * 61)));
        event.setYaw(event.getYaw() + (float) (power * 2 * Math.sin(age * 37)));
    }
}
