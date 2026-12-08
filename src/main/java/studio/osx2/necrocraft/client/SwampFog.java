package studio.osx2.necrocraft.client;

import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import studio.osx2.necrocraft.InfectedSwamp;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SwampBlocks;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SwampFog {
    private static final Random RANDOM = new Random();
    private static WorldClient world;
    private static float previous, coverage;
    /** How much of the sky is swamp sky; it changes slower than the fog, so leaving the swamp is a gradual dawn. */
    private static float skyBefore, skyCover;
    private static final IRenderHandler SKY = new IRenderHandler() {
        @Override public void render(float partial, WorldClient level, Minecraft mc) {
            level.provider.setSkyRenderer(null);
            try {
                mc.renderGlobal.renderSky(partial, 2);
            } finally {
                level.provider.setSkyRenderer(this);
            }
            darkenSky(mc.getRenderViewEntity(), partial);
        }
    };
    private static int untilWake;
    private static BlockPos wake;
    private static EnumFacing wakeDirection;
    private static int wakeAge;

    private SwampFog() {}

    static boolean hasSwampAir() { return coverage > .01F; }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        if (world != client.world) {
            world = client.world;
            previous = coverage = 0;
            skyBefore = skyCover = 0;
            wake = null;
            untilWake = 100;
            if (world != null && world.provider.getSkyRenderer() == null) world.provider.setSkyRenderer(SKY);
        }
        Entity viewer = client.getRenderViewEntity();
        if (world == null || viewer == null || world.provider.getDimension() != 0 || client.isGamePaused()) return;

        BlockPos eye = new BlockPos(viewer.posX, viewer.posY + viewer.getEyeHeight(), viewer.posZ);
        float target = 0;
        for (int x = -12; x <= 12; x += 12) for (int z = -12; z <= 12; z += 12) {
            BlockPos sample = eye.add(x, 0, z);
            if (world.isBlockLoaded(sample, false) && world.getBiome(sample) instanceof InfectedSwamp) target += 1F / 9;
        }
        previous = coverage;
        coverage += MathHelper.clamp(target - coverage, -.035F, .035F);
        skyBefore = skyCover;
        skyCover += MathHelper.clamp(target - skyCover, -.012F, .012F);
        if (coverage < .50F || Math.abs(eye.getY() - world.getSeaLevel()) > 10 || viewer.isInWater()) {
            wake = null;
            untilWake = Math.max(untilWake, 80);
            return;
        }
        if (wake != null) {
            if (wakeAge++ % 5 == 0) drawWakeStep();
        } else if (--untilWake <= 0) {
            untilWake = findWake(eye) ? 320 + RANDOM.nextInt(240) : 60;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW) public static void color(EntityViewRenderEvent.FogColors event) {
        Entity viewer=event.getEntity();
        if(event.getState().getMaterial()==Material.WATER && viewer.world.provider.getDimension()==0
                && viewer.world.getBiome(new BlockPos(viewer.posX,viewer.posY,viewer.posZ)) instanceof InfectedSwamp) {
            event.setRed(.04F);
            event.setGreen(.15F);
            event.setBlue(.055F);
            return;
        }
        float strength = strength(event) * .94F;
        if (strength <= 0) return;
        float light = event.getRed() * .28F + event.getGreen() * .55F + event.getBlue() * .17F;
        // A dark, slightly green haze: the far bank melts into the same colour as the sky above it.
        event.setRed(mix(event.getRed(), light * .15F, strength));
        event.setGreen(mix(event.getGreen(), light * .27F, strength));
        event.setBlue(mix(event.getBlue(), light * .19F, strength));
    }

    /** Called after the vanilla sky is drawn and before the terrain: multiplies only the sky, so the day turns dark. */
    private static void darkenSky(Entity viewer, float partial) {
        if (viewer == null || viewer.world != world || hasEffect(viewer, MobEffects.BLINDNESS)
                || viewer.isInsideOfMaterial(Material.WATER) || viewer.isInsideOfMaterial(Material.LAVA)) return;
        float strength = mix(skyBefore, skyCover, partial);
        if (strength <= .005F) return;
        int matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_ZERO, GL11.GL_SRC_COLOR, GL11.GL_ZERO, GL11.GL_ONE);
            GL11.glColor4f(mix(1, .20F, strength), mix(1, .31F, strength), mix(1, .24F, strength), 1);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(-1, -1);
            GL11.glVertex2f(1, -1);
            GL11.glVertex2f(1, 1);
            GL11.glVertex2f(-1, 1);
            GL11.glEnd();
        } finally {
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(matrixMode);
            GL11.glPopAttrib();
        }
    }

    private static float strength(EntityViewRenderEvent event) {
        return event.getState().getMaterial() == Material.AIR
                ? strength(event.getEntity(), (float) event.getRenderPartialTicks()) : 0;
    }

    private static float strength(Entity viewer, float partial) {
        if (viewer == null || viewer.world != world || hasEffect(viewer, MobEffects.BLINDNESS)) return 0;
        double eye = viewer.prevPosY + (viewer.posY - viewer.prevPosY) * partial + viewer.getEyeHeight();
        float elevation = (float) Math.abs(eye - world.getSeaLevel() - 3);
        float low = MathHelper.clamp(1 - (elevation - 3) / 18, 0, 1);
        return mix(previous, coverage, partial) * low;
    }

    private static boolean hasEffect(Entity entity, net.minecraft.potion.Potion effect) {
        return entity instanceof EntityLivingBase && ((EntityLivingBase) entity).isPotionActive(effect);
    }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void mist(RenderWorldLastEvent event) {
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        float partial = event.getPartialTicks();
        float strength = strength(viewer, partial);
        if (strength <= .005F || viewer.isInsideOfMaterial(Material.WATER)
                || viewer.isInsideOfMaterial(Material.LAVA)) return;
        SwampMist.render(viewer, partial, world.getSeaLevel(), strength);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void shadow(RenderWorldLastEvent event) {
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        float strength = strength(viewer, event.getPartialTicks());
        if (strength <= .005F || viewer.isInsideOfMaterial(Material.WATER)
                || viewer.isInsideOfMaterial(Material.LAVA) || hasEffect(viewer, MobEffects.NIGHT_VISION)) return;
        // Multiply the finished world once, before the HUD. Local lights keep their contrast.
        int matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_ZERO, GL11.GL_SRC_COLOR, GL11.GL_ZERO, GL11.GL_ONE);
            GL11.glColor4f(mix(1, .53F, strength), mix(1, .55F, strength), mix(1, .60F, strength), 1);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(-1, -1);
            GL11.glVertex2f(1, -1);
            GL11.glVertex2f(1, 1);
            GL11.glVertex2f(-1, 1);
            GL11.glEnd();
        } finally {
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(matrixMode);
            GL11.glPopAttrib();
        }
    }

    private static float mix(float from, float to, float weight) { return from + (to - from) * weight; }

    private static boolean findWake(BlockPos eye) {
        BlockPos origin = new BlockPos(eye.getX(), world.getSeaLevel() - 1, eye.getZ());
        for (int n = 0; n < 16; n++) {
            BlockPos start = origin.add(RANDOM.nextInt(21) - 10, 0, RANDOM.nextInt(21) - 10);
            if (start.distanceSq(origin) < 9 || !openWater(world, start)
                    || !(world.getBiome(start) instanceof InfectedSwamp)) continue;
            EnumFacing direction = EnumFacing.HORIZONTALS[RANDOM.nextInt(4)];
            BlockPos end = start.offset(direction, 2);
            if (!openWater(world, start.offset(direction)) || !openWater(world, end)) continue;
            if (!nearRoot(end)) continue;
            wake = start;
            wakeDirection = direction;
            wakeAge = 0;
            return true;
        }
        return false;
    }

    private static boolean openWater(World level, BlockPos pos) {
        return level.isBlockLoaded(pos, false) && level.getBlockState(pos).getMaterial() == Material.WATER
                && level.isAirBlock(pos.up());
    }

    private static boolean nearRoot(BlockPos end) {
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            BlockPos root = end.offset(side);
            if (world.isBlockLoaded(root, false)
                    && (SwampBlocks.isMangroveRoot(world.getBlockState(root).getBlock())
                    || SwampBlocks.isMangroveRoot(world.getBlockState(root.up()).getBlock()))) return true;
        }
        return false;
    }

    private static void drawWakeStep() {
        int step = (wakeAge - 1) / 5;
        BlockPos water = wake.offset(wakeDirection, step);
        if (!openWater(world, water)) {
            wake = null;
            return;
        }
        double x = water.getX() + .5;
        double y = water.getY() + .88;
        double z = water.getZ() + .5;
        world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, x - .11, y, z + .08, .02, .10, 0);
        world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, x + .10, y, z - .07, 0, .10, .02);
        world.spawnParticle(EnumParticleTypes.WATER_WAKE, x, y + .11, z, .01, 0, .01);
        if (step == 2) {
            world.spawnParticle(EnumParticleTypes.WATER_SPLASH, x, y + .10, z, .015, .07, .015);
            world.playSound(x, y, z, SoundEvents.ENTITY_BOBBER_SPLASH, SoundCategory.AMBIENT, .22F, .65F, false);
            wake = null;
        }
    }
}
