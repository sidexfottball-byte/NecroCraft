package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.LairDecor;
import studio.osx2.necrocraft.NecroCraft;

/**
 * A pile of skulls is drawn far wider than its block, but the game only checks the block under the crosshair. Holding the
 * attack key on any part of the pile therefore smashes it.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class HeapSmash {
    private static int cooldown;

    private HeapSmash() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player == null || mc.world == null || mc.currentScreen != null || player.isSpectator()
                || !mc.gameSettings.keyBindAttack.isKeyDown()) return;
        Vec3d eye = player.getPositionEyes(1);
        Vec3d end = eye.add(player.getLook(1).scale(5));
        RayTraceResult over = mc.objectMouseOver;
        boolean onBlock = over != null && over.typeOfHit == RayTraceResult.Type.BLOCK;
        double best = onBlock ? over.hitVec.distanceTo(eye) : 5.5;
        BlockPos found = null;
        BlockPos base = player.getPosition();
        for (BlockPos pos : BlockPos.getAllInBoxMutable(base.add(-7, -5, -7), base.add(7, 6, 7))) {
            if (!LairDecor.isHeap(mc.world.getBlockState(pos))) continue;
            AxisAlignedBB box = mc.world.getBlockState(pos).getBoundingBox(mc.world, pos).offset(pos);
            RayTraceResult hit = box.calculateIntercept(eye, end);
            if (hit == null) continue;
            double distance = hit.hitVec.distanceTo(eye);
            if (distance < best) {
                best = distance;
                found = pos.toImmutable();
            }
        }
        // When the crosshair is already on the pile's own block the ordinary digging works.
        if (found == null || onBlock && over.getBlockPos().equals(found)) return;
        BestiaryProgressNetwork.requestSmashHeap(found);
        player.swingArm(EnumHand.MAIN_HAND);
        cooldown = 8;
    }
}