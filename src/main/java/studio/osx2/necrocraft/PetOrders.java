package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Comparator;
import java.util.UUID;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class PetOrders {
    public static final int FOLLOW=0, STAY=1, GUARD=2, PASSIVE=3, RECALL=4, MODE=5, BREATH=6, SCOUT=7, EQUIP=8, REMOVE=9;
    public static final int INSPECT=10, GOBLIN=11;
    private static final String ORDER="NecroPetOrder", HOME="NecroGuardPost", AUTO="NecroPetAuto";
    private PetOrders() {}

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if(event.getHand()!=EnumHand.MAIN_HAND || !(event.getTarget() instanceof EntityLiving)
                || !event.getEntityPlayer().getUniqueID().equals(Servants.ownerOf(event.getTarget()))) return;
        ServantType type=ServantType.of(event.getTarget());
        boolean special=type==ServantType.SPIDER || type==ServantType.CAVE_SPIDER || type==ServantType.PIG
                || type==ServantType.HORSE || type==ServantType.DONKEY || type==ServantType.MULE
                || type==ServantType.ZOMBIE_HORSE || type==ServantType.SKELETON_HORSE || type==ServantType.LLAMA
                // A plain click on a raised trader opens its shop; Shift and a click opens the servant's window.
                || type==ServantType.GOBLIN_TRADER
                // A plain click mounts the asp; Shift and a click opens its window.
                || type==ServantType.RAIL_ASP;
        boolean offering=PetGear.supports(type) && PetGear.canOffer(event.getItemStack());
        if(!event.getEntityPlayer().isSneaking() && (special || !event.getItemStack().isEmpty() && !offering)) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if(event.getEntityPlayer() instanceof EntityPlayerMP) {
            EntityPlayerMP owner=(EntityPlayerMP)event.getEntityPlayer();
            EntityLiving pet=Servants.recallTarget(owner,event.getTarget().getEntityId());
            if(pet!=null && owner.isEntityAlive() && !owner.isSpectator()) send(owner,pet,true);
        }
    }

    static void send(EntityPlayerMP owner,EntityLiving pet,boolean open) {
        BestiaryProgress progress=BestiaryProgress.get(owner);
        if(progress==null) return;
        ServantType type=ServantType.of(pet);
        if(type==null) return;
        int mask=0;
        for(int i=0;i<PetGear.SLOTS.length;i++) if(PetGear.issued(pet,i)) mask|=1<<i;
        if(PetGear.supports(type)) mask|=32;
        if(progress.soul(type.id).rank(SoulProgress.BREATH)>0) mask|=64;
        if(type==ServantType.PARROT && (SoulProgress.REDOING ? progress.hasUnlocked(type.id) : progress.soul(type.id).rank(1)>0)) mask|=128;
        if(canGuard(pet)) mask|=256;
        BestiaryProgressNetwork.petState(owner,pet,open,order(pet),automatic(pet),mask);
    }

    static void act(EntityPlayerMP owner,int id,UUID uuid,int action,int slot) {
        if(!owner.isEntityAlive() || owner.isSpectator()) return;
        EntityLiving pet=Servants.recallTarget(owner,id);
        if(pet==null || !uuid.equals(pet.getUniqueID()) || !owner.getUniqueID().equals(Servants.ownerOf(pet))) return;
        if(action==INSPECT) {
            if(slot==0) send(owner,pet,false);
            return;
        }
        BestiaryProgress progress=BestiaryProgress.get(owner);
        if(progress==null) return;
        if(action==GOBLIN) {
            GoblinRaids.order(owner,pet,slot);
            return;
        }
        switch(action) {
            case FOLLOW: case STAY: case GUARD: case PASSIVE:
                if(action==GUARD && !canGuard(pet)) return;
                setOrder(pet,action);
                break;
            case RECALL: Servants.recallOne(owner,uuid); return;
            case MODE: pet.getEntityData().setBoolean(AUTO,!automatic(pet)); break;
            case BREATH:
                if(!PetTraining.breathe(owner,pet,progress.soul(ServantType.of(pet).id),false)) status(owner,"breath_fail");
                break;
            case SCOUT:
                if(pet instanceof EntityParrot) ParrotSkills.command(owner,1,(EntityParrot)pet,true);
                return;
            case EQUIP: case REMOVE:
                if(!PetGear.change(owner,pet,slot,action==REMOVE)) status(owner,"gear_fail");
                break;
            default: return;
        }
        send(owner,pet,false);
    }

    static boolean automatic(EntityLiving pet) { return pet.getEntityData().getBoolean(AUTO); }
    static int order(EntityLiving pet) { return ServantAi.stays(pet)?STAY:pet.getEntityData().getInteger(ORDER); }
    static boolean takesCombatOrders(EntityLiving pet) { return order(pet)==FOLLOW; }
    static boolean anchored(EntityLiving pet) { return order(pet)==STAY || order(pet)==GUARD; }
    static boolean canGuard(EntityLiving pet) {
        ServantType type=ServantType.of(pet);
        if(type==null) return false;
        return type.legacyAi ? pet instanceof net.minecraft.entity.monster.EntityZombie
                || pet instanceof net.minecraft.entity.monster.EntitySkeleton || pet instanceof net.minecraft.entity.monster.EntitySpider
                : VanillaServantBehavior.canAttack(pet);
    }
    static void setOrder(EntityLiving pet,int order) {
        ServantAi.setStay(pet,order==STAY);
        pet.getEntityData().setInteger(ORDER,order==STAY?FOLLOW:order);
        if(order==GUARD) pet.getEntityData().setLong(HOME,pet.getPosition().toLong());
    }
    static void guard(EntityLiving pet) {
        if(order(pet)!=GUARD || pet.ticksExisted%10!=0 || pet.isBeingRidden() || pet.getLeashed()) return;
        BlockPos home=BlockPos.fromLong(pet.getEntityData().getLong(HOME));
        EntityLivingBase current=pet.getAttackTarget();
        if(current!=null && current.isEntityAlive() && current.getDistanceSqToCenter(home)<=49 && pet.getDistanceSqToCenter(home)<=64) return;
        if(current!=null) {pet.setAttackTarget(null); pet.getNavigator().clearPath();}
        if(pet.getDistanceSqToCenter(home)>9) {
            pet.getNavigator().tryMoveToXYZ(home.getX()+.5,home.getY(),home.getZ()+.5,1);
            return;
        }
        EntityLivingBase target=pet.world.getEntitiesWithinAABB(EntityLivingBase.class,pet.getEntityBoundingBox().grow(7),
                e->e instanceof IMob && ServantAi.isAttackable(e) && e.getDistanceSqToCenter(home)<=36 && pet.canEntityBeSeen(e))
                .stream().min(Comparator.<EntityLivingBase>comparingInt(e->alreadyOn(pet,e)).thenComparingDouble(pet::getDistanceSq)).orElse(null);
        if(target!=null) {
            if(ServantType.of(pet).legacyAi) pet.setAttackTarget(target);
            else VanillaServantBehavior.order(pet,target);
        }
    }
    /** How many fellow servants already fight this enemy: guards share enemies between them. */
    private static int alreadyOn(EntityLiving pet,EntityLivingBase enemy) {
        UUID owner=Servants.ownerOf(pet);
        return pet.world.getEntitiesWithinAABB(EntityLiving.class,pet.getEntityBoundingBox().grow(16),
                other->other!=pet && other.getAttackTarget()==enemy && owner!=null && owner.equals(Servants.ownerOf(other))).size();
    }
    private static void status(EntityPlayerMP owner,String key) {
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.pet."+key),true);
    }
}
