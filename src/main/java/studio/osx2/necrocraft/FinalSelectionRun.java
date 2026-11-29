package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import static studio.osx2.necrocraft.FinalSelection.*;

final class FinalSelectionRun {
    UUID owner;
    long started, deadline, nextLoss;
    int step;

    private boolean viable(WorldServer world, QueenDungeons.Site site, EntityPlayerMP player) {
        if (player==null || player.world!=world || !player.isEntityAlive() || player.isSpectator() || player.isCreative()
                || player.isRiding() || world.getMinecraftServer().getPlayerList().getPlayerByUUID(player.getUniqueID())!=player) return false;
        BlockPos center=site.echoCenter;
        EnumFacing f=site.facing(), r=f.rotateY();
        double x=player.posX-center.getX()-.5, z=player.posZ-center.getZ()-.5;
        return inHall(x*r.getFrontOffsetX()+z*r.getFrontOffsetZ(),x*f.getFrontOffsetX()+z*f.getFrontOffsetZ(),player.posY-center.getY());
    }
    void interact(WorldServer world, QueenDungeons.Site site, EntityPlayerMP player, EntityEchoVault seal) {
        if (!viable(world,site,player)) return;
        long now=world.getTotalWorldTime();
        if (owner!=null && !validate(world,site,now)) clear();
        if (site.selectionDone) { EntityEchoVault.tell(player,"selection.done"); return; }
        int role=seal.role();
        if (owner==null) {
            if (role!=START) { EntityEchoVault.tell(player,"selection.start_here"); return; }
            owner=player.getUniqueID(); started=now; deadline=now+LIMIT; nextLoss=now+GRACE; step=0;
            chime(world,seal,.86F);
            status(player,now);
        } else if (!owner.equals(player.getUniqueID())) {
            EntityEchoVault.tell(player,"selection.busy");
        } else if (role==START && step==READY) {
            QueenDungeons.completeSelection(world,site);
            clear();
            chime(world,seal,1.55F);
            EntityEchoVault.tell(player,"selection.won");
        } else {
            int next=advance(step,role);
            if (next>step) { step=next; chime(world,seal,.94F+.14F*step); }
            status(player,now);
        }
    }
    private boolean validate(WorldServer w,QueenDungeons.Site site,long now) {
        EntityPlayerMP p=w.getMinecraftServer().getPlayerList().getPlayerByUUID(owner);
        if (!viable(w,site,p)) {
            if (p!=null) EntityEchoVault.tell(p,"selection.left");
            return false;
        }
        if (now>=deadline) { EntityEchoVault.tell(p,"selection.out"); return false; }
        return true;
    }
    void tick(WorldServer w,QueenDungeons.Site site) {
        if (owner==null) return;
        long now=w.getTotalWorldTime();
        if (!validate(w,site,now)) { clear(); return; }
        EntityPlayerMP p=w.getMinecraftServer().getPlayerList().getPlayerByUUID(owner);
        BlockPos c=site.echoCenter;
        EnumFacing f=site.facing(), r=f.rotateY();
        double x=p.posX-c.getX()-.5,z=p.posZ-c.getZ()-.5;
        if (now>=nextLoss && p.posY-c.getY()<1.2 && inShadow(x*r.getFrontOffsetX()+z*r.getFrontOffsetZ(),x*f.getFrontOffsetX()+z*f.getFrontOffsetZ(),now-started)) {
            deadline-=LOSS; nextLoss=now+24;
            w.playSound(null,p.posX,p.posY,p.posZ,SoundEvents.BLOCK_NOTE_BASS,SoundCategory.BLOCKS,.58F,.72F);
            if (deadline<=now) { EntityEchoVault.tell(p,"selection.out"); clear(); return; }
            EntityEchoVault.tell(p,"selection.hit",seconds(deadline-now),step,READY);
        } else if (now%20==0) status(p,now);
        if (now%5==0) w.spawnParticle(EnumParticleTypes.FLAME,p.posX,p.posY+1.54,p.posZ,2,.18,.11,.18,.005);
    }
    void leave(EntityPlayerMP p) { if (p.getUniqueID().equals(owner)) { clear(); EntityEchoVault.tell(p,"selection.left"); } }
    private void status(EntityPlayerMP p,long now) {
        if (step==READY) EntityEchoVault.tell(p,"selection.return",seconds(deadline-now));
        else EntityEchoVault.tell(p,"selection.progress",seconds(deadline-now),step,READY,step+1);
    }
    private void clear() { owner=null; step=0; }
    private static void chime(WorldServer w,EntityEchoVault e,float pitch) {
        w.playSound(null,e.posX,e.posY,e.posZ,SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,.75F,pitch);
        w.spawnParticle(EnumParticleTypes.FLAME,e.posX,e.posY+1.26,e.posZ,16,.21,.2,.21,.016);
    }
}
