package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.VoidGuardianFx;
import studio.osx2.necrocraft.VoidGuardianFx.Burst;

@Mod.EventBusSubscriber(value=Side.CLIENT,modid=NecroCraft.ID)
public final class GuardianParticleClient {
    private static final TextureAtlasSprite[] ART=new TextureAtlasSprite[VoidGuardianFx.STYLES];
    private static final float[] SCALE={.43f,.64f,.43f,.58f,1.25f,.76f,.63f,.50f,.60f,.80f,.58f,.78f,4.1f,5.75f,14f,2.2f,1.9f,4.2f,3.8f,9f,8f,8f,1.3f,11.5f,3.3f,1.75f,1.8f,1.9f,1.35f,1.65f};
    private static final int[] LIFE={9,13,9,15,20,16,14,13,15,10,14,15,12,16,6,9,16,13,12,17,6,6,12,6,3,14,5,3,7,13};
    private static final float[] SPEED={.018f,.06f,.022f,.16f,.035f,.15f,.12f,.050f,.060f,.007f,.028f,.16f,.003f,.015f,0f,.004f,.055f,.005f,.025f,.040f,0f,0f,.125f,0f,0f,.135f,0f,0f,0f,.19f};
    private static final float[] LIFT={.001f,.024f,.012f,.070f,.024f,.025f,.045f,.021f,.02f,0,.002f,.055f,0,.015f,0,0,.031f,0,.015f,.014f,0f,0f,.064f,0f,0f,.06f,0f,0f,0f,.07f};
    private static final float[] FADE={.86f,.95f,.84f,.96f,.62f,.96f,.90f,.92f,.91f,.86f,.80f,.95f,.95f,.88f,1f,.97f,.96f,.86f,.98f,.90f,.95f,.97f,.92f,.86f,1f,.95f,.92f,1f,.92f,.96f};

    private GuardianParticleClient(){}

    @SubscribeEvent public static void atlas(TextureStitchEvent.Pre event){
        for(int i=0;i<ART.length;i++)
            ART[i]=event.getMap().registerSprite(new ResourceLocation(NecroCraft.ID,"particle/void_guardian_"+i));
        VoidGuardianFx.renderer(frame->{
            int dimension=frame.dimension;
            Minecraft mc=Minecraft.getMinecraft();
            mc.addScheduledTask(()->{
                if(mc.world==null || mc.effectRenderer==null || mc.world.provider.getDimension()!=dimension)return;
                int budget=mc.gameSettings.particleSetting==2 ? 80:mc.gameSettings.particleSetting==1 ? 145:250;
                for(Burst b:frame.bursts){
                    if(mc.getRenderViewEntity()==null||mc.getRenderViewEntity().getDistanceSq(b.x,b.y,b.z)>72*72)continue;
                    int count=mc.gameSettings.particleSetting==0?b.count:Math.max(1,(b.count+1)/2);
                    if(budget<=0)break;
                    TextureAtlasSprite sprite=ART[b.style];
                    if(sprite==null)continue;
                    for(int i=0;i<count && budget>0;i++,budget--)
                        mc.effectRenderer.addEffect(new Fleck(mc.world,b,sprite));
                }
            });
        });
    }

    private static final class Fleck extends Particle {
        private final int style;
        private final float initial,spin;
        private final TextureAtlasSprite texture;
        Fleck(World world,Burst b,TextureAtlasSprite texture){
            super(world,b.x,b.y,b.z);
            style=b.style;
            this.texture=texture;
            setParticleTexture(texture);
            setRBGColorF(1,1,1);
            canCollide=false;
            motionX=(rand.nextFloat()-.5)*SPEED[style];
            motionZ=(rand.nextFloat()-.5)*SPEED[style];
            motionY=LIFT[style]+(rand.nextFloat()-.36)*SPEED[style];
            double d=b.spread;
            setPosition(b.x+(rand.nextFloat()-.5)*d*2,b.y+(rand.nextFloat()-.5)*d,b.z+(rand.nextFloat()-.5)*d*2);
            prevPosX=posX;prevPosY=posY;prevPosZ=posZ;
            if(style>=12 && !free(style))motionX=motionY=motionZ=0;
            initial=SCALE[style]*(style>=12 && !free(style) ? 1f : .78f+rand.nextFloat()*.42f);
            particleScale=initial;
            particleMaxAge=LIFE[style]+(style>=20&&!free(style)?0:rand.nextInt(4));
            particleAlpha=FADE[style];
            spin=(style==4||style==5||style==6||style==11||style==22||style==25||style==29)?(rand.nextFloat()-.5f)*.23f:0;
        }
        @Override public void renderParticle(BufferBuilder b,Entity view,float t,float rx,float rz,
                float ryz,float rxy,float rxz){
            if(style!=12 && style!=17 && style!=20){super.renderParticle(b,view,t,rx,rz,ryz,rxy,rxz);return;}
            float x=(float)(prevPosX+(posX-prevPosX)*t-interpPosX);
            float y=(float)(prevPosY+(posY-prevPosY)*t-interpPosY)+.018f;
            float z=(float)(prevPosZ+(posZ-prevPosZ)*t-interpPosZ);
            float s=.10f*particleScale, u0=texture.getMinU(),u1=texture.getMaxU(),v0=texture.getMinV(),v1=texture.getMaxV();
            floorVertex(b,x+s,y,z-s,u1,v0);floorVertex(b,x-s,y,z-s,u0,v0);
            floorVertex(b,x-s,y,z+s,u0,v1);floorVertex(b,x+s,y,z+s,u1,v1);
        }
        private void floorVertex(BufferBuilder b,double x,double y,double z,float u,float v){
            b.pos(x,y,z).tex(u,v).color(1f,1f,1f,particleAlpha).lightmap(240,240).endVertex();
        }
        private static boolean free(int type){return type==16||type==22||type==25||type==29;}
        @Override public int getFXLayer(){return 1;}
        @Override public int getBrightnessForRender(float partialTicks){return 15728880;}
        @Override public void onUpdate(){
            prevPosX=posX;prevPosY=posY;prevPosZ=posZ;
            if(++particleAge>=particleMaxAge){setExpired();return;}
            move(motionX,motionY,motionZ);
            if(style==3||style==5||style==6||style==11||style==22||style==25||style==29)motionY-=.009;
            motionX*=.92;motionZ*=.92;motionY*=.94;
            prevParticleAngle=particleAngle;particleAngle+=spin;
            float age=particleAge/(float)particleMaxAge;
            particleAlpha=FADE[style]*Math.min(1,(1-age)*2.1f);
            particleScale=initial*(style>=12 && !free(style)?1f : style==4?.8f+age*.95f : 1-age*.31f);
        }
    }
}
