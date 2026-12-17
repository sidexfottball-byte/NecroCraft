package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.EntityNecromancer;

/** Roof-only geometry. No texture atlas, billboards or vanilla particle emitters. */
final class NecromancerSoulVisual {
    private static final Vec3d UP = new Vec3d(0, 1, 0);
    private static final Map<EntityNecromancer, Trace> TRACES = new WeakHashMap<>();

    private static final class Trace {
        double born, snap = -100, shardAt = -100;
        int target = -1, pulse;
        Vec3d end, shardFrom;
    }

    private NecromancerSoulVisual() {}

    static void draw(EntityNecromancer boss, Vec3d palm, double x, double y, double z, float partial) {
        Minecraft mc = Minecraft.getMinecraft();
        int target = boss.crownSoulTarget(), count = boss.crownLampWard();
        Trace trace = TRACES.get(boss);
        if (target < 0 && count <= 0 && trace == null) return;
        if (trace == null) {
            trace = new Trace();
            TRACES.put(boss, trace);
        }
        double time = boss.ticksExisted + partial;
        Vec3d base = interpolate(boss, partial);
        Vec3d hand = base.add(palm);
        Entity entity = target < 0 ? null : boss.world.getEntityByID(target);
        if (entity instanceof EntityLivingBase) {
            EntityLivingBase victim = (EntityLivingBase) entity;
            if (trace.target != target) trace.born = time;
            Vec3d chest = interpolate(victim, partial).addVector(0, victim.getEyeHeight() * .75, 0);
            if (mc.getRenderViewEntity() == victim && mc.gameSettings.thirdPersonView == 0) {
                // Keep the start of the shard outside the near clipping plane, below the reticle.
                chest = chest.add(hand.subtract(chest).normalize().scale(.75));
            }
            trace.end = chest;
            trace.target = target;
            int pulse = boss.crownSoulPulse();
            if (pulse > 0 && pulse != trace.pulse) {
                trace.pulse = pulse;
                if (Math.abs((int) boss.world.getTotalWorldTime() - pulse) <= 10) {
                    trace.shardAt = time;
                    trace.shardFrom = chest;
                }
            }
        } else if (trace.target >= 0) {
            trace.target = -1;
            trace.snap = time;
        }
        boolean tied = trace.target >= 0;
        double snapAge = time - trace.snap;
        double shardAge = time - trace.shardAt;
        boolean shard = shardAge < 10 && trace.shardFrom != null;
        if (!tied && count <= 0 && snapAge >= 7 && !shard) {
            TRACES.remove(boss);
            return;
        }

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x, y, z);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder b = tess.getBuffer();
            b.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
            if (count > 0) ward(b, time, count);
            if (trace.end != null && (tied || snapAge < 7)) {
                Vec3d end = trace.end.subtract(base);
                double span = tied ? smooth((time - trace.born + 1) / 8) : Math.max(0, .30 - snapAge * .043);
                double alpha = tied ? .44 + .39 * span : .59 * Math.max(0, 1 - snapAge / 7);
                // A failed LOS retracts into the palm, not through the cover.
                double max = 1;
                if (!tied && palm.distanceTo(end) > .001) max = Math.min(1, .72 / palm.distanceTo(end));
                tether(b, palm, mix(palm, end, span * max), time, alpha);
            }
            if (shard) {
                double t = smooth(shardAge / 10);
                Vec3d start = trace.shardFrom.subtract(base);
                Vec3d jewel = mix(start, palm, t).addVector(0,.35 * Math.sin(Math.PI * t),0);
                crystal(b, jewel, time * .32, .19 * (1 - t * .58), 1 - .52 * t);
            }
            tess.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static Vec3d interpolate(Entity e,float p) {
        return new Vec3d(e.lastTickPosX + (e.posX-e.lastTickPosX)*p,
                e.lastTickPosY + (e.posY-e.lastTickPosY)*p, e.lastTickPosZ + (e.posZ-e.lastTickPosZ)*p);
    }

    private static void tether(BufferBuilder b, Vec3d from, Vec3d to, double tick, double alpha) {
        Vec3d d = to.subtract(from);
        if (d.lengthSquared() < .00004) return;
        Vec3d n = d.normalize();
        Vec3d u = n.crossProduct(Math.abs(n.y) < .94 ? UP : new Vec3d(1,0,0)).normalize();
        Vec3d v = n.crossProduct(u);
        int pieces = Math.max(7, Math.min(32, (int) (d.lengthVector()*5)));
        for (int band=0; band<2; band++) {
            Vec3d last = from;
            for (int i=1;i<=pieces;i++) {
                double t=i/(double)pieces;
                double a=t * 13.2 - tick*.37 + Math.PI*band;
                double r=.135 * Math.pow(Math.sin(Math.PI*t),.55);
                Vec3d here=mix(from,to,t).add(u.scale(Math.cos(a)*r)).add(v.scale(Math.sin(a)*r))
                        .addVector(0,.11*Math.sin(Math.PI*t),0);
                double pulse=.75+.25*Math.sin(t*21+tick*.38);
                stripe(b,last,here,u.scale(.031),band==0?0xBDFEF2:0x50E1C5,alpha*pulse);
                stripe(b,last,here,v.scale(.031),band==0?0xBDFEF2:0x50E1C5,alpha*pulse);
                last=here;
            }
        }
        for (int i=0;i<6;i++) {
            double q = (i/6.0 + tick*.015) % 1;
            double f = 1-q;
            Vec3d p=mix(from,to,f).addVector(0,.10*Math.sin(Math.PI*f),0);
            stripe(b,p,p.add(n.scale(.075)),u.scale(.025+q*.018),0xE2FFF8,alpha*.71);
        }
    }

    private static void crystal(BufferBuilder b, Vec3d p, double yaw, double r, double alpha) {
        Vec3d top=p.addVector(0,r*1.52,0), tip=p.addVector(0,-r*1.22,0);
        for (int i=0;i<5;i++) {
            double a=yaw+i*Math.PI*2/5, next=a+Math.PI*2/5;
            Vec3d a0=p.addVector(Math.cos(a)*r,0,Math.sin(a)*r);
            Vec3d a1=p.addVector(Math.cos(next)*r,0,Math.sin(next)*r);
            triangle(b, top,a0,a1, i%2==0?0xFF5C67:0xFFADB0,alpha);
            triangle(b, tip,a1,a0, i%2==0?0xDB284B:0xF44457,alpha);
        }
    }

    private static void ward(BufferBuilder b, double time, int count) {
        for (int i=0;i<12;i++) {
            double a=(i/12.0)*Math.PI*2 + time*.023;
            double size=1.42+.04*Math.sin(time*.15+i);
            if (count==1 && i%2!=0) continue;
            Vec3d span=new Vec3d(Math.cos(a),0,Math.sin(a));
            Vec3d across=new Vec3d(-span.z,0,span.x);
            Vec3d centre=span.scale(size).addVector(0,1.48+.18*Math.cos(a*2),0);
            Vec3d top=centre.addVector(0,.85,0).subtract(span.scale(.20));
            Vec3d foot=centre.addVector(0,-.85,0).subtract(span.scale(.20));
            Vec3d left=centre.add(across.scale(-.24)), right=centre.add(across.scale(.24));
            triangle(b, top,left,right,0xF9D888,.18);
            triangle(b, foot,right,left,0x65BFA7,.15);
            stripe(b,top,left,span.scale(.025),0xFFCF78,.87);
            stripe(b,top,right,span.scale(.025),0xFFCF78,.87);
            stripe(b,foot,left,span.scale(.021),0x79DFC1,.76);
            stripe(b,foot,right,span.scale(.021),0x79DFC1,.76);
            if (i%2==0) crystal(b, centre,time*.12+i,.10,.9);
        }
    }

    private static double smooth(double t) { t=Math.max(0,Math.min(1,t));return t*t*(3-2*t); }
    private static Vec3d mix(Vec3d a,Vec3d b,double t){return a.add(b.subtract(a).scale(t));}
    private static void stripe(BufferBuilder b,Vec3d a,Vec3d z,Vec3d side,int rgb,double alpha){
        Vec3d a0=a.subtract(side),a1=a.add(side),z0=z.subtract(side),z1=z.add(side);
        triangle(b,a0,a1,z1,rgb,alpha);
        triangle(b,a0,z1,z0,rgb,alpha);
    }
    private static void triangle(BufferBuilder b,Vec3d a,Vec3d d,Vec3d c,int rgb,double opacity){
        int r=(rgb>>16)&255,g=(rgb>>8)&255,blue=rgb&255,alpha=(int)(255*Math.max(0,Math.min(1,opacity)));
        b.pos(a.x,a.y,a.z).color(r,g,blue,alpha).endVertex();
        b.pos(d.x,d.y,d.z).color(r,g,blue,alpha).endVertex();
        b.pos(c.x,c.y,c.z).color(r,g,blue,alpha).endVertex();
    }
}
