package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityStoneWatcher;

/** Untextured stone runes and telegraphs. The server owns the attack center, heading and strike ticks. */
final class WatcherVisual {
    private static final double TAU = Math.PI * 2;
    private static final int MINT = 0x7EF9D6, PALE = 0xDCFDF3, BRONZE = 0xB67A50,
            BRASS = 0xFFCE76, AMBER = 0xFFAD58, SCARLET = 0xFF5058, RED = 0xD82940,
            BONE = 0xFFF0C8, SLATE = 0x566976, DARK = 0x293740;

    private WatcherVisual() {}

    static void draw(EntityStoneWatcher boss, double x, double y, double z, float partial) {
        int pose = boss.pose();
        if (pose == EntityStoneWatcher.IDLE || pose == EntityStoneWatcher.HUNT
                || boss.isInvisible() || boss.deathTime > 0) return;
        if (!boss.inArenaFight() && pose != EntityStoneWatcher.SWEEP && pose != EntityStoneWatcher.QUAKE) return;
        double age = boss.poseSeconds(partial) * 20.0;
        double heading = Math.toRadians(boss.prevRotationYaw
                + MathHelper.wrapDegrees(boss.rotationYaw - boss.prevRotationYaw) * partial);
        double pulseTime = boss.ticksExisted + partial;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x,y,z);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder b = tess.getBuffer();
            b.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
            switch (pose) {
                case EntityStoneWatcher.COUNT: counting(b,heading,age,boss.countBeat()); break;
                case EntityStoneWatcher.EXPOSE: exposed(b,heading,age); break;
                case EntityStoneWatcher.WARN: warning(b,heading,age); break;
                case EntityStoneWatcher.WATCH: watch(b,heading,age,pulseTime); break;
                case EntityStoneWatcher.RETURN:
                    ring(b,.92,1.08,.065,-age*.12,TAU,24,MINT,.72*(1-clamp(age/17.0)));
                    break;
                case EntityStoneWatcher.BREAK: fracture(b,age); break;
                case EntityStoneWatcher.SWEEP:
                    sweep(b,Math.toRadians(boss.attackYaw()),age); break;
                case EntityStoneWatcher.QUAKE: quake(b,age); break;
                default: break;
            }
            tess.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        WatcherTrapVisual.draw(boss,x,y,z,partial);
    }

    private static void counting(BufferBuilder b,double yaw,double age,int beat) {
        double spin = age*.052;
        ring(b,1.10,1.19,.052,-spin,TAU,36,BRONZE,.55);
        for (int i=0;i<3;i++) {
            double a=spin+i*TAU/3;
            ring(b,1.33,1.46,.076,a,1.29,11,i<beat?MINT:BRONZE,i<beat?.82:.31);
            ring(b,1.50,1.55,.058,a+.25,.79,7,i<beat?PALE:BRONZE,i<beat?.72:.24);
        }
        // Three broad engraved lozenges rise at the back, lit one at a time (shape-readable, not only color).
        for (int i=0;i<3;i++) {
            double side=(i-1)*.43;
            boolean fill = i < beat;
            Vec3d center = local(yaw,side,2.52 + .055*Math.sin(age*.12+i),-.95);
            diamond(b,center,right(yaw).scale(.136),new Vec3d(0,.222,0),fill?MINT:BRONZE,
                    fill?.96:.44,fill);
        }
    }

    private static void exposed(BufferBuilder b,double yaw,double age) {
        double flare = .72+.26*Math.sin(age*.33);
        ring(b,.91,1.20,.071,0,TAU,35,MINT,.86*flare);
        ring(b,1.23,1.26,.072,0,TAU,35,PALE,.75);
        Vec3d center = local(yaw,0,1.66,-.83);
        Vec3d side = right(yaw), up=new Vec3d(0,1,0);
        diamond(b,center,side.scale(.35),up.scale(.44),MINT,.92*flare,false);
        diamond(b,center,side.scale(.125),up.scale(.165),PALE,.93,true);
        // Fracture opens outwards on a visibly hollow seal; bars split at the middle.
        for(int i=0;i<4;i++) {
            double a=Math.PI*.25+i*Math.PI*.5 + .18*Math.sin(age*.23);
            Vec3d d=side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3d mid=center.add(d.scale(.465));
            Vec3d end=mid.add(d.scale(.17)).add(side.scale((i%2==0?1:-1)*.092));
            line(b,mid,end,side.scale(-Math.sin(a)*.040).add(up.scale(Math.cos(a)*.040)),PALE,.89*flare);
        }
    }

    private static void warning(BufferBuilder b,double yaw,double age) {
        double k = clamp(age/24.0);
        double edge = 1.13 + .48*k;
        double f = .73+.26*Math.sin(age*.69);
        ring(b,edge-.16,edge,.068,0,TAU,32,k>.5?SCARLET:AMBER,.94*f);
        for (int i=0;i<8;i++) {
            double a=i*TAU/8;
            tri(b,p(a-.16,edge-.05,.083),p(a+.16,edge-.05,.083),p(a,edge+.30+.13*k,.083),BRASS,.84*f);
        }
        // Light on both front and back during the turn, so anyone can read the warning.
        Vec3d s=right(yaw), u=new Vec3d(0,1,0);
        for (int side : new int[]{-1,1}) {
            Vec3d c=local(yaw,0,2.50,side*.73);
            diamond(b,c,s.scale(.31+.09*k),u.scale(.14+.07*k),AMBER,.86*f,false);
            Vec3d top=c.addVector(0,.35,0);
            diamond(b,top,s.scale(.059),u.scale(.18),BRASS,.96*f,true);
        }
    }

    private static void watch(BufferBuilder b,double yaw,double age,double time) {
        double f=.68+.25*Math.sin(time*.26);
        ring(b,.95,1.04,.066,.15,TAU,24,SCARLET,.66*f);
        for(int i=0;i<4;i++){
            double a=.25+i*TAU/4;
            ring(b,1.10,1.26,.082,a,.25,3,RED,.82);
        }
        // Small front highlight, not another warning ring. Teeth are still visible.
        Vec3d slit=local(yaw,0,2.54,.72);
        double scan=.13*Math.sin(age*.16);
        diamond(b,slit.add(right(yaw).scale(scan)),right(yaw).scale(.16),new Vec3d(0,.055,0),SCARLET,.91,true);
    }

    private static void fracture(BufferBuilder b,double age) {
        if (age < 11) {
            double k=clamp(age/11);
            ring(b,1.10,1.22,.066,0,TAU,32,BONE,.28+.69*k);
            return;
        }
        double t=age-11;
        double f=1-clamp(t/35);
        if(f<=0)return;
        // Dark cut pieces with hot inner faces travel independently as the shell cracks.
        for (int i=0;i<13;i++) {
            double a=i*2.39996323;
            double v=.050+.019*(i%4);
            double distance=.46+v*t;
            double vertical=Math.max(-.12,1.17+.28*(i%5)+(.064+.007*(i%4))*t-.0039*t*t);
            piece(b,p(a,distance,vertical),.13+.055*(i%4),a+(i%2==0?1:-1)*t*.11,
                    i%2==0?SLATE:DARK,i%3==0?BONE:BRASS,.55+.44*f);
        }
        double dissolve=Math.sqrt(clamp((age-11)/35));
        for(int i=0;i<4;i++) {
            double a=Math.PI*.25+i*TAU/4;
            Vec3d a0=p(a-.27,1.0,.13-dissolve*.27);
            Vec3d a1=p(a+.27,1.0,.13-dissolve*.27);
            Vec3d a2=p(a+.27,1.55,.35-dissolve*.45);
            Vec3d a3=p(a-.27,1.55,.35-dissolve*.45);
            quad(b,a0,a1,a2,a3,BRONZE,.65*f);
        }
        double spread = 1.40 + 1.5 * Math.sqrt(clamp(t/20));
        ring(b,spread-.10,spread,.069,0,TAU,38,BRASS,.67*f);
    }

    private static void sweep(BufferBuilder b,double yaw,double age) {
        double half=Math.toRadians(65), from=yaw-half, width=half*2;
        double phase=clamp(age/20.0), fade=age<20?1:1-clamp((age-20)/13.0);
        if(fade<=0)return;
        int n=24;
        if(age<20) {
            ring(b,.35,4.7,.065,from,width,n,RED,.12*phase);
            ring(b,4.54,4.7,.066,from,width,n,AMBER,.69+.26*phase);
            for (int i=0;i<5;i++) {
                double a=from+.18 + (width-.36)*i/4;
                // Low inward wedge plus pointed outer edge: directional even at minimum graphics settings.
                tri(b,p(a-.087,3.98,.075),p(a+.087,3.98,.075),p(a,4.55,.075),BONE,.55+.30*phase);
            }
            double crawl=.46+4.0*phase;
            ring(b,crawl-.12,crawl,.071,from,width,n,SCARLET,.37+.22*phase);
            for(double a:new double[]{from,from+width})
                line(b,p(a,.35,.070),p(a,4.7,.070),p(a+Math.PI*.5,.054,0),AMBER,.88);
        } else {
            ring(b,4.56,4.7,.07,from,width,n,BRASS,.90*fade);
            double swept=yaw-half+.10+clamp((age-20)/7.0)*(width-.2);
            ring(b,1.32,4.70,.23+1.04*fade,swept-.29,.46,9,BONE,.91*fade);
            ring(b,1.95,4.73,.11+.68*fade,swept-.36,.49,9,AMBER,.77*fade);
        }
    }

    private static void quake(BufferBuilder b,double age) {
        if(age<4 || age>=45)return;
        double phase=clamp((age-4)/22);
        double fade=age<26?1:1-clamp((age-26)/18);
        if(age<26){
            ring(b,1.65,6.40,.061,0,TAU,40,RED,.13+.06*phase);
            ring(b,1.65,1.79,.069,0,TAU,36,BONE,.75);
            ring(b,6.20,6.40,.070,0,TAU,48,AMBER,.77+.15*phase);
            for(int i=0;i<12;i++){
                double a=i*TAU/12;
                double travel=1.95+(3.75*phase);
                tri(b,p(a-.108,travel,.076),p(a+.108,travel,.076),p(a,travel+.57,.076),BRASS,.78);
            }
        } else {
            double boom=clamp((age-26)/8.0), wave=1.65+4.75*boom;
            ring(b,Math.max(1.65,wave-.47),wave+.05,.10+Math.sin(boom*Math.PI)*.17,0,TAU,45,BONE,fade*.91);
            ring(b,6.20,6.40,.073,0,TAU,48,AMBER,fade*.79);
            if(age<39)for(int i=0;i<15;i++){
                double a=i*2.39996323;
                double r=2.15+(i%5)*.81+boom*.36;
                piece(b,p(a,r,.095+Math.sin(Math.PI*boom)*(.45+.12*(i%3))),.09+(i%4)*.036,a*1.7,SLATE,BRASS,.82*fade);
            }
        }
    }

    private static Vec3d p(double yaw,double radius,double height) {
        return new Vec3d(-Math.sin(yaw)*radius,height,Math.cos(yaw)*radius);
    }
    private static Vec3d right(double yaw){return new Vec3d(Math.cos(yaw),0,Math.sin(yaw));}
    private static Vec3d local(double yaw,double x,double y,double z){
        return p(yaw,z,y).add(right(yaw).scale(x));
    }
    private static double clamp(double t){return Math.max(0,Math.min(1,t));}

    private static void ring(BufferBuilder b,double inside,double outside,double y,double a,double span,int n,int rgb,double alpha){
        for(int i=0;i<n;i++) {
            double lo=a+span*i/n,hi=a+span*(i+1)/n;
            quad(b,p(lo,inside,y),p(lo,outside,y),p(hi,outside,y),p(hi,inside,y),rgb,alpha);
        }
    }
    private static void diamond(BufferBuilder b,Vec3d c,Vec3d horizontal,Vec3d vertical,int rgb,double alpha,boolean fill) {
        Vec3d t=c.add(vertical), r=c.add(horizontal), d=c.subtract(vertical), l=c.subtract(horizontal);
        if(fill){quad(b,t,r,d,l,rgb,alpha);return;}
        Vec3d[] vertices={t,r,d,l};
        for(int i=0;i<4;i++) {
            Vec3d a=vertices[i], v=vertices[(i+1)%4];
            quad(b,a,v,c.add(v.subtract(c).scale(.78)),c.add(a.subtract(c).scale(.78)),rgb,alpha);
        }
    }
    private static void piece(BufferBuilder b,Vec3d c,double size,double a,int stone,int light,double alpha){
        Vec3d t=c.addVector(0,size*1.20,0), bot=c.addVector(0,-size*.67,0);
        for(int j=0;j<4;j++) {
            Vec3d x=c.add(p(a+j*Math.PI*.5,size,0)), y=c.add(p(a+(j+1)*Math.PI*.5,size,0));
            tri(b,t,x,y,j==0?light:stone,alpha);
            tri(b,bot,y,x,stone,alpha*.76);
        }
    }
    private static void line(BufferBuilder b,Vec3d a,Vec3d z,Vec3d side,int rgb,double alpha) {
        quad(b,a.subtract(side),a.add(side),z.add(side),z.subtract(side),rgb,alpha);
    }
    private static void quad(BufferBuilder b,Vec3d a,Vec3d c,Vec3d d,Vec3d e,int rgb,double alpha){
        tri(b,a,c,d,rgb,alpha);tri(b,a,d,e,rgb,alpha);
    }
    private static void tri(BufferBuilder b,Vec3d a,Vec3d c,Vec3d d,int rgb,double alpha){
        int r=(rgb>>16)&255,g=(rgb>>8)&255,blue=rgb&255,opacity=(int)(clamp(alpha)*255);
        b.pos(a.x,a.y,a.z).color(r,g,blue,opacity).endVertex();
        b.pos(c.x,c.y,c.z).color(r,g,blue,opacity).endVertex();
        b.pos(d.x,d.y,d.z).color(r,g,blue,opacity).endVertex();
    }
}
