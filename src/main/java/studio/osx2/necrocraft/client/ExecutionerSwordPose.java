package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntityCrimsonExecutioner;
import studio.osx2.necrocraft.ExecutionerMotion;
import studio.osx2.necrocraft.ExecutionerParry;
import studio.osx2.necrocraft.NecroCraft;
import java.nio.FloatBuffer;

/** Renders the real held item against the same articulated blade segment as the server. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class ExecutionerSwordPose {
    private static final ModelPlayer CLASSIC=new ModelPlayer(0,false), SLIM=new ModelPlayer(0,true);
    private static final FloatBuffer BASIS=GLAllocation.createDirectFloatBuffer(16);

    private ExecutionerSwordPose() {}

    static boolean active(Entity player) {
        if(!(player instanceof AbstractClientPlayer)||player.isInvisible()||!player.isEntityAlive()
                ||!(((AbstractClientPlayer)player).getHeldItemMainhand().getItem() instanceof ItemSword))return false;
        for(EntityCrimsonExecutioner e:player.world.getEntitiesWithinAABB(EntityCrimsonExecutioner.class,player.getEntityBoundingBox().grow(7)))
            if(e.lockPlayer()==player.getEntityId()&&ExecutionerParry.showsSword(e.phase(),e.phaseAge()))return true;
        return false;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hand(RenderSpecificHandEvent e) {
        if(e.getHand()==EnumHand.MAIN_HAND && active(Minecraft.getMinecraft().player))e.setCanceled(true);
    }

    static void render(EntityCrimsonExecutioner mob,double x,double y,double z,float partial) {
        if(!ExecutionerParry.showsSword(mob.phase(),mob.phaseAge()))return;
        Entity entity=mob.world.getEntityByID(mob.lockPlayer());
        if(!(entity instanceof AbstractClientPlayer)||entity.isInvisible()||!entity.isEntityAlive())return;
        AbstractClientPlayer player=(AbstractClientPlayer)entity;
        ItemStack stack=player.getHeldItemMainhand();
        if(!(stack.getItem() instanceof ItemSword))return;
        double age=mob.phaseAge()+partial;
        Vec3d origin=loc(mob,partial), feet=loc(player,partial);
        Vec3d renderOffset=new Vec3d(x,y,z).subtract(origin);
        Vec3d contact=mob.lockContact(origin.x,origin.y,origin.z,age);
        int side=player.getPrimaryHand()==EnumHandSide.RIGHT?1:-1;
        double yaw=Math.toRadians(player.renderYawOffset);
        Vec3d forward=Vec3d.fromPitchYaw(0,player.renderYawOffset), right=new Vec3d(-Math.cos(yaw),0,-Math.sin(yaw));
        Vec3d shoulder=feet.addVector(0,player.isSneaking()?1.27:1.47,0).add(right.scale(side*.29));
        Vec3d align=new Vec3d(contact.x-shoulder.x,.08,contact.z-shoulder.z).normalize();
        if(align.lengthSquared()<.01)align=forward;
        double strain=mob.lockPressure(age);
        double beat=mob.phase()==ExecutionerParry.HOLD?mob.lockBeatRebound(age):0;
        double miss=mob.phase()==ExecutionerParry.BREAK?ExecutionerParry.swordRebound(age):0;
        double quiver=mob.phase()==ExecutionerParry.HOLD?ExecutionerParry.tremor(age)*(1-.5*beat):0;
        Vec3d blade=align.scale(.06+.13*strain+.054*quiver+.16*beat-.21*miss)
                .add(right.scale(-side*(.71+.20*strain-.025*quiver+.12*miss)))
                .addVector(0,.64-.17*strain+.087*quiver-.15*miss,0).normalize();
        // Keep the steel edge just off the viewer-facing surface rather
        // than burying the flat item through the center of the claw mesh.
        contact=contact.add(shoulder.subtract(contact).normalize().scale(.245));
        Vec3d grip=contact.subtract(blade.scale(.53));
        // A low, outward ready pose bridges the normal held sword and the
        // physical contact. No camera movement is imposed on the player.
        Vec3d neutral=shoulder.add(forward.scale(.27)).add(right.scale(.17*side)).addVector(0,-.55,0);
        double gripBlend=ExecutionerParry.gripBlend(mob.phase(),age);
        double shove=mob.phase()==ExecutionerParry.RECOIL?.30*ExecutionerParry.counterThrust(age):0;
        grip=neutral.add(grip.subtract(neutral).scale(gripBlend)).add(align.scale(shove))
                .subtract(forward.scale(.27*miss)).addVector(0,-.13*miss,0)
                .add(right.scale(side*.10*miss));
        Vec3d ready=forward.scale(.15).add(right.scale(side*.27)).addVector(0,.92,0).normalize();
        blade=blade.scale(gripBlend).add(ready.scale(1-gripBlend)).normalize();

        Minecraft mc=Minecraft.getMinecraft();
        GlStateManager.pushMatrix();
        try {
            RenderHelper.enableStandardItemLighting();
            // The +X,+Y diagonal of the vanilla flat sword is its blade axis.
            // Center the visible edge on the saved point; the hand follows the hilt.
            Vec3d across=new Vec3d(0,1,0).crossProduct(blade).normalize();
            Vec3d nx=blade.add(across).normalize(), ny=blade.subtract(across).normalize();
            GlStateManager.pushMatrix();
            try{
                move(grip.add(renderOffset).add(blade.scale(.29)));
                basis(nx,ny,nx.crossProduct(ny));
                GlStateManager.scale(.91,.91,.91);
                mc.getRenderItem().renderItem(stack,player,TransformType.NONE,side<0);
            }finally{GlStateManager.popMatrix();}
            skinArm(mc,player,shoulder.add(renderOffset),grip.add(renderOffset),side,forward);
            if(player.getHeldItemOffhand().isEmpty()){
                Vec3d other=shoulder.subtract(right.scale(side*.58));
                Vec3d normal=other.add(forward.scale(.09)).addVector(0,-.66,0);
                Vec3d support=grip.subtract(blade.scale(.105)).subtract(right.scale(side*.10)).addVector(0,-.055,0);
                double joining=mob.phase()==ExecutionerParry.HOLD?ExecutionerParry.flow((age-.55)/3.2)
                        :1-ExecutionerParry.flow((age-1.0)/7.0);
                skinArm(mc,player,other.add(renderOffset),normal.add(support.subtract(normal).scale(joining)).add(renderOffset),-side,forward);
            }
        } finally {GlStateManager.popMatrix();}
    }

    private static void skinArm(Minecraft mc,AbstractClientPlayer p,Vec3d shoulder,Vec3d grip,int side,Vec3d forward) {
        Vec3d down=grip.subtract(shoulder);
        double measured=down.lengthVector();
        if(measured<.08)return;
        Vec3d upAxis=down.normalize(), x=upAxis.crossProduct(forward).normalize();
        if(x.lengthSquared()<.01)x=upAxis.crossProduct(new Vec3d(1,0,0)).normalize();
        ModelPlayer m="slim".equals(p.getSkinType())?SLIM:CLASSIC;
        ModelRenderer arm=side>0?m.bipedRightArm:m.bipedLeftArm;
        ModelRenderer sleeve=side>0?m.bipedRightArmwear:m.bipedLeftArmwear;
        mc.getTextureManager().bindTexture(p.getLocationSkin());
        GlStateManager.pushMatrix();
        try{
            move(shoulder);
            basis(x,upAxis,x.crossProduct(upAxis));
            GlStateManager.scale(1,measured/.75,1);
            GlStateManager.translate(0,.125,0);
            arm.setRotationPoint(0,0,0);arm.render(.0625F);
            if(p.isWearing(side>0?net.minecraft.entity.player.EnumPlayerModelParts.RIGHT_SLEEVE:net.minecraft.entity.player.EnumPlayerModelParts.LEFT_SLEEVE)){
                sleeve.setRotationPoint(0,0,0);sleeve.render(.0625F);
            }
        }finally{GlStateManager.popMatrix();}
    }

    private static Vec3d loc(Entity e,float p){
        return new Vec3d(e.lastTickPosX+(e.posX-e.lastTickPosX)*p,
                e.lastTickPosY+(e.posY-e.lastTickPosY)*p,e.lastTickPosZ+(e.posZ-e.lastTickPosZ)*p);
    }
    private static void move(Vec3d v){GlStateManager.translate(v.x,v.y,v.z);}
    private static void basis(Vec3d x,Vec3d y,Vec3d z){
        BASIS.clear();
        BASIS.put((float)x.x).put((float)x.y).put((float)x.z).put(0);
        BASIS.put((float)y.x).put((float)y.y).put((float)y.z).put(0);
        BASIS.put((float)z.x).put((float)z.y).put((float)z.z).put(0);
        BASIS.put(0).put(0).put(0).put(1).flip();
        GlStateManager.multMatrix(BASIS);
    }

    static final class HeldLayer extends LayerHeldItem {
        private final RenderPlayer playerRenderer;
        HeldLayer(RenderPlayer renderer){super(renderer);playerRenderer=renderer;}
        @Override public void doRenderLayer(EntityLivingBase e,float step,float speed,float partial,float age,float yaw,float pitch,float scale){
            if(!active(e)){super.doRenderLayer(e,step,speed,partial,age,yaw,pitch,scale);return;}
            ItemStack off=e.getHeldItemOffhand();
            if(off.isEmpty())return;
            EnumHandSide side=e.getPrimaryHand().opposite();
            boolean left=side==EnumHandSide.LEFT;
            GlStateManager.pushMatrix();
            try {
                if(e.isSneaking())GlStateManager.translate(0,.2,0);
                playerRenderer.getMainModel().postRenderArm(.0625F,side);
                GlStateManager.rotate(-90,1,0,0);GlStateManager.rotate(180,0,1,0);
                GlStateManager.translate((left?-1:1)/16F,.125F,-.625F);
                Minecraft.getMinecraft().getItemRenderer().renderItemSide(e,off,left?TransformType.THIRD_PERSON_LEFT_HAND:TransformType.THIRD_PERSON_RIGHT_HAND,left);
            }finally{GlStateManager.popMatrix();}
        }
    }
}
