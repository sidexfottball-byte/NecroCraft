package studio.osx2.necrocraft;

import net.minecraft.entity.IMerchant;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;

/**
 * The trader does not look for a fight: right click opens the stall, where hides and gold go for emeralds and emeralds
 * for rare things. A blow ends the trading and brings the tribe down on whoever struck it.
 */
public final class EntityGoblinTrader extends EntityGoblin implements IMerchant {
    private EntityPlayer customer;
    private MerchantRecipeList wares;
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

    @Override public boolean processInteract(EntityPlayer player, EnumHand hand) {
        if (!isEntityAlive() || getAttackTarget() != null || afraid() || customer != null || Servants.ownerOf(this) != null) return false;
        if (!world.isRemote) {
            setCustomer(player);
            perform(GREET);
            playSound(NecroSounds.GOBLIN_TRADE, 1F, 1F);
            player.displayVillagerTradeGui(this);
        }
        return true;
    }

    private static MerchantRecipe offer(ItemStack price, ItemStack ware, int times) {
        return new MerchantRecipe(price, ItemStack.EMPTY, ware, 0, times);
    }

    @Override public MerchantRecipeList getRecipes(EntityPlayer player) {
        if (wares == null) {
            wares = new MerchantRecipeList();
            wares.add(offer(new ItemStack(Items.LEATHER, 8), new ItemStack(Items.EMERALD), 16));
            wares.add(offer(new ItemStack(Items.GOLD_NUGGET, 18), new ItemStack(Items.EMERALD), 16));
            wares.add(offer(new ItemStack(Items.EMERALD, 2), new ItemStack(Items.EXPERIENCE_BOTTLE, 3), 8));
            wares.add(offer(new ItemStack(Items.EMERALD, 5), new ItemStack(Items.ENDER_PEARL, 2), 4));
            wares.add(offer(new ItemStack(Items.EMERALD, 7), new ItemStack(Items.NAME_TAG), 2));
            wares.add(offer(new ItemStack(Items.EMERALD, 8), new ItemStack(Items.SADDLE), 1));
            wares.add(offer(new ItemStack(Items.EMERALD, 10), new ItemStack(Items.GOLDEN_APPLE), 3));
            wares.add(offer(new ItemStack(Items.EMERALD, 14), new ItemStack(Items.DIAMOND), 3));
        }
        return wares;
    }

    @Override public void useRecipe(MerchantRecipe recipe) {
        recipe.incrementToolUses();
        playSound(NecroSounds.GOBLIN_LAUGH, .8F, 1.1F);
    }

    @Override public void setCustomer(EntityPlayer player) { customer = player; }

    @Override public EntityPlayer getCustomer() { return customer; }

    @Override public void setRecipes(MerchantRecipeList list) {}

    @Override public void verifySellingItem(ItemStack stack) {}

    @Override public World getWorld() { return world; }

    @Override public BlockPos getPos() { return new BlockPos(this); }

    @Override public ITextComponent getDisplayName() { return super.getDisplayName(); }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (wares != null) tag.setTag("Wares", wares.getRecipiesAsTags());
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("Wares", 10)) wares = new MerchantRecipeList(tag.getCompoundTag("Wares"));
    }

    /** Stands still before a customer, and bows to whoever comes up with an emerald. */
    private class Stall extends EntityAIBase {
        Stall() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (move() == GREET) return true;
            if (customer != null) return true;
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
            if (!customer.isEntityAlive() || customer.openContainer == customer.inventoryContainer || getDistance(customer) > 8) customer = null;
            else {
                getNavigator().clearPath();
                getLookHelper().setLookPositionWithEntity(customer, 30, 30);
            }
        }
    }
}
