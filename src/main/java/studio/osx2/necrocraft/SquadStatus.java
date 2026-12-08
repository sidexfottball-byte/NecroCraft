package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;

public final class SquadStatus {
    /** Bring this servant to me; like recall it works at any distance. */
    public static final int CALL=PetOrders.RECALL+1;
    private static final WeakHashMap<EntityPlayerMP,Integer> LAST_ORDER=new WeakHashMap<>();
    private SquadStatus() {}

    public static final class Entry {
        public final UUID id;
        public final int type, order, flags, distance;
        public final float health,maxHealth;
        public Entry(UUID id,int type,int order,int flags,int distance,float health,float maxHealth) {
            this.id=id;this.type=type;this.order=order;this.flags=flags;this.distance=distance;
            this.health=health;this.maxHealth=maxHealth;
        }
        public boolean loaded() {return (flags&SquadRules.LOADED)!=0;}
    }

    static void send(EntityPlayerMP owner) {
        List<Entry> entries=new ArrayList<>(SquadRules.LIMIT);
        if(owner.isEntityAlive() && !owner.isSpectator()) {
            UUID queen=QueenArmyData.get(owner).activeId(owner.getUniqueID());
            boolean queenSeen=false;
            for(EntityLiving pet:Servants.servantsOf(owner)) {
                if(!pet.isEntityAlive() || !owner.getUniqueID().equals(Servants.ownerOf(pet))) continue;
                ServantType type=ServantType.of(pet);
                if(type==null) continue;
                if(type.isQueen() && !pet.getUniqueID().equals(queen)) continue;
                int flags=flags(owner,pet);
                int distance=(flags&SquadRules.OTHER_WORLD)!=0?SquadRules.UNKNOWN_DISTANCE:
                        (int)Math.min(SquadRules.UNKNOWN_DISTANCE-1,Math.floor(owner.getDistance(pet)));
                boolean loaded=(flags&SquadRules.LOADED)!=0;
                entries.add(new Entry(pet.getUniqueID(),type.ordinal()+1,PetOrders.order(pet),flags,distance,
                        loaded?pet.getHealth():0,loaded?pet.getMaxHealth():0));
                queenSeen|=type.isQueen();
            }
            // A persisted queen that isn't tracked yet still occupies a place, not a command target.
            if(queen!=null && !queenSeen) entries.add(new Entry(queen,0,0,0,SquadRules.UNKNOWN_DISTANCE,0,0));
        }
        entries.sort(Comparator.comparing(e->e.id));
        if(entries.size()>SquadRules.LIMIT) entries.subList(SquadRules.LIMIT,entries.size()).clear();
        BestiaryProgressNetwork.sendSquad(owner,entries);
    }

    private static int flags(EntityPlayerMP owner,EntityLiving pet) {
        if(pet.world!=owner.world) return SquadRules.OTHER_WORLD;
        if(owner.getServerWorld().getEntityFromUuid(pet.getUniqueID())!=pet || !pet.isEntityAlive()) return 0;
        int value=SquadRules.LOADED;
        if(SquadRules.within(owner.getDistanceSq(pet)) && owner.canEntityBeSeen(pet)) value|=SquadRules.IN_RANGE;
        if(PetOrders.canGuard(pet)) value|=SquadRules.CAN_GUARD;
        return value;
    }

    static void order(EntityPlayerMP owner,UUID id,int action) {
        if(!owner.isEntityAlive() || owner.isSpectator() || action<0 || action>CALL) return;
        Integer last=LAST_ORDER.get(owner);
        if(last!=null && owner.ticksExisted-last>=0 && owner.ticksExisted-last<4) return;
        LAST_ORDER.put(owner,owner.ticksExisted);
        if(action==PetOrders.RECALL || action==CALL) {
            if(action==CALL) Servants.callOne(owner,id); else Servants.recallOne(owner,id);
            send(owner);
            return;
        }
        Entity target=owner.getServerWorld().getEntityFromUuid(id);
        if(!(target instanceof EntityLiving) || !owner.getUniqueID().equals(Servants.ownerOf(target))
                || !Servants.servantsOf(owner).contains(target)) return;
        EntityLiving pet=(EntityLiving)target;
        if(!SquadRules.permitted(action,flags(owner,pet))) {
            owner.sendStatusMessage(new TextComponentTranslation("necrocraft.squad.order_unavailable"),true);
        } else PetOrders.setOrder(pet,action);
        send(owner);
    }
}
