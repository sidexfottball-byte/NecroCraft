package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.GreySpiderImpact.Style;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class GreySpiderImpactClient {
    private static final int LIMIT=108;
    private static final int[][] FACES={{0,1,3,2},{6,7,5,4},{0,2,6,4},{5,7,3,1},{4,5,1,0},{2,3,7,6}};
    private static final int[] SHADE={200,164,188,171,132,238};
    private static final double GRAVITY=.052;
    private static final List<Fragment> fragments=new ArrayList<>(LIMIT);
    private static final float[] corners=new float[24];
    private static World scene;
    private static int clock;

    private GreySpiderImpactClient() {}

    public static void receive(INetHandler connection,int dimension,Style style,Vec3d at,float yaw,int state,int seed) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()-> {
            if (mc.getConnection()!=connection || mc.world==null || mc.world.provider.getDimension()!=dimension) return;
            resetIfChanged(mc.world);
            if (mc.player==null || mc.player.getDistanceSq(at.x,at.y,at.z)>40*40) return;
            spawn(mc,style,at,yaw,state,seed);
        });
    }

    private static void resetIfChanged(World world) {
        if (scene==world) return;
        fragments.clear();
        clock=0;
        scene=world;
    }

    private static void spawn(Minecraft mc,Style style,Vec3d at,float yaw,int state,int seed) {
        boolean silk=style==Style.HOOK_HIT || style==Style.HOOK_WALL;
        boolean sparks=style==Style.SHIELD_BLOCK;
        IBlockState material=silk?Blocks.QUARTZ_BLOCK.getDefaultState():sparks?Blocks.IRON_BLOCK.getDefaultState():Block.getStateById(state);
        TextureAtlasSprite sprite=mc.getBlockRendererDispatcher().getBlockModelShapes().getTexture(material);
        Random random=new Random(seed);
        int graphics=mc.gameSettings.particleSetting;
        int count, life;
        double strength, scale, arc, ring;
        switch (style) {
            case HAMMER: count=12;life=22;strength=.35;scale=.36;arc=Math.PI;ring=1.75;break;
            case DRILL_ERUPT: count=10;life=20;strength=.32;scale=.25;arc=Math.PI;ring=1.58;break;
            case BOULDER_SLAM: count=8;life=18;strength=.29;scale=.25;arc=1.6;ring=1.37;break;
            case BOULDER_RAM: count=8;life=16;strength=.34;scale=.22;arc=.69;ring=0;break;
            case SHIELD_BASH: count=7;life=17;strength=.27;scale=.17;arc=1.12;ring=.95;break;
            case SHIELD_CLAW: count=5;life=14;strength=.22;scale=.12;arc=1.45;ring=0;break;
            case DRILL_CLAW: count=7;life=16;strength=.22;scale=.13;arc=1.13;ring=0;break;
            case DRILL_TRAIL: count=2;life=12;strength=.08;scale=.11;arc=Math.PI;ring=0;break;
            case SHIELD_BLOCK: count=6;life=11;strength=.22;scale=.08;arc=1.45;ring=0;break;
            case HOOK_HIT: count=6;life=14;strength=.16;scale=.105;arc=Math.PI;ring=0;break;
            case HOOK_WALL: count=5;life=13;strength=.16;scale=.09;arc=1.70;ring=0;break;
            default: count=4;life=13;strength=.19;scale=.11;arc=1.05;ring=0;break;
        }
        count=Math.max(1,count>>graphics);
        for (int i=0;i<count && fragments.size()<LIMIT;i++) {
            double angle=yaw+(random.nextDouble()*2-1)*arc;
            double power=strength*(.45+random.nextDouble()*.55);
            double upward=style==Style.HAMMER?.32+random.nextDouble()*.23
                    :style==Style.DRILL_ERUPT?.29+random.nextDouble()*.26:strength*.65+random.nextDouble()*.19;
            double jitter=random.nextDouble()*.23;
            float size=(float)(scale*(.52+random.nextDouble()*.65));
            int red=sparks?255:silk?224:255,green=sparks?194:silk?231:255,blue=sparks?107:silk?239:255;
            fragments.add(new Fragment(sprite,at.x+Math.cos(angle)*jitter,at.y+.07+size*.5,at.z+Math.sin(angle)*jitter,
                    Math.cos(angle)*power,upward,Math.sin(angle)*power,size,random.nextFloat()*6.28F,clock,life,
                    red,green,blue,false,0));
        }
        if (ring>0 && graphics<2) addDustRing(mc.world,at,style,yaw,ring,sprite,life-6,graphics==0?12:6);
    }

    private static void addDustRing(World world,Vec3d at,Style style,float forward,double range,TextureAtlasSprite sprite,int life,int count) {
        double arc=style==Style.BOULDER_SLAM?1.8:style==Style.SHIELD_BASH?1.0:Math.PI;
        for (int i=0;i<count && fragments.size()<LIMIT;i++) {
            double angle=forward+arc*(2.0*i/count-1);
            double dx=Math.cos(angle),dz=Math.sin(angle);
            Vec3d start=at.addVector(dx*.28,.032,dz*.28);
            Vec3d end=at.addVector(dx*range,.065,dz*range);
            if (world.rayTraceBlocks(start,end,false,true,false)!=null) continue;
            fragments.add(new Fragment(sprite,start.x,start.y+.018,start.z,dx*(range-.28)/life,0,
                    dz*(range-.28)/life,.22F,(float)angle,clock,life,178,171,160,true,.32F));
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        resetIfChanged(mc.world);
        if (mc.world==null || mc.isGamePaused()) return;
        clock++;
        for (Iterator<Fragment> it=fragments.iterator();it.hasNext();) {
            Fragment piece=it.next();
            if (clock-piece.start>=piece.life) it.remove();
            else piece.update(mc.world,clock-piece.start);
        }
    }

    @SubscribeEvent public static void draw(RenderWorldLastEvent event) {
        Minecraft mc=Minecraft.getMinecraft();
        if (scene!=mc.world || fragments.isEmpty()) return;
        Entity view=mc.getRenderViewEntity();
        if (view==null) return;
        float partial=event.getPartialTicks();
        double cx=view.lastTickPosX+(view.posX-view.lastTickPosX)*partial;
        double cy=view.lastTickPosY+(view.posY-view.lastTickPosY)*partial;
        double cz=view.lastTickPosZ+(view.posZ-view.lastTickPosZ)*partial;
        int texture=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            Tessellator tess=Tessellator.getInstance();
            BufferBuilder buffer=tess.getBuffer();
            // Draw the solid chunks before the translucent dust so depth testing stays consistent.
            for (int pass=0;pass<2;pass++) {
                GL11.glDepthMask(pass==0);
                buffer.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_TEX_COLOR);
                for (Fragment fragment:fragments) {
                    if (fragment.flat!=(pass==1)) continue;
                    fragment.render(buffer,cx,cy,cz,clock-fragment.start+partial);
                }
                tess.draw();
            }
        } finally {
            GL11.glPopAttrib();
            net.minecraft.client.renderer.GlStateManager.bindTexture(texture);
        }
    }

    private static final class Fragment {
        final double x,y,z,vx,vy,vz;
        final float size,rotation,spread,u,v,u2,v2;
        final int start,life,red,green,blue;
        final boolean flat;
        double stop=-1;

        Fragment(TextureAtlasSprite sprite,double x,double y,double z,double vx,double vy,double vz,float size,
                 float rotation,int start,int life,int red,int green,int blue,boolean flat,float spread) {
            this.x=x;this.y=y;this.z=z;this.vx=vx;this.vy=vy;this.vz=vz;
            this.size=size;this.rotation=rotation;this.start=start;this.life=life;
            this.red=red;this.green=green;this.blue=blue;this.flat=flat;this.spread=spread;
            double tile=3+(Math.abs(rotation)*2)%7;
            u=sprite.getInterpolatedU(tile);u2=sprite.getInterpolatedU(tile+5);
            v=sprite.getInterpolatedV(tile);v2=sprite.getInterpolatedV(tile+5);
        }

        private double height(double t) {return y+vy*t-.5*GRAVITY*t*t;}

        void update(World world,int age) {
            if (flat || stop>=0 || age<2) return;
            double tx=x+vx*age,tz=z+vz*age,ty=height(age);
            if (ty<=y) {stop=Math.max(1,2*vy/GRAVITY);return;}
            BlockPos cell=new BlockPos(tx,ty,tz);
            if (!world.isBlockLoaded(cell,false) || world.getBlockState(cell).isOpaqueCube()) stop=age-1;
        }

        void render(BufferBuilder b,double cx,double cy,double cz,float age) {
            double agePosition=stop<0?age:Math.min(age,stop);
            double px=x+vx*agePosition-cx,pz=z+vz*agePosition-cz;
            double py=(flat?y:height(agePosition))-cy;
            int alpha=(int)((flat?152:255)*Math.max(0,Math.min(1,(life-age)/(flat?life:5))));
            if (alpha==0) return;
            float half=(size+spread*age/life)*.5F;
            float angle=rotation+(flat?0:.19F*(float)agePosition);
            float cos=(float)Math.cos(angle),sin=(float)Math.sin(angle);
            if (flat) {
                for (int i=0;i<4;i++) {
                    float lx=i==0 || i==3?-half:half,lz=i<2?-half:half;
                    b.pos(px+lx*cos-lz*sin,py,pz+lx*sin+lz*cos).tex(i==0 || i==3?u:u2,i<2?v:v2)
                            .color(red,green,blue,alpha).endVertex();
                }
                return;
            }
            float tilt=.47F*sin, ct=(float)Math.cos(tilt),st=(float)Math.sin(tilt);
            for (int i=0;i<8;i++) {
                float lx=(i&1)==0?-half:half,ly=(i&2)==0?-half:half,lz=(i&4)==0?-half:half;
                float yy=ly*ct-lz*st,zz=ly*st+lz*ct;
                corners[i*3]=lx*cos-zz*sin;corners[i*3+1]=yy;corners[i*3+2]=lx*sin+zz*cos;
            }
            for (int f=0;f<FACES.length;f++) for (int j=0;j<4;j++) {
                int i=FACES[f][j]*3, brightness=SHADE[f];
                b.pos(px+corners[i],py+corners[i+1],pz+corners[i+2]).tex(j==0 || j==3?u:u2,j<2?v:v2)
                        .color(red*brightness/255,green*brightness/255,blue*brightness/255,alpha).endVertex();
            }
        }
    }
}
