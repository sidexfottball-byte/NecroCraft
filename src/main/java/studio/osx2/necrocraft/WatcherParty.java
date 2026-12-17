package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.AxisAlignedBB;

/** The public B finale has its own live roster; gate visitors and materialized shadows are not a party. */
final class WatcherParty {
    private WatcherParty() {}

    static List<EntityPlayerMP> present(EntityStoneWatcher boss) {
        List<EntityPlayerMP> players=new ArrayList<>();
        for(net.minecraft.entity.player.EntityPlayer p:boss.world.playerEntities)
            if(p instanceof EntityPlayerMP && boss.containsPlayer(p))players.add((EntityPlayerMP)p);
        players.sort(Comparator.comparing(EntityPlayerMP::getUniqueID));
        return players;
    }

    static int strength(EntityStoneWatcher boss,List<EntityPlayerMP> players) {
        if(players.isEmpty() || players.size()>=4)return Math.min(4,players.size());
        Map<UUID,NBTTagCompound> contracts=new HashMap<>();
        for(EntityPlayerMP p:players) {
            BestiaryProgress progress=BestiaryProgress.get(p);
            if(progress==null)continue;
            NBTTagCompound company=progress.system.getCompoundTag("Mercs");
            if(company.getBoolean("Entered") && company.getInteger("Gate")==boss.arenaId())
                contracts.put(p.getUniqueID(),company);
        }
        if(contracts.isEmpty())return players.size();
        double edge=boss.arenaHalfWidth(), x=(double)boss.arenaId()*GateRules.SPACING;
        AxisAlignedBB room=new AxisAlignedBB(x-edge,GateRules.FLOOR+.78,boss.arenaNearZ(),
                x+edge+1,GateRules.CEILING,boss.arenaFarZ()+1);
        Map<UUID,Set<Integer>> slots=new HashMap<>();
        int count=players.size();
        for(EntityMercenary merc:boss.world.getEntitiesWithinAABB(EntityMercenary.class,room)) {
            UUID owner=merc.leader();
            NBTTagCompound company=contracts.get(owner);
            int slot=merc.slot();
            if(company==null || slot<0 || slot>=32
                    || !merc.isEntityAlive() || merc.state()!=EntityMercenary.HIRED
                    || Servants.ownerOf(merc)!=null
                    || !EntityStoneWatcher.arenaFloor(boss.arenaId(),merc.posX,merc.posY,merc.posZ))continue;
            NBTTagList list=company.getTagList("Members",10);
            if(slot>=list.tagCount())continue;
            NBTTagCompound member=list.getCompoundTagAt(slot);
            if(member.getBoolean("Gone") || !member.hasKey("Kind",99)
                    || member.getInteger("Kind")!=merc.kind().ordinal()
                    || company.getBoolean("Turned") && (company.getInteger("Traitors") & (1<<slot))!=0)continue;
            if(slots.computeIfAbsent(owner,k->new HashSet<>()).add(slot) && ++count>=4)return 4;
        }
        return count;
    }
}
