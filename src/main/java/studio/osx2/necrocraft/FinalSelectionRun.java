package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import static studio.osx2.necrocraft.FinalSelection.*;

final class FinalSelectionRun {
    EntityPlayerMP owner;
    long deadline, nextLoss;
    int step;
    private boolean finished;

    void start(WorldServer w,EntityPlayerMP player) {
        owner=player;deadline=w.getTotalWorldTime()+LIMIT;nextLoss=w.getTotalWorldTime()+GRACE;step=0;finished=false;
        status(player,w.getTotalWorldTime());
    }
    int visual() {return owner==null?finished?5:0:step+1;}
    void interact(WorldServer w,QueenDungeons.Site site,TrialHall.Lane lane,EntityPlayerMP p,EntityEchoVault seal) {
        if (!TrialHall.eligible(p) || site.selectionHall.laneAt(p)!=lane.index || lane.visitor!=null && lane.visitor!=p) return;
        long now=w.getTotalWorldTime();
        if(owner!=null && now>=deadline) owner=null;
        int role=seal.role();
        if (owner==null) {
            if(role!=START) {EntityEchoVault.tell(p,"selection.start_here");return;}
            lane.visitor=p;start(w,p);chime(p,.86F);return;
        }
        if(owner!=p) return;
        if(role==START && step==READY) {
            QueenDungeons.completeSelection(w,site);
            owner=null;finished=true;
            chime(p,1.55F);EntityEchoVault.tell(p,"selection.won");return;
        }
        int next=advance(step,role);
        if(next>step) {step=next;chime(p,.94F+.14F*step);}
        status(p,now);
    }
    void tick(WorldServer w,QueenDungeons.Site site,TrialHall.Lane lane) {
        EntityPlayerMP p=owner;
        if(p==null) return;
        if(!TrialHall.eligible(p) || p.world!=w || site.selectionHall.laneAt(p)!=lane.index) {clear();return;}
        long now=w.getTotalWorldTime();
        if(now>=deadline) {EntityEchoVault.tell(p,"selection.out");clear();return;}
        BlockPos c=lane.center;
        EnumFacing f=site.facing(),r=f.rotateY();
        double x=p.posX-c.getX()-.5,z=p.posZ-c.getZ()-.5;
        if(now>=nextLoss && p.posY-c.getY()<1.2 && inHallShadow(x*r.getFrontOffsetX()+z*r.getFrontOffsetZ(),x*f.getFrontOffsetX()+z*f.getFrontOffsetZ(),now)) {
            deadline-=LOSS;nextLoss=now+24;
            p.playSound(SoundEvents.BLOCK_NOTE_BASS,.58F,.72F);
            if(deadline<=now) {EntityEchoVault.tell(p,"selection.out");clear();return;}
            EntityEchoVault.tell(p,"selection.hit",seconds(deadline-now),step,READY);
        } else if(now%20==0) status(p,now);
        if(now%5==0) w.spawnParticle(p,EnumParticleTypes.FLAME,false,p.posX,p.posY+1.54,p.posZ,2,.18,.11,.18,.005);
    }
    void clear() {owner=null;step=0;finished=false;}
    private void status(EntityPlayerMP p,long now) {
        if(step==READY) EntityEchoVault.tell(p,"selection.return",seconds(deadline-now));
        else EntityEchoVault.tell(p,"selection.progress",seconds(deadline-now),step,READY,step+1);
    }
    private static void chime(EntityPlayerMP p,float pitch) {
        p.connection.sendPacket(new net.minecraft.network.play.server.SPacketSoundEffect(SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,p.posX,p.posY,p.posZ,.75F,pitch));
    }
}
