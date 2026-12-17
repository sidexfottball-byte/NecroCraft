package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.EntityCrimsonExecutioner;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class ExecutionerPlateInput {
    private ExecutionerPlateInput(){}
    private static EntityCrimsonExecutioner target(Minecraft mc,float partial){
        if(mc.player==null||mc.world==null||mc.currentScreen!=null||mc.player.isHandActive())return null;
        RayTraceResult hit=mc.objectMouseOver;
        double nearest=hit==null||hit.typeOfHit==RayTraceResult.Type.MISS||hit.hitVec==null?4.01
                :hit.hitVec.distanceTo(mc.player.getPositionEyes(partial));
        EntityCrimsonExecutioner target=null;
        for(EntityCrimsonExecutioner spider:mc.world.getEntitiesWithinAABB(EntityCrimsonExecutioner.class,
                mc.player.getEntityBoundingBox().grow(6))){
            double d=spider.plateHit(mc.player,partial);
            if(d>=0&&d<=nearest){target=spider;nearest=d;}
        }
        return target;
    }
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void click(MouseEvent evt){
        Minecraft mc=Minecraft.getMinecraft();
        if(!evt.isButtonstate()||evt.getButton()<0||evt.getButton()-100!=mc.gameSettings.keyBindAttack.getKeyCode())return;
        EntityCrimsonExecutioner spider=target(mc,1);
        if(spider==null)return;
        evt.setCanceled(true);
        // Flush the current aim before the custom strike, just as a melee click uses live aim.
        mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketPlayer.Rotation(
                mc.player.rotationYaw,mc.player.rotationPitch,mc.player.onGround));
        mc.player.swingArm(EnumHand.MAIN_HAND);
        BestiaryProgressNetwork.strikeExecutionerPlate(spider.getEntityId());
    }
    @SubscribeEvent public static void crosshair(RenderGameOverlayEvent.Post event){
        if(event.getType()!=RenderGameOverlayEvent.ElementType.CROSSHAIRS)return;
        Minecraft mc=Minecraft.getMinecraft();
        if(target(mc,event.getPartialTicks())==null)return;
        ScaledResolution size=event.getResolution();
        String name=I18n.format("necrocraft.executioner.plate_target");
        mc.fontRenderer.drawStringWithShadow(name,(size.getScaledWidth()-mc.fontRenderer.getStringWidth(name))/2F,
                size.getScaledHeight()/2F+10,0xFFC569);
    }
    static boolean trackingConflict(Minecraft mc,float pt) { return target(mc,pt)!=null; }
}
