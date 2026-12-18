package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntityMercenary;
import studio.osx2.necrocraft.EntityTavernSeat;
import studio.osx2.necrocraft.NecroCraft;

/** Only the existing tavern bard has these client-side motion layers. No sound is played by the renderer. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class LornMotion {
    private static final ResourceLocation GUITAR = new ResourceLocation("minecraft", "block.note.guitar");
    private static final Map<EntityMercenary, State> STATES = new WeakHashMap<>();
    private static final double BLOCKS_PER_CYCLE = 1.07;
    private static final class State {
        double x, z, distance, time, fromTime;
        float age = Float.NaN, entered, lastNote = -1000;
        String clip, from;
    }

    private LornMotion() {}

    /** Use the real records-channel notes emitted by TavernLife, not sitting/drinking swings or a synthetic timer. */
    @SubscribeEvent
    public static void hear(PlaySoundEvent event) {
        ISound sound = event.getSound();
        if (sound == null || sound.getCategory() != SoundCategory.RECORDS || !GUITAR.equals(sound.getSoundLocation())) return;
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.world;
        if (world == null) return;
        final double x = sound.getXPosF(), y = sound.getYPosF(), z = sound.getZPosF();
        EntityMercenary.Berserk closest = null;
        double best = 2.25;
        BlockPos at = new BlockPos(x, y, z);
        for (EntityMercenary.Berserk bard : world.getEntitiesWithinAABB(EntityMercenary.Berserk.class,
                new AxisAlignedBB(x-2, y-2, z-2, x+2, y+2, z+2))) {
            if (!bard.tavernBardAppearance()) continue;
            // The server quantizes its sound to the bard's block, sometimes just before the latest movement update.
            double range = bard.getDistanceSq(x, y, z);
            if (range < best && bard.getPosition().distanceSq(at) <= 2.0) {
                best = range;
                closest = bard;
            }
        }
        if (closest != null) {
            State state = STATES.computeIfAbsent(closest, key -> new State());
            state.lastNote = closest.ticksExisted;
        }
    }

    static void draw(EntityMercenary bard, BlockbenchModel model, float speed, float age, float partial) {
        State s = STATES.computeIfAbsent(bard, key -> new State());
        boolean seated = bard.getRidingEntity() instanceof EntityTavernSeat;
        double x = bard.prevPosX + (bard.posX - bard.prevPosX) * partial;
        double z = bard.prevPosZ + (bard.posZ - bard.prevPosZ) * partial;
        double moved = Double.isNaN(s.age) ? 0 : Math.hypot(x-s.x, z-s.z);
        boolean continuous = !Float.isNaN(s.age) && age >= s.age && age-s.age <= 4.5F;
        if (!seated && continuous && moved < .48) s.distance += moved;
        s.x = x;
        s.z = z;
        s.age = age;
        boolean walking = !seated && speed > ("walk".equals(s.clip) ? .035F : .068F);
        double noteAge = (age - s.lastNote) / 20.0;
        boolean sounding = !walking && (bard.onGround || seated) && noteAge >= 0 && noteAge < .565 && bard.hurtTime == 0;
        String chosen = seated ? (sounding ? "sit_strum" : "sit")
                : walking ? "walk" : sounding ? "strum" : "idle";
        BlockbenchModel.Animation clip = model.animation(chosen);
        if (clip == null) return;
        double time = walking ? (s.distance / BLOCKS_PER_CYCLE) * clip.length()
                : sounding ? Math.min(clip.length(), noteAge)
                : (age + bard.getEntityId() * 7) / 20.0;
        if (!chosen.equals(s.clip)) {
            s.from = s.clip;
            s.fromTime = s.time;
            s.clip = chosen;
            s.entered = age;
        }
        s.time = time;
        final boolean seatChanged = s.from != null && chosen.startsWith("sit") != s.from.startsWith("sit");
        final boolean strum = chosen.endsWith("strum") || s.from != null && s.from.endsWith("strum");
        double fade = s.from == null || seatChanged ? 1 :
                Math.max(0, Math.min(1, (age-s.entered)/(strum ? 2.1 : 3.2)));
        fade = fade*fade*(3-2*fade);
        BlockbenchModel.Animation from = fade >= 1 ? null : model.animation(s.from);
        GlStateManager.translate(0,1.501F,0);
        GlStateManager.scale(-1,-1,1);
        GlStateManager.disableCull();
        model.draw(clip,time,from,s.fromTime,fade);
        GlStateManager.enableCull();
    }
}
