package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityRailAsp;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.RailAspInput;
import studio.osx2.necrocraft.RailAspPose;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class RailAspQteClient {
    private static final KeyBinding KEY=new KeyBinding("key.necrocraft.asp_grip",KeyConflictContext.IN_GAME,
            Keyboard.KEY_X,"key.categories.necrocraft");
    private static final Minecraft mc=Minecraft.getMinecraft();
    private static RailAspInput.Hud live;
    private static World activeWorld;
    private static Entity activePlayer, previousView;
    private static long syncAt;
    private static int held,oldView,clickAt;
    private static SideView camera;
    private static ClingRender straight,slim;
    private RailAspQteClient(){}

    public static void register(){ClientRegistry.registerKeyBinding(KEY);}

    public static void enqueue(RailAspInput.Hud hud){
        mc.addScheduledTask(()->{
            if(mc.world==null || mc.player==null)return;
            if(hud.mode==0){
                if(live!=null&&live.token==hud.token)clear();
                return;
            }
            if(live==null || live.token!=hud.token){
                clear();activeWorld=mc.world;activePlayer=mc.player;
            }
            live=hud;syncAt=mc.world.getTotalWorldTime();
        });
    }
    private static void clear(){
        live=null;activeWorld=null;activePlayer=null;held=0;
        if(camera!=null){
            if(mc.getRenderViewEntity()==camera)mc.setRenderViewEntity(
                    previousView!=null && previousView.world==mc.world?previousView:mc.player);
            mc.gameSettings.thirdPersonView=oldView;
            camera=null;previousView=null;
        }
    }

    private static EntityRailAsp actor(){
        if(live==null||activeWorld!=mc.world||activePlayer!=mc.player||mc.world==null)return null;
        Entity e=mc.world.getEntityByID(live.entity);
        return e instanceof EntityRailAsp && ((EntityRailAsp)e).giant() && e.isEntityAlive()?(EntityRailAsp)e:null;
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        if(live==null){while(KEY.isPressed()){};return;}
        if(activeWorld!=mc.world || activePlayer!=mc.player || mc.player==null || !mc.player.isEntityAlive()
                || mc.world.getTotalWorldTime()-syncAt>19){clear();return;}
        EntityRailAsp asp=actor();
        if(asp==null){if(camera!=null)clear();return;}
        if(camera!=null && asp.pose()!=EntityRailAsp.EYE_RIDE){clear();return;}
        boolean down=KEY.isKeyDown() && mc.currentScreen==null;
        if(down)held++;else held=0;
        boolean pressed=false;
        while(KEY.isPressed())pressed=true;
        if(mc.currentScreen==null && pressed && held<4)
            RailAspInput.press(live.entity,asp.poseStamp(),live.token,RailAspInput.TAP);
        if(held>=7 && (held-7)%4==0)
            RailAspInput.press(live.entity,asp.poseStamp(),live.token,RailAspInput.HOLD);
        if(live.mode>1 && asp.pose()==EntityRailAsp.EYE_RIDE){
            int side=live.mode==2?-1:1;
            if(camera==null) {
                previousView=mc.getRenderViewEntity();oldView=mc.gameSettings.thirdPersonView;
                mc.gameSettings.thirdPersonView=0;
                camera=new SideView(mc.world,asp,side);
                mc.setRenderViewEntity(camera);
            }
            // The authored side camera owns perspective only for this brief phase.
            mc.gameSettings.thirdPersonView=0;
            // Use the same tracked boss pose for the rider hitbox, blade and drawn avatar.
            Vec3d feet=RailAspPose.renderFrame(asp,1).feet(side);
            if(!mc.world.collidesWithAnyBlock(mc.player.getEntityBoundingBox().offset(
                    feet.x-mc.player.posX,feet.y-mc.player.posY,feet.z-mc.player.posZ).shrink(.006)))
                mc.player.setPosition(feet.x,feet.y,feet.z);
            camera.frame(asp);
        }
    }

    @SubscribeEvent public static void sway(EntityViewRenderEvent.CameraSetup event){
        if(camera==null || event.getEntity()!=camera || mc.getRenderViewEntity()!=camera)return;
        EntityRailAsp asp=actor();
        if(asp==null || asp.pose()!=EntityRailAsp.EYE_RIDE)return;
        double side=RailAspPose.at(asp,asp.poseAge()+event.getRenderPartialTicks()).lateral;
        // World movement and roll run off the skull's exact phase, not a random shake;
        // the GUI overlay is composed afterwards, so the input remains stationary.
        event.setRoll(event.getRoll()+(float)(-side*(asp.eyeRunning()?5.4:8.6)));
        event.setYaw(event.getYaw()+(float)(side*(asp.eyeRunning()?2.3:4.25)));
    }

    @SubscribeEvent public static void move(InputUpdateEvent event){
        if(event.getEntityPlayer()==mc.player && live!=null && actor()!=null) {
            event.getMovementInput().moveForward=event.getMovementInput().moveStrafe=0;
            event.getMovementInput().jump=event.getMovementInput().sneak=false;
            mc.player.motionX=mc.player.motionY=mc.player.motionZ=0;
        }
    }
    @SubscribeEvent public static void hand(RenderHandEvent event){
        if(camera!=null && mc.getRenderViewEntity()==camera)event.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void click(MouseEvent event){
        if(mc.player==null || mc.world==null || mc.currentScreen!=null || !event.isButtonstate() || event.getButton()!=0)return;
        if(live!=null && actor()!=null){event.setCanceled(true);return;}
        if(mc.player.ticksExisted-clickAt<3 && mc.player.ticksExisted>=clickAt)return;
        EntityRailAsp found=null;
        int kind=-1;
        double best=1.04;
        for(EntityRailAsp e:mc.world.getEntitiesWithinAABB(EntityRailAsp.class,mc.player.getEntityBoundingBox().grow(7))){
            if(!e.giant() || !e.isEntityAlive())continue;
            if(e.pose()==EntityRailAsp.COIL_HOLD && e.carrier(0)>=0 && e.carrier(0)!=mc.player.getEntityId()){
                double miss=aim(e.gripMark().addVector(0,.64,0),4.3);
                if(miss<best){best=miss;found=e;kind=RailAspInput.RESCUE;}
            } else if((e.pose()==EntityRailAsp.DAZED && e.poseAge()>=8 || e.pose()==EntityRailAsp.EYE_RIDE
                    && e.poseAge()<=RailAspPose.JOIN_LIMIT)
                    && mc.player.getHeldItemMainhand().getItem() instanceof ItemSword){
                for(int s:new int[]{-1,1}){
                    if(e.carrier(s)>=0 || (e.eyeScars()&(s<0?1:2))!=0)continue;
                    double miss=aim(RailAspPose.eye(e,s,e.poseAge()),4.55);
                    if(miss<best){best=miss;found=e;kind=s<0?RailAspInput.LEFT:RailAspInput.RIGHT;}
                }
            }
        }
        if(found!=null){
            clickAt=mc.player.ticksExisted;
            RailAspInput.press(found.getEntityId(),found.poseStamp(),0,kind);
            event.setCanceled(true);
        }
    }
    private static double aim(Vec3d v,double limit){
        Vec3d eye=mc.player.getPositionEyes(1),dir=mc.player.getLookVec(),rel=v.subtract(eye);
        if(rel.lengthSquared()>limit*limit || rel.dotProduct(dir)<.15)return Double.POSITIVE_INFINITY;
        RayTraceResult ray=mc.world.rayTraceBlocks(eye,v,false,true,false);
        if(ray!=null && ray.hitVec.squareDistanceTo(v)>.06)return Double.POSITIVE_INFINITY;
        return rel.subtract(dir.scale(rel.dotProduct(dir))).lengthVector();
    }

    @SubscribeEvent public static void overlay(RenderGameOverlayEvent.Post event){
        if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL || live==null || mc.world==null)return;
        EntityRailAsp asp=actor();
        if(asp==null)return;
        boolean race=live.mode>1 && asp.eyeRunning();
        ScaledResolution res=event.getResolution();
        int w=res.getScaledWidth(),h=res.getScaledHeight();
        float textScale=res.getScaleFactor()==1?1.46F:1F;
        int x=Math.round(w/(2*textScale)),y=Math.round(h/(2*textScale)+27);
        double left=Math.max(0,live.remaining-Math.max(0,mc.world.getTotalWorldTime()-syncAt)-event.getPartialTicks());
        if(live.mode==1)shade(w,h,.04+.85*RailAspPose.smooth(1-left/live.duration));
        String title=I18n.format("necrocraft.rail_asp."+(live.mode==1?"hud_coil":race?"hud_eye_run":"hud_eye_head"));
        String key=KEY.getKeyCode()==0?I18n.format("necrocraft.rail_asp.hud_unbound"):
                I18n.format("necrocraft.rail_asp.hud_input",KEY.getDisplayName());
        if(live.mode>1&&live.count>=live.target)key=I18n.format("necrocraft.rail_asp.hud_ready");
        else if(live.mode>1&&!race&&live.count>=RailAspPose.EYE_HEAD_TAPS)
            key=I18n.format("necrocraft.rail_asp.hud_keep");
        int hd=mc.fontRenderer.getStringWidth(key)/2+11;
        int b=Math.max(live.mode==1?87:99,hd), accent=live.mode==1?0xfff1b975:race?0xfff7c37b:0xff99ecdd;
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.scale(textScale,textScale,1);
        Gui.drawRect(x-b,y-8,x+b,y+35,0xeb151e28);
        Gui.drawRect(x-b,y-8,x+b,y-6,accent);
        mc.fontRenderer.drawStringWithShadow(title,x-mc.fontRenderer.getStringWidth(title)/2F,y-2,accent);
        mc.fontRenderer.drawStringWithShadow(key,x-mc.fontRenderer.getStringWidth(key)/2F,y+10,0xfffcf4ea);
        int start=x-b+10,span=2*b-20;
        for(int i=0;i<live.target;i++){
            int a=start+i*span/live.target, d=start+(i+1)*span/live.target-3;
            int filled=live.mode>1&&i<RailAspPose.EYE_HEAD_TAPS?0xff99ecdd:accent;
            Gui.drawRect(a,y+23,d,y+28,i<live.count?filled:0xff41505f);
            if(live.mode>1&&i==RailAspPose.EYE_HEAD_TAPS)
                Gui.drawRect(a-3,y+21,a-2,y+30,0xffa4b9c9);
        }
        Gui.drawRect(start,y+31,start+(int)(span*left/Math.max(1,live.duration)),y+32,0xc0e2e8ef);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }

    private static void shade(int w,int h,double opacity){
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT|GL11.GL_DEPTH_BUFFER_BIT);
        try{
            GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_DEPTH_TEST);GL11.glDepthMask(false);
            Tessellator t=Tessellator.getInstance();BufferBuilder b=t.getBuffer();
            for(int ring=0;ring<2;ring++){
                double r1=ring==0?.23:.53,r2=ring==0?.53:.84;
                int a1=ring==0?0:(int)(opacity*124),a2=ring==0?(int)(opacity*124):(int)(opacity*255);
                b.begin(GL11.GL_TRIANGLE_STRIP,DefaultVertexFormats.POSITION_COLOR);
                for(int i=0;i<=72;i++){
                    double a=i*Math.PI/36,c=Math.cos(a)*w,s=Math.sin(a)*h;
                    b.pos(w*.5+c*r2,h*.5+s*r2,0).color(4,5,12,a2).endVertex();
                    b.pos(w*.5+c*r1,h*.5+s*r1,0).color(4,5,12,a1).endVertex();
                }
                t.draw();
            }
        }finally{GL11.glPopAttrib();}
    }

    @SubscribeEvent(priority=EventPriority.HIGH) public static void hanging(RenderPlayerEvent.Pre event){
        if(event.getRenderer() instanceof ClingRender || !(event.getEntityPlayer() instanceof AbstractClientPlayer)
                || mc.world==null)return;
        AbstractClientPlayer player=(AbstractClientPlayer)event.getEntityPlayer();
        for(EntityRailAsp asp:mc.world.getEntitiesWithinAABB(EntityRailAsp.class,player.getEntityBoundingBox().grow(10))){
            if(asp.pose()!=EntityRailAsp.EYE_RIDE)continue;
            int side=boundEye(asp,player);
            if(side==0)continue;
            event.setCanceled(true);
            // The boss renderer handles the local rider explicitly. Vanilla suppresses the self model
            // when its render view is a different entity; keep remote riders in the normal render pass.
            if(player.isUser())return;
            drawGrip(asp,player,side,event.getX(),event.getY(),event.getZ(),event.getPartialRenderTick());
            return;
        }
    }

    private static int boundEye(EntityRailAsp asp,AbstractClientPlayer p){
        return asp.carrier(-1)==p.getEntityId()?-1:asp.carrier(1)==p.getEntityId()?1:0;
    }

    static void renderLocalGrip(EntityRailAsp asp,double x,double y,double z,float pt){
        if(mc.player==null || camera==null || mc.getRenderViewEntity()!=camera)return;
        int side=boundEye(asp,mc.player);
        if(side==0)return;
        Vec3d a=interpolate(asp,pt),p=interpolate(mc.player,pt), off=p.subtract(a);
        drawGrip(asp,mc.player,side,x+off.x,y+off.y,z+off.z,pt);
    }

    private static Vec3d interpolate(Entity p,float pt){
        return new Vec3d(p.lastTickPosX+(p.posX-p.lastTickPosX)*pt,p.lastTickPosY+(p.posY-p.lastTickPosY)*pt,
                p.lastTickPosZ+(p.posZ-p.lastTickPosZ)*pt);
    }
    private static void drawGrip(EntityRailAsp asp,AbstractClientPlayer player,int side,double x,double y,double z,float pt){
        RailAspPose.Frame frame=RailAspPose.renderFrame(asp,pt);
        RailAspPose.Rider rider=frame.rider(side);
        Vec3d offset=rider.grip.subtract(interpolate(player,pt));
        ClingRender render;
        if("slim".equals(player.getSkinType())) {
            if(slim==null)slim=new ClingRender(mc.getRenderManager(),true);
            render=slim;
        }else{
            if(straight==null)straight=new ClingRender(mc.getRenderManager(),false);
            render=straight;
        }
        render.grip(player,x+offset.x,y+offset.y,z+offset.z,rider,
                (float)frame.shape.lateral,(float)asp.eyeBank(),pt);
    }

    private static float yaw(Vec3d v){return (float)Math.toDegrees(Math.atan2(-v.x,v.z));}
    private static final class ClingRender extends RenderPlayer {
        RailAspPose.Rider rider;
        ClingRender(RenderManager manager,boolean small){
            super(manager,small);
            mainModel=new ClingModel(small);
            layerRenderers.removeIf(LayerHeldItem.class::isInstance);
            shadowSize=.18F;
        }
        void grip(AbstractClientPlayer p,double x,double y,double z,RailAspPose.Rider rider,float side,float bank,float pt){
            Entity camera=renderManager.renderViewEntity;
            this.rider=rider;
            ClingModel pose=(ClingModel)mainModel;
            pose.wrench=side;pose.bank=bank;
            try {
                if(p.isUser())renderManager.renderViewEntity=p;
                super.doRender(p,x,y,z,rider.heading,pt);
            } finally {renderManager.renderViewEntity=camera;}
        }
        @Override protected void applyRotations(AbstractClientPlayer e,float age,float ignored,float partial){
            super.applyRotations(e,age,rider.heading,partial);
            // Translate the fixed animated palms to the hilt and pivot the remaining body about them.
            net.minecraft.client.renderer.GlStateManager.rotate(rider.roll,0,0,1);
            net.minecraft.client.renderer.GlStateManager.rotate(rider.pitch,1,0,0);
            net.minecraft.client.renderer.GlStateManager.translate(0,-rider.lift,-RailAspPose.GRIP_DEPTH);
            net.minecraft.client.renderer.GlStateManager.scale(1,rider.lift/RailAspPose.GRIP_HEIGHT,1);
        }
    }
    private static final class ClingModel extends ModelPlayer {
        float wrench,bank;
        ClingModel(boolean slim){super(0F,slim);}
        @Override public void setRotationAngles(float walk,float swing,float age,float y,float p,float scale,Entity e){
            super.setRotationAngles(0,0,age,0,0,scale,e);
            bipedHead.rotateAngleX=-.19F;
            bipedHead.rotateAngleY=0;
            bipedRightArm.rotateAngleX=-2.96F;bipedLeftArm.rotateAngleX=-2.95F;
            bipedRightArm.rotateAngleZ=.31F;bipedLeftArm.rotateAngleZ=-.31F;
            bipedRightLeg.rotateAngleX=.25F+(float)Math.sin(age*.42)*.34F-bank*.31F;
            bipedLeftLeg.rotateAngleX=-.23F-(float)Math.sin(age*.42)*.35F-bank*.35F;
            bipedRightLeg.rotateAngleZ=.10F+wrench*.30F-bank*.26F;
            bipedLeftLeg.rotateAngleZ=-.10F+wrench*.28F-bank*.30F;
            ModelBase.copyModelAngles(bipedHead,bipedHeadwear);
            ModelBase.copyModelAngles(bipedRightArm,bipedRightArmwear);
            ModelBase.copyModelAngles(bipedLeftArm,bipedLeftArmwear);
            ModelBase.copyModelAngles(bipedRightLeg,bipedRightLegwear);
            ModelBase.copyModelAngles(bipedLeftLeg,bipedLeftLegwear);
        }
    }

    private static final class SideView extends Entity {
        final Vec3d stationOffset, slide;
        final int shoulder;
        SideView(World w,EntityRailAsp e,int side){
            super(w);
            shoulder=side;
            Vec3d a=offset(e,side),b=offset(e,-side);
            Vec3d c=focus(e);
            stationOffset=safe(c,a).lengthVector()>safe(c,b).lengthVector()-.16?a:b;
            slide=new Vec3d(stationOffset.z,0,-stationOffset.x).normalize();
            Vec3d at=c.add(safe(c,stationOffset));
            setPosition(at.x,at.y,at.z);
            look(c);
            prev();
        }
        private static Vec3d offset(EntityRailAsp e,int side){
            return RailAspPose.world(Vec3d.ZERO,e.attackYaw(),new Vec3d(side*5.45,3.10,-8.70));
        }
        private Vec3d focus(EntityRailAsp e){
            Vec3d c=e.getPositionVector();
            RailAspPose.Frame shape=RailAspPose.renderFrame(e,1);
            Vec3d hand=shape.hands(shoulder);
            return new Vec3d(c.x*.56+hand.x*.44,c.y+2.35+(hand.y-c.y-2.25)*.51,c.z*.56+hand.z*.44);
        }
        private double room(Vec3d from,Vec3d to,double length){
            RayTraceResult ray=world.rayTraceBlocks(from,to,false,true,false);
            return ray==null?length:Math.max(.12,from.distanceTo(ray.hitVec)-.43);
        }
        private Vec3d safe(Vec3d from,Vec3d want){
            double length=want.lengthVector();
            if(length<.01)return want;
            Vec3d end=from.add(want);
            Vec3d across=new Vec3d(want.z,0,-want.x).normalize().scale(.24);
            double d=room(from,end,length);
            d=Math.min(d,room(from.add(across),end.add(across),length));
            d=Math.min(d,room(from.subtract(across),end.subtract(across),length));
            d=Math.min(d,room(from.addVector(0,.22,0),end.addVector(0,.22,0),length));
            d=Math.min(d,room(from.addVector(0,-.22,0),end.addVector(0,-.22,0),length));
            return want.scale(d/length);
        }
        void frame(EntityRailAsp e){
            prev();
            Vec3d focus=focus(e);
            double sway=RailAspPose.at(e,e.poseAge()).lateral;
            Vec3d offset=stationOffset.add(slide.scale(.87*sway));
            if(e.eyeRunning()){
                // Keep the side of the hall as the reference instead of turning 180 degrees
                // with every swerve. Look just ahead of the visible hilt, above carriage roofs.
                offset=offset.addVector(e.eyeVX()*.35,1.9,e.eyeVZ()*.35);
                Vec3d proposed=focus.add(offset);
                double cx=studio.osx2.necrocraft.RailAspStation.centre(e.posX);
                offset=new Vec3d(MathHelper.clamp(proposed.x,cx-15.15,cx+15.15),proposed.y,
                        MathHelper.clamp(proposed.z,59.18,108.76)).subtract(focus);
            }
            Vec3d at=focus.add(safe(focus,offset));
            Vec3d softened=getPositionVector().add(at.subtract(getPositionVector()).scale(e.eyeRunning()?.62:.46));
            Vec3d next=focus.add(safe(focus,softened.subtract(focus)));
            setPosition(next.x,next.y,next.z);
            look(focus.add(slide.scale(-.21*sway)).addVector(e.eyeVX()*.32,0,e.eyeVZ()*.32));
        }
        private void prev(){
            prevPosX=lastTickPosX=posX;prevPosY=lastTickPosY=posY;prevPosZ=lastTickPosZ=posZ;
            prevRotationYaw=rotationYaw;prevRotationPitch=rotationPitch;
        }
        private void look(Vec3d to){
            Vec3d d=to.subtract(getPositionVector());
            float a=yaw(d);
            rotationYaw+=MathHelper.wrapDegrees(a-rotationYaw);
            rotationPitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z)));
        }
        @Override public float getEyeHeight(){return 0;}
        @Override protected void entityInit(){}
        @Override protected void readEntityFromNBT(NBTTagCompound nbt){}
        @Override protected void writeEntityToNBT(NBTTagCompound nbt){}
    }
    static boolean trackingConflict() { return live != null && mc.world != null && actor() != null; }
}
