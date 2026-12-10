package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.common.util.Constants;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A furnishing of the goblins, modelled in Blockbench. A player's blow takes it down, and it goes with the player. */
public final class EntityGoblinProp extends Entity {
    /** The hung ones are placed by their hook and reach down from it; the rest stand on the ground. */
    public static final int HANGING = 0, BONES = 1, TOTEM = 2, RACK = 3, THRONE = 4, CAULDRON = 5, LOOT = 6, DRUM = 7,
            GREAT_THRONE = 8, CAGE = 9, SKULLS = 10, SCARECROW = 11, PEN = 12, LAMP_POST = 13, GOLD_PILE = 14, STASH = 15,
            BRAZIER = 16, ORE_CART = 17, MAP_TABLE = 18, BANNER_POLE = 19, RUNE_STONE = 20, BEDROLL = 21;
    public static final String[] KINDS = {"hanging", "bones", "totem", "rack", "throne", "cauldron", "loot", "drum",
            "great_throne", "cage", "skulls", "scarecrow", "pen", "lamp_post", "gold_pile", "stash", "brazier", "ore_cart", "map_table",
            "banner_pole", "rune_stone", "bedroll"};
    /** Width and height of what can be hit; for the hung ones the height goes down from the hook. */
    private static final float[][] SIZE = {{.6F, 3F}, {1F, .5F}, {.8F, 3F}, {1.6F, 1.7F}, {1.2F, 2F}, {.9F, 1.6F}, {1.1F, .6F}, {1F, 1F},
            {4.2F, 6.4F}, {1F, 3F}, {.5F, 2.4F}, {.8F, 2.4F}, {1.4F, 2F},
            {.8F, 2.9F}, {1.5F, 1F}, {1.1F, .8F}, {.9F, 1.7F}, {1.5F, 1F}, {1.3F, 1F}, {1.2F, 3.8F}, {.9F, 3.1F}, {1.2F, .45F}};
    /** A stash that was opened holds nothing more; one a player puts down is empty from the start. */
    private boolean looted;
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> LIT = EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.BOOLEAN);
    private static final int GOLD_LIMIT = 32;
    private InventoryBasic storage;
    private int gold;

    public EntityGoblinProp(World world) {
        super(world);
        setSize(.5F, .5F);
    }

    EntityGoblinProp(World world, int kind, double x, double y, double z, float yaw) {
        this(world);
        setKind(kind);
        setLocationAndAngles(x, y, z, yaw, 0);
    }

    static boolean hung(int kind) { return kind == HANGING || kind == CAGE || kind == SKULLS; }

    @Override protected void entityInit() {
        dataManager.register(KIND, 0);
        dataManager.register(LIT, true);
    }

    public int kind() { return Math.max(0, Math.min(KINDS.length - 1, dataManager.get(KIND))); }

    /** For renderers: non-toggleable furnishings keep their original emission. */
    public boolean isFurnishingLit() { return dataManager.get(LIT); }

    private void setKind(int kind) {
        dataManager.set(KIND, kind);
        reshape();
    }

    private void reshape() {
        setSize(SIZE[kind()][0], SIZE[kind()][1]);
        setPosition(posX, posY, posZ);
    }

    @Override public void setPosition(double x, double y, double z) {
        posX = x;
        posY = y;
        posZ = z;
        // not yet built while the parent class sets its first position
        double half = width / 2, base = dataManager != null && hung(kind()) ? y - height : y;
        setEntityBoundingBox(new AxisAlignedBB(x - half, base, z - half, x + half, base + height, z + half));
    }

    @Override public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (KIND.equals(key)) reshape();
    }

    @Override public void onUpdate() {
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        if (world.isRemote && (kind() == BRAZIER || kind() == LAMP_POST) && isFurnishingLit()
                && rand.nextInt(kind() == BRAZIER ? 3 : 10) == 0)
            world.spawnParticle(kind() == BRAZIER ? net.minecraft.util.EnumParticleTypes.FLAME : net.minecraft.util.EnumParticleTypes.SMOKE_NORMAL,
                    posX + (rand.nextDouble() - .5) * .3, posY + (kind() == BRAZIER ? .79 : 2.3), posZ + (rand.nextDouble() - .5) * .3, 0, .02, 0);
        // whatever it hung from is gone: it comes down
        if (world.isRemote || !hung(kind()) || ticksExisted % 20 != 19) return;
        BlockPos hold = new BlockPos(posX, posY, posZ);
        if (world.isBlockLoaded(hold) && world.isAirBlock(hold) && world.isAirBlock(hold.down())) {
            entityDropItem(item(), 0);
            setDead();
        }
    }

    private ItemStack item() { return new ItemStack(GoblinDecor.PROP, 1, kind()); }

    @Override public ItemStack getPickedResult(RayTraceResult target) { return item(); }

    @Override public boolean canBeCollidedWith() { return !isDead; }

    @Override public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (hand != EnumHand.MAIN_HAND || isDead) return false;
        if (kind() >= LAMP_POST) {
            if (player.isSpectator()) return false;
            if (world.isRemote) return true;
            switch (kind()) {
                case LAMP_POST:
                case BRAZIER:
                    boolean lit = !isFurnishingLit();
                    dataManager.set(LIT, lit);
                    playSound(lit ? SoundEvents.ITEM_FLINTANDSTEEL_USE : SoundEvents.BLOCK_FIRE_EXTINGUISH, .65F, 1F);
                    GoblinFurnishingUses.message(player, lit ? "light.on" : "light.off");
                    return true;
                case STASH:
                    if (looted) {
                        player.displayGUIChest(storage());
                        return true;
                    }
                    // Never turn an unopened wild stash into a renewed loot source.
                    looted = true;
                    GoblinLoot.spill(this, rand, posY < 55);
                    playSound(SoundEvents.BLOCK_CHEST_OPEN, 1F, 1F);
                    return true;
                case ORE_CART:
                    player.displayGUIChest(storage());
                    return true;
                case GOLD_PILE:
                    interactWithGold(player);
                    return true;
                case MAP_TABLE:
                    GoblinFurnishingUses.useMapTable(this, player);
                    return true;
                case BANNER_POLE:
                    GoblinFurnishingUses.markBanner(this, player);
                    return true;
                case RUNE_STONE:
                    GoblinFurnishingUses.touchRunes(player);
                    return true;
                case BEDROLL:
                    GoblinFurnishingUses.useBedroll(this, player);
                    return true;
                default:
                    return false;
            }
        }
        if (kind() != PEN) return false;
        if (player instanceof net.minecraft.entity.player.EntityPlayerMP && Desertion.isPen(this))
            Desertion.open((net.minecraft.entity.player.EntityPlayerMP) player, this);
        return true;
    }

    private InventoryBasic storage() {
        if (storage == null) {
            final String key = kind() == ORE_CART ? "inventory.cart" : "inventory.stash";
            storage = new InventoryBasic(GoblinFurnishingUses.KEY + key, false, 9) {
                @Override public boolean isUsableByPlayer(EntityPlayer player) {
                    return !isDead && player.world == world && player.getDistanceSq(EntityGoblinProp.this) <= 64.0;
                }
            };
        }
        return storage;
    }

    private void interactWithGold(EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        if (held.getItem() == Items.GOLD_INGOT) {
            if (gold >= GOLD_LIMIT) {
                GoblinFurnishingUses.message(player, "gold.full");
                return;
            }
            // The visible pile is decorative; only gold actually added by a player is withdrawable.
            held.shrink(1);
            ++gold;
            playSound(SoundEvents.ENTITY_ITEM_PICKUP, .65F, .85F);
            GoblinFurnishingUses.message(player, "gold.deposited", gold, GOLD_LIMIT);
        } else if (held.isEmpty() && gold > 0) {
            --gold;
            GoblinFurnishingUses.giveOrDrop(player, new ItemStack(Items.GOLD_INGOT));
            GoblinFurnishingUses.message(player, "gold.withdrawn", gold);
        } else {
            GoblinFurnishingUses.message(player, "gold.count", gold, GOLD_LIMIT);
        }
    }

    private void dropStoredItems() {
        if (storage != null) {
            for (int slot = 0; slot < storage.getSizeInventory(); ++slot) {
                ItemStack stack = storage.removeStackFromSlot(slot);
                if (!stack.isEmpty()) entityDropItem(stack, .2F);
            }
        }
        if (gold > 0) {
            int amount = gold;
            gold = 0;
            entityDropItem(new ItemStack(Items.GOLD_INGOT, amount), .2F);
        }
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (world.isRemote || isDead || !(source.getTrueSource() instanceof EntityPlayer)) return false;
        // the cage of a prisoner is opened, not broken up
        if (Desertion.isPen(this)) {
            if (source.getTrueSource() instanceof net.minecraft.entity.player.EntityPlayerMP)
                Desertion.open((net.minecraft.entity.player.EntityPlayerMP) source.getTrueSource(), this);
            return true;
        }
        playSound(SoundEvents.ENTITY_ARMORSTAND_BREAK, 1F, .8F);
        EntityPlayer player = (EntityPlayer) source.getTrueSource();
        dropStoredItems();
        if (!player.isCreative()) {
            // dropped at the player's feet if it hung out of reach
            net.minecraft.entity.item.EntityItem drop = entityDropItem(item(), 0);
            if (drop != null && hung(kind())) drop.setPosition(posX, getEntityBoundingBox().minY + .2, posZ);
        }
        setDead();
        return true;
    }

    @SideOnly(Side.CLIENT)
    @Override public AxisAlignedBB getRenderBoundingBox() { return getEntityBoundingBox().grow(2, 4, 2); }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {
        setKind(tag.getInteger("Kind"));
        looted = tag.getBoolean("Looted");
        // Legacy lamps and braziers have no light flag and start lit.
        dataManager.set(LIT, !tag.hasKey("FurnishingLit", Constants.NBT.TAG_BYTE) || tag.getBoolean("FurnishingLit"));
        gold = kind() == GOLD_PILE ? Math.max(0, Math.min(GOLD_LIMIT, tag.getInteger("StoredGold"))) : 0;
        storage = null;
        if ((kind() == ORE_CART || kind() == STASH) && tag.hasKey("FurnishingItems", Constants.NBT.TAG_LIST)) {
            NBTTagList items = tag.getTagList("FurnishingItems", Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < items.tagCount(); i++) {
                NBTTagCompound entry = items.getCompoundTagAt(i);
                int slot = entry.getByte("Slot") & 255;
                if (slot < storage().getSizeInventory()) storage().setInventorySlotContents(slot, new ItemStack(entry));
            }
        }
    }

    /** Put down by a player: a stash brought home is a piece of furniture, not a purse. */
    void emptied() { looted = true; }

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setInteger("Kind", kind());
        tag.setBoolean("Looted", looted);
        if (kind() == LAMP_POST || kind() == BRAZIER) tag.setBoolean("FurnishingLit", isFurnishingLit());
        if (kind() == GOLD_PILE && gold > 0) tag.setInteger("StoredGold", gold);
        if (storage != null && !storage.isEmpty()) {
            NBTTagList items = new NBTTagList();
            for (int i = 0; i < storage.getSizeInventory(); i++) {
                ItemStack stack = storage.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                NBTTagCompound entry = stack.writeToNBT(new NBTTagCompound());
                entry.setByte("Slot", (byte) i);
                items.appendTag(entry);
            }
            tag.setTag("FurnishingItems", items);
        }
    }
}

