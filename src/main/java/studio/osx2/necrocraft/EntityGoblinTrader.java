package studio.osx2.necrocraft;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/**
 * Right click opens a stall that takes and pays out gold ingots.
 * A blow ends the trading and brings the tribe down on whoever struck it.
 */
public final class EntityGoblinTrader extends EntityGoblin {
    private EntityPlayer customer;
    private long lastRareSale=Long.MIN_VALUE, lastSmelt=Long.MIN_VALUE, lastOrder=Long.MIN_VALUE;
    private int nextGreet;

    public EntityGoblinTrader(World world) { super(world); }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.24);
    }

    /** Picks no fights. */
    @Override void hunt() {}

    @Override void habits() { tasks.addTask(2, new Stall()); }

    boolean canShop(EntityPlayer player){
        return isEntityAlive()&&player.isEntityAlive()&&!player.isSpectator()&&player.world==world
                &&player.getDistanceSq(this)<=64&&!restingHere()&&!hamletSleeping()
                &&getAttackTarget()==null&&!afraid()
                // A wild trader serves anyone; a raised one serves only its master.
                &&(Servants.ownerOf(this)==null||player.getUniqueID().equals(Servants.ownerOf(this)));
    }

    @Override public boolean processInteract(EntityPlayer player, EnumHand hand) {
        if(!canShop(player)||customer!=null)return false;
        if(!world.isRemote){
            customer=player;
            player.openGui(NecroCraft.instance,GoblinShopMenu.ID,world,getEntityId(),0,0);
            if(player.openContainer instanceof GoblinShopMenu){
                perform(GREET);
                playSound(NecroSounds.GOBLIN_TRADE,.85F,1F);
                if(Servants.ownerOf(this)!=null)player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.goblin.trader_servant_hint"),true);
            } else customer=null;
        }
        return true;
    }

    public EntityPlayer getCustomer(){return customer;}
    void releaseShop(EntityPlayer player){if(customer==player)customer=null;}

    long shopNight(){return Math.floorDiv(world.getWorldTime(),24000L);}
    int rareVariant(long night){
        int n=GoblinShopMenu.RARE_VARIANTS;
        return Math.floorMod((int)Math.floorMod(night,(long)n)+getUniqueID().hashCode()%n,n);
    }
    boolean hasRare(long night){return lastRareSale<night;}
    void markRareSold(long night){lastRareSale=Math.max(lastRareSale,night);}

    boolean hasSmelt(long night){return lastSmelt<night;}
    void markSmelted(long night){lastSmelt=Math.max(lastSmelt,night);}

    boolean orderHours(){
        long tick=Math.floorMod(world.getWorldTime(),24000L);
        return tick>=13000&&tick<23000;
    }
    boolean hasOrder(long night){return lastOrder<night;}
    void markOrder(long night){lastOrder=Math.max(lastOrder,night);}

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if(lastRareSale!=Long.MIN_VALUE)tag.setLong("GoblinShopRareSale",lastRareSale);
        if(lastOrder!=Long.MIN_VALUE)tag.setLong("GoblinShopOrder",lastOrder);
        if(lastSmelt!=Long.MIN_VALUE)tag.setLong("GoblinShopSmelt",lastSmelt);
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        lastOrder=tag.hasKey("GoblinShopOrder",4)?tag.getLong("GoblinShopOrder"):Long.MIN_VALUE;
        lastSmelt=tag.hasKey("GoblinShopSmelt",4)?tag.getLong("GoblinShopSmelt"):Long.MIN_VALUE;
        lastRareSale=tag.hasKey("GoblinShopRareSale",4)?tag.getLong("GoblinShopRareSale"):Long.MIN_VALUE;
    }

    /** Stands still before a customer, and bows to whoever comes up with an emerald. */
    private class Stall extends EntityAIBase {
        Stall() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (move() == GREET) return true;
            if (customer != null) return true;
            if (restingHere()) return false;
            if (ticksExisted < nextGreet || getAttackTarget() != null) return false;
            EntityPlayer near = world.getClosestPlayerToEntity(EntityGoblinTrader.this, 5);
            return near != null && truce(near);
        }

        @Override public void startExecuting() {
            getNavigator().clearPath();
            if (customer == null && !busy()) {
                nextGreet = ticksExisted + 300;
                EntityPlayer near = world.getClosestPlayerToEntity(EntityGoblinTrader.this, 6);
                if (near != null) faceEntity(near, 180, 40);
                perform(GREET);
            }
        }

        @Override public void updateTask() {
            if (customer == null) return;
            // The window has been closed, or the customer has gone.
            if (!customer.isEntityAlive() || !(customer.openContainer instanceof GoblinShopMenu) || !canShop(customer)) customer = null;
            else {
                getNavigator().clearPath();
                getLookHelper().setLookPositionWithEntity(customer, 30, 30);
            }
        }
    }
}
