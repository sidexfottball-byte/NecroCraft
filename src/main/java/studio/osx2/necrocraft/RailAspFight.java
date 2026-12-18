package studio.osx2.necrocraft;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSword;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Public E station encounter. The ordinary summon never enters these states. */
final class RailAspFight {
    private static final double MAX_DASH=13.2, DASH_STEP=1.16, DASH_HALF=1.22;
    private static final float STAGGER_MAX=20;
    private static final double SLAM_RADIUS=1.73;
    private static final int EYE_PULSE=8,EYE_FIRST_PULSE=6,
            EYE_PULSES=(RailAspPose.EYE_LIMIT-1-EYE_FIRST_PULSE)/EYE_PULSE+2;
    private RailAspRun run;
    private long slamAfter;
    private int lastTurn;
    private final EntityRailAsp asp;
    private final RailAspGrip.Session[] eyes=new RailAspGrip.Session[2];
    private RailAspGrip.Session tail;
    private EntityLivingBase focus;
    private UUID previous;
    private Vec3d start=Vec3d.ZERO;
    private double distance;
    private int rest=10, rounds, scars;
    private float stagger;
    private boolean train, settle;
    private boolean engaged, volley, ring;
    private long volleyAfter, ringAfter;
    RailAspFight(EntityRailAsp asp){this.asp=asp;}

    private boolean rage(){return asp.getHealth()<asp.getMaxHealth()*.5F;}

    /** Fans of spikes break out of the sleepers from the tail towards the prey and past it. */
    private void spikes(){
        if(focus==null)return;
        double centre=RailAspStation.centre(asp.posX);
        double dx=focus.posX-asp.posX,dz=focus.posZ-asp.posZ,far=Math.max(.1,Math.hypot(dx,dz));
        double base=Math.atan2(dz,dx);
        int lines=rage()?5:3;
        for(int l=0;l<lines;l++){
            double a=base+(l-(lines-1)/2.0)*Math.toRadians(17);
            int step=0;
            for(double along=2.6;along<Math.min(far+3.5,14.5);along+=2.0,step++){
                double x=asp.posX+Math.cos(a)*along,z=asp.posZ+Math.sin(a)*along;
                if(Math.abs(x-centre)>8.2||z<61.5||z>106)continue;
                EntityMercFx.root(asp,x,asp.posY,z,5F,step*2);
            }
        }
        asp.playSound(net.minecraft.init.SoundEvents.EVOCATION_FANGS_ATTACK,1.6F,.7F);
    }

    /** Rings of eruptions spread out from the asp, each with one safe lane to run through, the next ring a breath later. */
    static void ring(EntityRailAsp asp,int rings){
        double centre=RailAspStation.centre(asp.posX);
        double gap=asp.getRNG().nextDouble()*Math.PI*2;
        int[] n={8,12,16};double[] r={3.4,6.2,9.0};
        for(int k=0;k<Math.min(3,rings);k++)for(int i=0;i<n[k];i++){
            double a=i*Math.PI*2/n[k];
            if(Math.abs(MathHelper.wrapDegrees((float)Math.toDegrees(a-gap)))<26)continue;
            double x=asp.posX+Math.cos(a)*r[k],z=asp.posZ+Math.sin(a)*r[k];
            if(Math.abs(x-centre)>8.2||z<61.5||z>106)continue;
            EntityMercFx.root(asp,x,asp.posY,z,5F,4+k*6);
        }
        asp.playSound(net.minecraft.init.SoundEvents.EVOCATION_FANGS_ATTACK,1.5F,.6F);
    }

    /** The rails shake under the prey: three marked patches that erupt a second later, so standing still is not an answer. */
    private void shake(EntityLivingBase t,float yaw){
        Vec3d side=EntityRailAsp.direction(yaw+90);
        EntityMercFx.root(asp,t.posX,asp.posY,t.posZ,5F,6);
        for(int s=-1;s<=1;s+=2)EntityMercFx.root(asp,t.posX+side.x*s*2.2,asp.posY,t.posZ+side.z*s*2.2,5F,10);
    }

    void tick(GateData.Gate gate){
        int pose=asp.pose(), t=asp.poseAge();
        if(pose!=EntityRailAsp.IDLE) {
            asp.brace();
            switch(pose){
                case EntityRailAsp.INTRO: if(t>=EntityRailAsp.INTRO_END)end(7);break;
                case EntityRailAsp.LUNGE: dash(gate,t);break;
                case EntityRailAsp.COIL_WIND: catchTail(gate,t);break;
                case EntityRailAsp.COIL_HOLD: holdTail(gate);break;
                case EntityRailAsp.DAZED: if(t>=RailAspPose.STUN_LIMIT)recoil(0);break;
                case EntityRailAsp.EYE_RIDE: clingEyes(gate);break;
                case EntityRailAsp.TAIL_SLAM: slam(gate,t);break;
                case EntityRailAsp.RECOIL: if(t>=RailAspPose.RECOIL_LIMIT)end(8);break;
                default: end(10);
            }
            return;
        }
        if(rest>0)rest--;
        EntityLivingBase next=target(gate);
        if(asp.getAttackTarget()!=next)asp.setAttackTarget(next);
        if(next==null){asp.getNavigator().clearPath();asp.stationVX=asp.stationVZ=0;return;}
        if(!engaged){
            engaged=true;
            if(asp.firstGreeting()) {
                asp.state(EntityRailAsp.INTRO,asp.rotationYaw,0,0);
                asp.cue("intro",1F);
                asp.showOnce(gate,256,"fight_guide");
                return;
            }
        }
        double x=next.posX-asp.posX,z=next.posZ-asp.posZ,flat=Math.hypot(x,z);
        float yaw=flat>.04?EntityRailAsp.heading(x,z):asp.rotationYaw;
        boolean sight=!RailAspStation.cover(asp.world,asp.posX,asp.posZ,next.posX,next.posZ);
        if(rest==0 && asp.onGround && flat<=MAX_DASH+1.2 && Math.abs(next.posY-asp.posY)<1.70 && sight){
            double centre=RailAspStation.centre(asp.posX);
            if(next instanceof EntityPlayerMP && rounds>=3 && asp.world.getTotalWorldTime()>=slamAfter
                    && flat>=2.55 && flat<=6.45 && Math.abs(next.posX-centre)<=8.45
                    && RailAspGrip.available((EntityPlayerMP)next,asp)){
                resetCourse(next);
                slamAfter=asp.world.getTotalWorldTime()+264+asp.getRNG().nextInt(96);
                int side=next.posX<centre?-1:1;
                asp.state(EntityRailAsp.TAIL_SLAM,yaw,RailAspPose.SLAM_END,side);
                asp.setGripMark(next.getPositionVector());
                asp.cue("tail_warn",1.24F);
                asp.showOnce(gate,4096,"fight_slam");
                return;
            }
            boolean coil=next instanceof EntityPlayerMP && flat>=1.15 && flat<=6.35
                    && RailAspGrip.available((EntityPlayerMP)next,asp)
                    && (flat<4.9 || rounds%2==1);
            if(next instanceof EntityPlayerMP && rounds>=2 && flat>6.7 && flat<=MAX_DASH && sight
                    && asp.world.getTotalWorldTime()>=volleyAfter && Math.abs(next.posX-centre)<=8.45){
                resetCourse(next);
                volleyAfter=asp.world.getTotalWorldTime()+(rage()?200:300)+asp.getRNG().nextInt(80);
                volley=true;
                asp.state(EntityRailAsp.TAIL_SLAM,yaw,RailAspPose.SLAM_END,next.posX<centre?-1:1);
                asp.setGripMark(next.getPositionVector());
                asp.cue("tail_warn",1.24F);
                asp.showOnce(gate,4096,"fight_slam");
                return;
            }
            if(next instanceof EntityPlayerMP && rounds>=1 && flat<=6.2 && asp.world.getTotalWorldTime()>=ringAfter
                    && Math.abs(next.posX-centre)<=8.45){
                // the tail strikes the sleepers and the floor erupts in rings around the head
                resetCourse(next);
                ringAfter=asp.world.getTotalWorldTime()+(rage()?220:320)+asp.getRNG().nextInt(80);
                ring=true;
                asp.state(EntityRailAsp.TAIL_SLAM,yaw,RailAspPose.SLAM_END,next.posX<centre?-1:1);
                asp.setGripMark(next.getPositionVector());
                asp.cue("tail_warn",1.24F);
                return;
            }
            if(coil){
                resetCourse(next);
                asp.state(EntityRailAsp.COIL_WIND,yaw,RailAspPose.TAIL_AT,0);
                asp.setGripMark(next.getPositionVector());
                asp.cue("tail_warn",1.14F);
                asp.showOnce(gate,512,"fight_coil");
                return;
            }
            if(flat>=2.55 && startDash(gate,next,yaw,flat))return;
        }
        double cx=RailAspStation.centre(asp.posX);
        double tx=MathHelper.clamp(next.posX,cx-RailAspStation.HEAD_SIDE,cx+RailAspStation.HEAD_SIDE);
        double tz=MathHelper.clamp(next.posZ,62.2,105.5);
        if(!sight && Math.abs(next.posX-cx)>8.5) {
            int side=next.posX>=cx?1:-1;
            tx=cx+side*3.48;tz=RailAspStation.gap(asp.posZ,next.posZ,side);
        } else if(flat<3.8 && flat>.05) {
            // Make room for a reaction and avoid sitting inside the player's camera.
            tx=MathHelper.clamp(asp.posX-x/flat*1.05,cx-7.5,cx+7.5);
            tz=MathHelper.clamp(asp.posZ-z/flat*1.05,61,106);
        } else if(sight && flat<5.55){tx=asp.posX;tz=asp.posZ;asp.stationVX=asp.stationVZ=0;}
        asp.steerStation(gate,tx,tz,next);
    }

    private EntityLivingBase target(GateData.Gate gate) {
        EntityLivingBase p=asp.choose(gate);
        if(!(p instanceof EntityPlayer) || !p.getUniqueID().equals(previous))return p;
        EntityPlayer alternate=null;
        double best=Math.min(13.5*13.5,asp.getDistanceSq(p)+28);
        for(EntityPlayer e:asp.world.playerEntities) if(e!=p && asp.playerFoe(e) && asp.baseTarget(e) && asp.gateFoe(e,gate)){
            double d=asp.getDistanceSq(e);
            if(d<best){best=d;alternate=e;}
        }
        return alternate==null?p:alternate;
    }

    private void resetCourse(EntityLivingBase next){
        focus=next;previous=next.getUniqueID();rounds++;
        asp.stationVX=asp.stationVZ=0;
        asp.getNavigator().clearPath();
        start=asp.getPositionVector();distance=0;train=false;settle=false;volley=false;ring=false;
    }

    private boolean startDash(GateData.Gate gate,EntityLivingBase next,float yaw,double flat){
        Vec3d dir=EntityRailAsp.direction(yaw);
        double intended=Math.min(MAX_DASH,Math.max(flat+3.45,6.6));
        double length=asp.clearLength(asp.getPositionVector(),dir,intended,gate,null);
        if(length<1.6 || flat>length+2.6)return false;
        resetCourse(next);
        if(intended-length>.12)train=wagon(asp.getPositionVector().add(dir.scale(length+.47)));
        asp.state(EntityRailAsp.LUNGE,yaw,length,train?1:0);
        if(rage()||rounds%3==2)shake(next,yaw);
        asp.cue("charge_warn",1.14F);
        asp.showOnce(gate,1024,"fight_lunge");
        return true;
    }

    private boolean wagon(Vec3d attempted){
        double centre=RailAspStation.centre(asp.posX);
        AxisAlignedBB box=asp.getEntityBoundingBox().offset(attempted.x-asp.posX,0,attempted.z-asp.posZ);
        for(int x=MathHelper.floor(box.minX);x<=MathHelper.floor(box.maxX);x++)
            for(int z=MathHelper.floor(box.minZ);z<=MathHelper.floor(box.maxZ);z++){
                double dx=x+.5-centre;
                if(dx<=-9.9 && dx>=-12.1 && (z>=62&&z<=77 || z>=88&&z<=102)
                        || dx>=9.9 && dx<=12.1 && z>=71&&z<=87) {
                    Block block=asp.world.getBlockState(new BlockPos(x,RailAspStation.FLOOR,z)).getBlock();
                    if(block==MetroBlocks.SHELL)return true;
                }
            }
        return false;
    }

    private void dash(GateData.Gate gate,int age){
        if(age<RailAspPose.RUN_AT)return;
        if(age==RailAspPose.RUN_AT)asp.cue("charge_run",1.1F);
        Vec3d current=asp.getPositionVector(),dir=EntityRailAsp.direction(asp.attackYaw());
        double planned=Math.min(asp.attackLength()-distance,DASH_STEP);
        double safe=asp.clearLength(current,dir,planned,gate,null);
        if(safe>.005) {
            asp.move(MoverType.SELF,dir.x*safe,0,dir.z*safe);
            double old=distance;
            distance=Math.max(old,asp.getPositionVector().subtract(start).dotProduct(dir));
            double end=distance+1.87;
            AxisAlignedBB band=new AxisAlignedBB(current.x,current.y,current.z,asp.posX+dir.x*1.9,asp.posY,asp.posZ+dir.z*1.9)
                    .grow(DASH_HALF+.55,1.8,DASH_HALF+.55);
            for(EntityLivingBase e:asp.world.getEntitiesWithinAABB(EntityLivingBase.class,band)){
                if(!eligible(e,gate) || Math.abs(e.posY-start.y)>1.65
                        || RailAspStation.cover(asp.world,current.x,current.z,e.posX,e.posZ))continue;
                Vec3d rel=e.getPositionVector().subtract(start);
                double ahead=rel.dotProduct(dir), across=Math.abs(rel.x*dir.z-rel.z*dir.x);
                if(ahead>=(old==0?-.3:old+1.81) && ahead<=end+.12 && across<=DASH_HALF
                        && asp.crossed.add(e.getUniqueID()))
                    e.attackEntityFrom(DamageSource.causeMobDamage(asp),5F);
            }
        }
        if(age>=RailAspPose.RUN_END || safe+.04<planned || distance>=asp.attackLength()-.035){
            boolean reached=distance>=asp.attackLength()-.25 || wagon(asp.getPositionVector().add(dir.scale(.55)));
            if(reached && train && scars!=3){stun(gate,true);return;}
            if(settle && scars!=3){stun(gate,false);return;}
            recoil(0);
        }
    }

    private boolean eligible(EntityLivingBase e,GateData.Gate gate){
        return asp.baseTarget(e) && asp.gateFoe(e,gate)
                && (asp.playerFoe(e) || e==focus && DungeonRetaliation.legal(asp,e));
    }

    private void slam(GateData.Gate gate,int age){
        if(age==RailAspPose.SLAM_HIT){
            asp.cue("tail_hit",1.35F);
            if(ring)ring(asp,rage()?3:2);
            else if(volley)spikes();
            else if(rage()){
                Vec3d mark=asp.gripMark();
                for(int i=0;i<4;i++){
                    double a=i*Math.PI/2+.4;
                    EntityMercFx.root(asp,mark.x+Math.cos(a)*2.8,asp.posY,mark.z+Math.sin(a)*2.8,5F,8);
                }
            }
            if(!ring && focus instanceof EntityPlayerMP && eligible(focus,gate)){
                EntityPlayerMP p=(EntityPlayerMP)focus;
                Vec3d mark=asp.gripMark();
                if(Math.hypot(p.posX-mark.x,p.posZ-mark.z)<=SLAM_RADIUS && Math.abs(p.posY-mark.y)<.86
                        && RailAspGrip.available(p,asp)
                        && !RailAspStation.cover(asp.world,asp.posX,asp.posZ,p.posX,p.posZ)
                        && asp.crossed.add(p.getUniqueID())){
                    RailAspGrip.slam(p,asp,asp.tailSide());
                }
            }
        }
        if(age>=RailAspPose.SLAM_END){
            volley=false;ring=false;
            if(settle&&scars!=3)stun(gate,false);
            else recoil(0);
        }
    }

    private void catchTail(GateData.Gate gate,int t){
        if(t<RailAspPose.TAIL_AT)return;
        if(settle && scars!=3){stun(gate,false);return;}
        if(focus instanceof EntityPlayerMP && eligible(focus,gate)) {
            EntityPlayerMP p=(EntityPlayerMP)focus;
            Vec3d mark=asp.gripMark();
            if(Math.hypot(p.posX-mark.x,p.posZ-mark.z)<=1.32 && Math.abs(p.posY-mark.y)<.64
                    && RailAspGrip.available(p,asp) && !RailAspStation.cover(asp.world,asp.posX,asp.posZ,p.posX,p.posZ)) {
                Vec3d pin=p.getPositionVector();
                asp.state(EntityRailAsp.COIL_HOLD,asp.attackYaw(),RailAspPose.TAIL_LIMIT,0);
                asp.setGripMark(pin);
                tail=RailAspGrip.begin(asp,p,0,RailAspPose.TAIL_LIMIT,RailAspPose.TAIL_TAPS);
                if(tail!=null){asp.setGripVisual(0,p.getEntityId(),0);asp.cue("tail_hit",1.13F);return;}
            }
        }
        recoil(2);
    }

    private void holdTail(GateData.Gate gate){
        if(tail==null || !RailAspGrip.valid(tail)){leaveTail();recoil(1);return;}
        RailAspGrip.tick(tail);
        if(tail.progress>=tail.needed){
            tail.player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.rail_asp.fight_escape"),true);
            leaveTail();if(settle&&scars!=3)stun(gate,false);else recoil(1);return;
        }
        if(tail.age()>=tail.duration){
            EntityPlayerMP p=tail.player;
            leaveTail();
            p.attackEntityFrom(DamageSource.causeMobDamage(asp),5F);
            if(settle&&scars!=3)stun(gate,false);else recoil(1);
        }
    }

    private void leaveTail(){
        if(tail!=null){RailAspGrip.release(tail,false);tail=null;}
        asp.setGripVisual(0,-1,0);
    }

    private void stun(GateData.Gate gate,boolean trainImpact){
        stagger=0;settle=false;run=null;lastTurn=0;
        getClear();
        float yaw=asp.attackYaw();
        double edge=asp.posX-RailAspStation.centre(asp.posX);
        if(Math.abs(edge)>4.85 && EntityRailAsp.direction(yaw).x*edge>1)
            yaw=EntityRailAsp.heading(-edge,Math.copySign(2.45,EntityRailAsp.direction(yaw).z));
        asp.state(EntityRailAsp.DAZED,yaw,RailAspPose.STUN_LIMIT,0);
        asp.cue(trainImpact?"fall":"plating_open",1.13F);
        asp.showOnce(gate,2048,"fight_eye");
    }

    private static int eyeIndex(int side){return side<0?0:1;}
    private static int mask(int side){return 1<<eyeIndex(side);}

    boolean eyeStrike(EntityPlayerMP p,int requested){
        int phase=asp.pose();
        GateData.Gate gate=asp.activeGate();
        if(!eligiblePlayer(p,gate) || !heldSword(p) || !RailAspGrip.available(p,asp)
                || phase!=EntityRailAsp.DAZED && phase!=EntityRailAsp.EYE_RIDE)return false;
        if(phase==EntityRailAsp.DAZED && asp.poseAge()<8 || phase==EntityRailAsp.EYE_RIDE && asp.poseAge()>RailAspPose.JOIN_LIMIT)return false;
        int choice=0;
        double best=1.16;
        for(int side:new int[]{-1,1}){
            if(requested!=0 && requested!=side || eyes[eyeIndex(side)]!=null || (scars&mask(side))!=0)continue;
            Vec3d eye=RailAspPose.eye(asp,side,asp.poseAge());
            double aim=RailAspGrip.aim(p,eye,4.65);
            if(aim<best){choice=side;best=aim;}
        }
        if(choice==0)return false;
        Vec3d pin=RailAspPose.feet(asp,choice,asp.poseAge());
        if(!RailAspGrip.clearPin(p,p.getPositionVector(),pin) ||
                p.getDistanceSq(pin.x,pin.y,pin.z)>5.4*5.4)return false;
        RailAspGrip.Session grip=RailAspGrip.begin(asp,p,choice,RailAspPose.EYE_LIMIT,RailAspPose.EYE_TAPS);
        if(grip==null)return false;
        if(phase==EntityRailAsp.DAZED){
            asp.state(EntityRailAsp.EYE_RIDE,asp.attackYaw(),RailAspPose.EYE_LIMIT,0);
            asp.cue("hurt",1.1F);
        }
        eyes[eyeIndex(choice)]=grip;
        grip.nextPulse=EYE_FIRST_PULSE;
        asp.setGripVisual(choice,p.getEntityId(),blade(p.getHeldItemMainhand().getItem()));
        p.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        return true;
    }

    boolean rescue(EntityPlayerMP helper){
        if(asp.pose()!=EntityRailAsp.COIL_HOLD || tail==null || tail.player==helper
                || !eligiblePlayer(helper,asp.activeGate()) || !RailAspGrip.available(helper,asp))return false;
        if(RailAspGrip.aim(helper,asp.gripMark().addVector(0,.64,0),4.45)>=1.18
                || !RailAspGrip.rescuerTap(helper))return false;
        tail.progress=Math.min(tail.needed,tail.progress+4);
        RailAspGrip.sync(tail);
        helper.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        asp.cue("hurt",.7F);
        return true;
    }

    private boolean eligiblePlayer(EntityPlayerMP p,@Nullable GateData.Gate gate){
        return gate!=null && asp.playerFoe(p) && asp.baseTarget(p) && asp.gateFoe(p,gate);
    }

    private static boolean heldSword(EntityPlayerMP p){return p.getHeldItemMainhand().getItem() instanceof ItemSword;}
    private static int blade(Item item){
        if(item==Items.DIAMOND_SWORD)return 0x72dad6;
        if(item==Items.GOLDEN_SWORD)return 0xffcb59;
        if(item==Items.STONE_SWORD)return 0x959baf;
        if(item==Items.WOODEN_SWORD)return 0xb48b61;
        if(item.getRegistryName()!=null && NecroCraft.ID.equals(item.getRegistryName().getResourceDomain()))return 0xb4a1ed;
        return 0xe2e6ee;
    }

    private void clingEyes(GateData.Gate gate){
        boolean readyForRun=true;
        boolean running=asp.eyeRunning();
        int rushAge=running?asp.poseAge()-asp.eyeRunAt():0;
        for(int i=0;i<eyes.length;i++){
            RailAspGrip.Session grip=eyes[i];
            if(grip==null)continue;
            if(!RailAspGrip.valid(grip)){leaveEye(i,false);continue;}
            RailAspGrip.tick(grip);
            int age=grip.age();
            if(age>=grip.nextPulse && grip.nextPulse<grip.duration){
                grip.nextPulse+=EYE_PULSE;
                pulse(i,grip.player);
                if(!asp.isEntityAlive())return;
            }
            if(age>=grip.duration){
                boolean kept=grip.progress>=grip.needed;
                if(kept){
                    pulse(i,grip.player); // one last small pulse, never a lump sum
                    if(!asp.isEntityAlive())return;
                }
                finishEye(i,grip,kept);
                continue;
            }
            if(!running){
                if(age<RailAspPose.EYE_RUSH_AT)readyForRun=false;
                else if(grip.progress<RailAspPose.EYE_HEAD_TAPS)finishEye(i,grip,false);
            } else if(rushAge>=RailAspPose.EYE_RUSH_CHECK && grip.progress<RailAspPose.EYE_RUN_TAPS)
                finishEye(i,grip,false);
        }
        if(eyes[0]==null&&eyes[1]==null){recoil(0);run=null;lastTurn=0;return;}
        if(!running && readyForRun){
            run=new RailAspRun(asp.getPositionVector());
            asp.startEyeRun();lastTurn=0;
            asp.cue("charge_run",1.11F);
            for(RailAspGrip.Session s:eyes)if(s!=null)RailAspGrip.sync(s);
        }
        if(asp.eyeRunning() && run!=null)drive(gate);
    }

    private void pulse(int i,EntityPlayerMP source){
        // Mark the wound on the first pulse. Disconnecting or a second hit cannot refresh this eye.
        scars|=1<<i;
        asp.setScars(scars);
        asp.eyeDamage(source,asp.getMaxHealth()*.34F/EYE_PULSES);
    }

    private void finishEye(int i,RailAspGrip.Session grip,boolean kept){
        EntityPlayerMP rider=grip.player;
        leaveEye(i,!kept);
        asp.cue(kept?"hurt":"fall",1.04F);
        rider.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation(
                "necrocraft.rail_asp."+(kept?"fight_won":"fight_thrown")),true);
    }

    private void drive(GateData.Gate gate){
        int age=asp.poseAge()-asp.eyeRunAt(),turn=run.cue();
        double pace=run.speed(age);
        Vec3d from=asp.getPositionVector(),toward=run.lookAhead(pace),line=toward.subtract(from);
        double wanted=Math.min(pace,Math.hypot(line.x,line.z));
        Vec3d step=wanted>.004?new Vec3d(line.x,0,line.z).normalize():Vec3d.ZERO;
        double safe=asp.clearLength(from,step,wanted,gate,null);
        float current=asp.attackYaw();
        float goal=step.lengthSquared()>.01?EntityRailAsp.heading(step.x,step.z):current;
        float delta=MathHelper.clamp(MathHelper.wrapDegrees(goal-current),-21F,21F);
        float heading=current+delta;
        double bank=asp.eyeBank()+(.68*(delta/21.0)+.32*turn-asp.eyeBank())*.38;
        if(safe>.004){
            // A moving rider is swept along the exact same socket as the model, too.
            // If an altered arena has an obstruction, slow or turn the boss before it.
            double safeStep=safe;
            for(int i=0;i<5;i++){
                Vec3d end=from.add(step.scale(safeStep));
                RailAspPose.Frame frame=RailAspPose.project(asp,asp.poseAge(),end,heading,step.x*safeStep,step.z*safeStep,bank);
                boolean clear=true;
                RailAspPose.Frame next=RailAspPose.project(asp,asp.poseAge()+1,end,heading,0,0,bank);
                for(RailAspGrip.Session s:eyes)if(s!=null && (!RailAspGrip.clearPin(s.player,s.lastPin,frame.feet(s.slot))
                        || !RailAspGrip.clearPin(s.player,frame.feet(s.slot),next.feet(s.slot)))){clear=false;break;}
                if(clear)break;
                safeStep*=.50;
                if(i==4)safeStep=0;
            }
            if(safeStep>.035)asp.move(MoverType.SELF,step.x*safeStep,0,step.z*safeStep);
        }
        double x=asp.posX-from.x,z=asp.posZ-from.z,covered=Math.hypot(x,z);
        if(covered>.035){
            run.advance(Math.min(pace,covered>.5?pace:covered));
        }else if(age>6 && wanted>.20){
            run.turnBack(from);turn=turn==0?(delta<0?-1:1):turn;
        }
        if(turn!=0 && turn!=lastTurn){
            asp.setGripMark(run.lookAhead(6.7));
            asp.cue("charge_warn",.69F);
        }
        lastTurn=turn;
        if(covered<.005){
            // During a collision-limited turn use a smaller rotation, without stretching the rider across a barrier.
            heading=current+delta*.35F;bank=asp.eyeBank()*.68;
        }
        asp.driveEye(heading,x,z,bank,turn);
    }

    private void leaveEye(int i,boolean thrown){
        if(eyes[i]!=null){RailAspGrip.release(eyes[i],thrown);eyes[i]=null;}
        asp.setGripVisual(i==0?-1:1,-1,0);
    }

    private void recoil(int trackTail){
        // Only the visual blend needs to know which performance just ended.
        double from=asp.pose()==EntityRailAsp.EYE_RIDE?-(asp.poseAge()+1):
                asp.pose()==EntityRailAsp.DAZED?RailAspPose.RECOIL_DAZED:RailAspPose.RECOIL_LIMIT;
        asp.state(EntityRailAsp.RECOIL,asp.attackYaw(),from,trackTail);
        asp.stationVX=asp.stationVZ=0;
    }
    private void end(int cooldown){
        asp.state(EntityRailAsp.IDLE,asp.rotationYaw,0,0);rest=rage()?Math.max(3,cooldown*2/3):cooldown;focus=null;asp.stationVX=asp.stationVZ=0;
    }

    void hurt(float damage,DamageSource source){
        if(asp.pose()==EntityRailAsp.DAZED || asp.pose()==EntityRailAsp.EYE_RIDE || scars==3
                || !(source.getTrueSource() instanceof EntityLivingBase) || damage<=0)return;
        GateData.Gate gate=asp.activeGate();
        if(gate==null || !asp.gateFoe((EntityLivingBase)source.getTrueSource(),gate))return;
        stagger=Math.min(STAGGER_MAX,stagger+Math.min(8,damage*1.17F));
        if(stagger<STAGGER_MAX)return;
        // Don't teleport a caught player or cancel a warning mid-course.
        if(asp.pose()==EntityRailAsp.LUNGE || asp.pose()==EntityRailAsp.COIL_WIND || asp.pose()==EntityRailAsp.COIL_HOLD
                || asp.pose()==EntityRailAsp.TAIL_SLAM)
            settle=true;
        else stun(gate,false);
    }

    void getClear(){leaveTail();leaveEye(0,false);leaveEye(1,false);run=null;lastTurn=0;}
    void restore(int mask){
        scars=mask&3;asp.setScars(scars);getClear();
        focus=null;previous=null;rest=10;rounds=0;distance=0;stagger=0;train=settle=false;slamAfter=0;
    }
    int scars(){return scars;}
}
