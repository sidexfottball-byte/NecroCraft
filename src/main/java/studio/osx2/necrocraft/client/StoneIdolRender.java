package studio.osx2.necrocraft.client;
import studio.osx2.necrocraft.EntityStoneIdol;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import static net.minecraft.client.renderer.GlStateManager.*;

public final class StoneIdolRender extends RenderLiving<EntityStoneIdol>{
    public static void register(){net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(EntityStoneIdol.class,StoneIdolRender::new);}
    private static final ResourceLocation SKIN=new ResourceLocation("necrocraft","textures/entity/stone_idol.png");
    public StoneIdolRender(RenderManager rm){super(rm,new Rig(),.48f);}
    protected ResourceLocation getEntityTexture(EntityStoneIdol e){return e.role()==1?GUARDIAN:e.role()==2?THROWER:SKIN;}
    private static final ResourceLocation GUARDIAN=new ResourceLocation("necrocraft","textures/entity/stone_idol_guardian.png");
    private static final ResourceLocation THROWER=new ResourceLocation("necrocraft","textures/entity/stone_idol_thrower.png");
    @Override protected void preRenderCallback(EntityStoneIdol e,float partial){
        float s=e.role()==1?1.25F:e.role()==2?.9F:1F;scale(s,s,s);
    }
    private static class Rig extends ModelBase {
        private int grown;
        private ModelRenderer box(int u,int v,int x,int y,int z){
            ModelRenderer b=new ModelRenderer(this,u,v);
            // no two boxes may share a face plane: every wide box is swelled by its own tiny amount
            float g=x>1&&y>1&&z>1?(grown++%12)*.02f:0;
            b.addBox(-x*.5f-g,-y*.5f-g,-z*.5f-g,x,y,z,g);return b;
        }
        final ModelRenderer torso,shoulder,crown,chin,head,block,plate,palm,finger,rock,ember,seal,eye,edge,tip,ray,chip,collar;
        Rig(){
            textureWidth=textureHeight=128;
            torso=box(0,0,15,12,10);shoulder=box(0,25,10,5,12);crown=box(0,43,9,3,9);
            head=box(0,56,8,6,7);chin=box(0,71,10,3,7);block=box(54,0,7,9,8);
            plate=box(54,20,8,3,9);palm=box(54,36,6,4,7);finger=box(54,50,2,3,3);
            rock=box(54,58,4,6,4);chip=box(54,70,2,3,2);collar=box(0,84,7,4,6);
            seal=box(0,98,6,6,1);eye=box(24,98,5,1,1);ember=box(40,98,2,2,2);
            edge=box(54,98,1,6,1);tip=box(62,98,1,3,1);ray=box(70,98,1,1,1);
        }
        static float ease(float a,float b,float t){
            float q=Math.min(1,Math.max(0,(t-a)/(b-a)));return q*q*(3-2*q);
        }
        static void draw(ModelRenderer b,double x,double y,double z){
            pushMatrix();translate(x,y,z);b.render(1);popMatrix();
        }
        static void bright(){OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);}
        static void restore(float x,float y){OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,x,y);}
        public void render(Entity obj,float limb,float amt,float time,float yaw,float pitch,float unit){
            EntityStoneIdol e=(EntityStoneIdol)obj;
            float t=e.visAge()<=0?0:e.visAge()+time-e.ticksExisted;
            float lift=ease(0,17,t)-ease(19,24,t),down=ease(19,24,t)-ease(43,58,t);
            float bob=(float)Math.sin(time*.135)*(.9f-.88f*down);
            float pull=(float)Math.sin(time*1.1)*.52f*(ease(33,39,t)-ease(49,56,t));
            float glow=ease(0,18,t)-ease(24,46,t);
            int move=e.moveKind();
            float clap=move==1?ease(1,11,t)-ease(23,38,t):0;
            float close=move==1?ease(14,18,t)-ease(21,35,t):0;
            float shock=move==1?ease(16,18,t)-ease(18,23,t):0;
            float spread=clap-close;
            float shot=move==2?ease(1,17,t)-ease(22,39,t):0;
            float ram=move==3?ease(1,17,t)-ease(e.stopped()?23:29,51,t):0;
            float recoil=move==2?ease(18,21,t)-ease(21,32,t):0;
            if(move!=0){lift=down=pull=0;glow=Math.max(Math.max(clap,shot),ram);}
            float original=OpenGlHelper.lastBrightnessX,ly=OpenGlHelper.lastBrightnessY;
            float lx=Math.max(original,155+45*glow);restore(lx,ly);
            pushMatrix();scale(unit,unit,unit);
            pushMatrix();
            if(move!=0){
                translate(0,9+shock,2*spread-5*close);rotate(55*ram+12*close-10*spread-16*shot+30*recoil,1,0,0);
                rotate(-34*ram,0,1,0);translate(0,-9,0);
            }
            pushMatrix();translate(0,7+bob-2*lift+4*down+pull,0);rotate(13*down-6*lift,1,0,0);
            draw(torso,0,0,0);draw(chin,0,6.6,0);
            pushMatrix();rotate(yaw*.48f,0,1,0);draw(head,0,-9,0);
            draw(crown,0,-12.4,0);draw(chip,-3,-14,0);
            bright();draw(eye,0,-9,-3.35);restore(lx,ly);popMatrix();
            for(int s=-1;s<=1;s+=2){
                pushMatrix();translate(s*9,-4-lift*2,0);rotate(-s*(14+lift*11),0,0,1);
                draw(shoulder,0,0,0);draw(plate,.6*s,-2.8,-.4);
                if(s<0)draw(rock,-2,-5,.5);else draw(chip,2,-4,-1);
                draw(chip,3*s,2,-3);popMatrix();
            }
            pushMatrix();translate(0,0,-5.15);rotate(45,0,0,1);
            draw(collar,0,0,2.4);
            if(shot>0)for(int j=0;j<4;j++){rotate(90,0,0,1);draw(chip,3+shot*4,0,-1-shot*3);}
            bright();draw(seal,0,0,-.4);
            rotate(90*glow,0,0,1);
            float k=.79f+.51f*glow;scale(k,k,k);
            for(int i=0;i<4;i++){rotate(90,0,0,1);draw(edge,3.35,0,-.85);if(glow>.1f)draw(ember,3.35,3.35,-1);}
            rotate(time*3+glow*130,0,0,1);draw(ember,0,0,-1.25);
            restore(lx,ly);popMatrix();popMatrix();
            for(int s=-1;s<=1;s+=2){
                pushMatrix();translate(s*(11+lift+7*spread-7*close),5+bob-2*lift+4*down-3*spread,3*spread-4*close);
                rotate(-s*(31*spread-3*close),0,1,0);
                rotate(-12-83*clap-27*shot+46*ram-157*lift-22*down+s*pull,1,0,0);
                rotate(-s*(7*(1-clap)+lift*9),0,0,1);
                draw(rock,0,3,0);draw(block,0,9,-.8);draw(plate,0,6,-.8);
                draw(palm,0,13,-1);
                for(int f=-1;f<=1;f++)draw(finger,2.25*f,15,-3);
                bright();draw(tip,s*2,10,-4.65);
                if(glow>.06){pushMatrix();translate(0,8,-4.94);scale(6*glow,.75,.75);ray.render(1);popMatrix();}
                restore(lx,ly);popMatrix();
                pushMatrix();translate(s*4,18-bob+down,0);rotate(s*(31+bob*9),0,0,1);
                draw(rock,0,0,0);popMatrix();
                draw(chip,s*7,15+bob,-1);
            }
            bright();draw(ember,0,16+bob,0);
            popMatrix();
            if(move==1&&t>=10&&t<25){
                // Dark slate converges between the hands, fractures, then falls.
                float fold=ease(11,18,t),breakup=ease(18,25,t);
                for(int l=-2;l<=2;l++){
                    pushMatrix();
                    translate(l*(5.2f-4*fold+5.5f*breakup),5+Math.abs(l)*1.8-3.5*breakup*breakup,-16-5*fold+(l%2)*2);
                    rotate(l*(32+60*fold-115*breakup),0,1,1);
                    scale(1-breakup,1-breakup,1-breakup);
                    draw(plate,0,0,0);
                    if(t>=17&&t<21){bright();draw(ember,0,0,-1.25);restore(lx,ly);}
                    popMatrix();
                }
            }
            if(move==2&&t>=20&&t<40&&!e.stopped()){
                double d=.65+(t-20)*.65;
                pushMatrix();translate(0,8-16*e.rise()*d,-16*d);rotate(45,0,0,1);
                scale(1.05,1.05,2);seal.render(1);
                for(int j=0;j<4;j++){rotate(90,0,0,1);draw(edge,3,0,-.8);draw(ember,3,0,2);}
                draw(ember,0,0,-1);popMatrix();
            }
            if(move==3&&ram>0){
                for(int i=-1;i<=1;i++){pushMatrix();translate(-7,6+i*3,-7);rotate(-26,0,1,0);
                    scale(1,1,ram*(t<19?7:19));ray.render(1);popMatrix();}
            }
            if(move==3&&e.stopped()&&t<37){
                float burst=(t-18)/19f;
                for(int j=0;j<14;j++){
                    pushMatrix();translate(0,9,-14);rotate(j*137,0,0,1);
                    translate(4+burst*(9+j%5),0,0);rotate(t*19,1,0,1);
                    scale(1-burst,1-burst,1-burst);chip.render(1);draw(ember,0,1,1);popMatrix();
                }
            }
            float q=(t-EntityStoneIdol.IMPACT)/EntityStoneIdol.WAVE;
            if(move==0&&q>0&&q<1){
                float r=q*(float)EntityStoneIdol.REACH*16;
                float fade=1-ease(.91f,1,q);
                for(int i=0;i<48;i++){
                    pushMatrix();rotate(7.5f*i,0,1,0);translate(0,23.2,-r);
                    rotate(i%2==0?10:-10,0,0,1);
                    pushMatrix();scale(.14f*r,1.3f*fade,1.35f);ray.render(1);popMatrix();
                    if(i%2==0){
                        rotate(23+(i%7)*7,0,0,1);scale(1,fade,1);
                        draw(tip,0,-1.5,0);
                    }
                    popMatrix();
                }
                for(int i=0;i<32;i++){
                    float a=Math.min(1,q*(1.22f+(i%5)*.11f));
                    if(a>=1)continue;
                    float h=4*a*(1-a)*(5+(i*7%13));
                    pushMatrix();rotate(i*137.51f,0,1,0);translate(0,23-h,-r*(.58+.32*(i%3)/2));
                    rotate(a*285+i*47,1,0,1);
                    restore(Math.max(125,lx),ly);(i%3==0?rock:chip).render(1);
                    bright();draw(ember,0,1.35,-1);popMatrix();
                }
            }
            restore(original,ly);popMatrix();
        }
    }
}
