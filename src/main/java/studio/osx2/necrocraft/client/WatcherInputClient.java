package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import studio.osx2.necrocraft.EntityStoneWatcher;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.WatcherInput;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class WatcherInputClient {
    private static EntityStoneWatcher watcher;
    private static EntityPlayerSP player;
    private static int stamp, view, grace, lookSamples, motionCooldown, previousMotion;
    private static boolean attackEdge, attackHeld;
    private static float yaw, pitch;
    private static double x, y, z;
    private static final float[] yawHistory = new float[3], pitchHistory = new float[3];

    private WatcherInputClient() {}

    private static boolean playing(Minecraft mc) {
        EntityPlayerSP p = mc.player;
        return mc.world != null && p != null && WatcherInput.inGateDimension(p.dimension) && mc.currentScreen == null && mc.inGameHasFocus
                && mc.getRenderViewEntity() == p && !mc.isGamePaused()
                && p.isEntityAlive() && !p.isSpectator() && !p.isCreative();
    }

    @SubscribeEvent public static void mouse(InputEvent.MouseInputEvent ignored) {
        Minecraft mc = Minecraft.getMinecraft();
        int button = Mouse.getEventButton();
        if (!playing(mc) || button < 0 || !Mouse.getEventButtonState()) return;
        int code = button - 100;
        if (mc.gameSettings.keyBindAttack.getKeyCode() == code) attackEdge = true;
        if (mc.gameSettings.keyBindUseItem.isActiveAndMatches(code)) useTrialLever(mc.player);
    }

    @SubscribeEvent public static void key(InputEvent.KeyInputEvent ignored) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!playing(mc) || !Keyboard.getEventKeyState() || Keyboard.isRepeatEvent()) return;
        int code = Keyboard.getEventKey();
        if (code != 0 && mc.gameSettings.keyBindAttack.getKeyCode() == code) attackEdge = true;
        if (code != 0 && mc.gameSettings.keyBindUseItem.isActiveAndMatches(code)) useTrialLever(mc.player);
    }

    private static void useTrialLever(EntityPlayerSP p) {
        // This is a separate raw use edge: do not cancel vanilla use or report held use.
        for (EntityStoneWatcher boss : p.world.getEntitiesWithinAABB(EntityStoneWatcher.class,
                p.getEntityBoundingBox().grow(88), b -> b.isEntityAlive() && b.inArenaFight()
                        && b.pose() == EntityStoneWatcher.COUNT && b.containsPlayer(p))) {
            if (boss.aimsAtTrialLever(p)) {
                WatcherInput.send(boss, WatcherInput.INTERACT);
                return;
            }
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!playing(mc)) {
            player = null; watcher = null; attackEdge = attackHeld = false;
            return;
        }
        EntityPlayerSP p = mc.player;
        EntityStoneWatcher boss = null;
        if (watcher != null && watcher.world == p.world && watching(watcher, p)) boss = watcher;
        else for (EntityStoneWatcher candidate : p.world.getEntitiesWithinAABB(EntityStoneWatcher.class,
                p.getEntityBoundingBox().grow(88), b -> watching(b, p))) {
            boss = candidate;
            break;
        }
        if (boss == null) {
            player = null; watcher = null; attackEdge = false;
            return;
        }

        boolean held = mc.gameSettings.keyBindAttack.isKeyDown();
        double dx = p.posX - x, dy = p.posY - y, dz = p.posZ - z;
        boolean reset = p != player || watcher != boss || stamp != boss.poseStamp()
                || mc.gameSettings.thirdPersonView != view || dx*dx + dy*dy + dz*dz > 9;
        if (reset) {
            player = p; watcher = boss; stamp = boss.poseStamp(); view = mc.gameSettings.thirdPersonView;
            yaw = p.rotationYaw; pitch = p.rotationPitch;
            lookSamples = previousMotion = motionCooldown = 0;
            grace = 2;
            attackHeld = held;
        }
        x = p.posX; y = p.posY; z = p.posZ;

        int mask = 0;
        if (attackEdge || held && !attackHeld) mask |= WatcherInput.ATTACK;
        attackHeld = held;
        attackEdge = false;

        int motion = 0;
        if (p.movementInput != null && !p.isRiding()) {
            if (Math.abs(p.movementInput.moveForward) > .12F || Math.abs(p.movementInput.moveStrafe) > .12F)
                motion |= WatcherInput.STEP;
            if (p.movementInput.jump) motion |= WatcherInput.JUMP;
        }
        if (motion != 0 && (motion != previousMotion || motionCooldown <= 0)) {
            mask |= motion;
            motionCooldown = 3;
        }
        motionCooldown--;
        previousMotion = motion;

        if (grace > 0) {
            grace--;
            lookSamples = 0;
        } else {
            // Net angular change over three local client tick intervals; small jitter
            // and direction reversals cancel. This never uses arriving server look packets.
            float dyaw = MathHelper.wrapDegrees(p.rotationYaw - yaw);
            float dpitch = p.rotationPitch - pitch;
            yawHistory[2] = yawHistory[1]; yawHistory[1] = yawHistory[0]; yawHistory[0] = dyaw;
            pitchHistory[2] = pitchHistory[1]; pitchHistory[1] = pitchHistory[0]; pitchHistory[0] = dpitch;
            lookSamples = Math.min(3, lookSamples + 1);
            float sumYaw = 0, sumPitch = 0;
            for (int i = 0; i < lookSamples; ++i) { sumYaw += yawHistory[i]; sumPitch += pitchHistory[i]; }
            if (dyaw*dyaw + dpitch*dpitch >= 20*20 || sumYaw*sumYaw + sumPitch*sumPitch >= 29*29) {
                mask |= WatcherInput.LOOK;
                lookSamples = 0;
            }
        }
        yaw = p.rotationYaw; pitch = p.rotationPitch;
        if (mask != 0) WatcherInput.send(boss, mask);
    }

    private static boolean watching(EntityStoneWatcher boss, EntityPlayerSP p) {
        return boss.isEntityAlive() && boss.inArenaFight() && boss.pose() == EntityStoneWatcher.WATCH
                && boss.containsPlayer(p);
    }
}
