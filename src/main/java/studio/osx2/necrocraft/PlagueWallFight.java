package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** One server-owned intermission. The regular second-phase deck resumes on landing. */
final class PlagueWallFight {
    static final int HOLD=300, SLIDE_AT=135, FIRST_SHOT=25, FIRE_EVERY=59;
    final PlagueArena arena;
    final List<QueenMarker> eggs=new ArrayList<>();
    private Vec3d from, to, mark;
    private int side, hits, aimIndex;
    private long landed, nextShot;
    private boolean slid, broken;

    PlagueWallFight(EntitySpiderQueen queen, PlagueArena arena) {
        this.arena=arena;
        side=queen.getDistanceSq(arena.wall(-1).x,arena.wall(-1).y,arena.wall(-1).z)
                <=queen.getDistanceSq(arena.wall(1).x,arena.wall(1).y,arena.wall(1).z) ? -1 : 1;
        queen.setPose(QueenPose.WALL_PREP,14);
    }
    static int wave(int players) { return Math.max(2,Math.min(5,players+1)); }
    static int arrows(int players) { return Math.max(3,Math.min(6,players+2)); }
    boolean arrowWindow(EntitySpiderQueen q) {
        QueenPose p=q.pose();
        return p==QueenPose.WALL_PERCH || p==QueenPose.WALL_SPIT || p==QueenPose.WALL_SCUTTLE;
    }
    void hit(int count) { if (++hits>=arrows(count)) broken=true; }
    void clear(EntitySpiderQueen q) {
        q.setNoGravity(false);
        for (QueenMarker egg:eggs) if (!egg.isDead) egg.setDead();
        eggs.clear();
    }
    private void move(EntitySpiderQueen q,Vec3d destination,QueenPose pose,int duration) {
        from=q.getPositionVector(); to=destination;
        q.setPose(pose,duration);
    }
    private void volley(EntitySpiderQueen q,WorldServer world,Vec3d point) {
        Vec3d mouth=q.getPositionVector().addVector(0,q.height*.59,0);
        Vec3d direction=point.subtract(mouth).normalize();
        q.spawnAttackEntity(new QueenAcidShot(world,q,mouth.add(direction.scale(q.width*.27)),point,36));
        q.playSound(SoundEvents.ENTITY_LLAMA_SPIT,1.1F,.72F);
    }
    boolean tick(EntitySpiderQueen q,WorldServer w,List<EntityPlayerMP> alive,long now) {
        QueenPose pose=q.pose();
        int age=(int)q.poseAge(0);
        q.getNavigator().clearPath();
        q.motionX=q.motionY=q.motionZ=0;
        q.fallDistance=0;
        if (broken && arrowWindow(q) || landed!=0 && now-landed>=HOLD && arrowWindow(q)) {
            mark=null;
            move(q,arena.feet(0,PlagueArena.FLOOR+1,0),QueenPose.WALL_RETURN,36);
            return true;
        }
        switch (pose) {
            case WALL_PREP:
                q.turnToward(arena.wall(side).x,arena.wall(side).z);
                if(age>=q.poseDuration()) {
                    q.setNoGravity(true);
                    q.playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,1.25F,.62F);
                    move(q,arena.wall(side),QueenPose.WALL_LEAP,36);
                }
                break;
            case WALL_LEAP: case WALL_SCUTTLE: case WALL_RETURN:
                Vec3d p=PlagueArena.flight(from,to,(double)age/q.poseDuration(),pose==QueenPose.WALL_SCUTTLE ? .09 : 3.4);
                q.setPosition(p.x,p.y,p.z);
                if (pose==QueenPose.WALL_LEAP && age<q.poseDuration()-9) q.turnToward(to.x,to.z);
                else if (pose==QueenPose.WALL_SCUTTLE && age<q.poseDuration()-9) q.turnToward(to.x,to.z);
                else q.turnToward(arena.home.getX()+.5,arena.home.getZ()+.5);
                if(pose==QueenPose.WALL_RETURN && age%5==0) PersonalSkills.ring(w,to,3.1,18,.69,.88,.38);
                if(age>=q.poseDuration()) {
                    q.playSound(SoundEvents.BLOCK_STONE_HIT,1.1F,.65F);
                    if (pose==QueenPose.WALL_RETURN) {
                        q.setNoGravity(false);
                        w.spawnParticle(EnumParticleTypes.CLOUD,p.x,p.y+.12,p.z,26,1.6,.28,1.6,.04);
                        q.setPose(QueenPose.WALL_BRACE,broken ? 48 : 14);
                    } else {
                        q.setPose(QueenPose.WALL_PERCH,0);
                        if(pose==QueenPose.WALL_LEAP) {
                            landed=now; nextShot=now+FIRST_SHOT;
                            int n=wave(alive.size());
                            for(int i=0;i<n;i++) {
                                double a=(i+.5)*Math.PI*2/n;
                                QueenMarker egg=QueenMarker.wallEgg(q,arena.at((int)Math.round(17*Math.cos(a)),PlagueArena.FLOOR+1,(int)Math.round(17*Math.sin(a))),26+i*4);
                                if(q.spawnAttackEntity(egg)) eggs.add(egg);
                            }
                        }
                    }
                }
                break;
            case WALL_PERCH:
                q.turnToward(arena.home.getX()+.5,arena.home.getZ()+.5);
                if (!slid && now-landed>=SLIDE_AT) {
                    slid=true;
                    side=-side;
                    move(q,arena.wall(side),QueenPose.WALL_SCUTTLE,30);
                } else if(now>=nextShot && !alive.isEmpty()) {
                    EntityPlayerMP target=alive.get(aimIndex++%alive.size());
                    Vec3d point=arena.inside(target.getPositionVector(),PlagueArena.RADIUS-2);
                    mark=new Vec3d(point.x,arena.home.getY()+.04,point.z);
                    nextShot=now+FIRE_EVERY;
                    q.setPose(QueenPose.WALL_SPIT,22);
                }
                break;
            case WALL_SPIT:
                if(mark!=null) {
                    q.turnToward(mark.x,mark.z);
                    if(age<16 && age%4==0) PersonalSkills.ring(w,mark,2.5,15,.56,.88,.21);
                    if(age>=16) { volley(q,w,mark); mark=null; }
                }
                if(age>=q.poseDuration()) q.setPose(QueenPose.WALL_PERCH,0);
                break;
            case WALL_BRACE: return age<q.poseDuration();
            default: return false;
        }
        return true;
    }
}
