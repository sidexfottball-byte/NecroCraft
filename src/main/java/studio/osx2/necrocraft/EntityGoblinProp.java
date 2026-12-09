package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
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

    @Override protected void entityInit() { dataManager.register(KIND, 0); }

    public int kind() { return Math.max(0, Math.min(KINDS.length - 1, dataManager.get(KIND))); }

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
        if (world.isRemote && (kind() == BRAZIER || kind() == LAMP_POST) && rand.nextInt(kind() == BRAZIER ? 3 : 10) == 0)
            world.spawnParticle(kind() == BRAZIER ? net.minecraft.util.EnumParticleTypes.FLAME : net.minecraft.util.EnumParticleTypes.SMOKE_NORMAL,
                    posX + (rand.nextDouble() - .5) * .3, posY + (kind() == BRAZIER ? 1.5 : 2.3), posZ + (rand.nextDouble() - .5) * .3, 0, .02, 0);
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

    @Override public boolean processInitialInteract(EntityPlayer player, net.minecraft.util.EnumHand hand) {
        if (kind() == STASH && hand == net.minecraft.util.EnumHand.MAIN_HAND) {
            if (!world.isRemote && !looted) {
                looted = true;
                GoblinLoot.spill(this, rand, posY < 55);
                playSound(SoundEvents.BLOCK_CHEST_OPEN, 1F, 1F);
            }
            return true;
        }
        if (kind() != PEN || hand != net.minecraft.util.EnumHand.MAIN_HAND) return false;
        if (player instanceof net.minecraft.entity.player.EntityPlayerMP && Desertion.isPen(this))
            Desertion.open((net.minecraft.entity.player.EntityPlayerMP) player, this);
        return true;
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
    }

    /** Put down by a player: a stash brought home is a piece of furniture, not a purse. */
    void emptied() { looted = true; }

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setInteger("Kind", kind());
        tag.setBoolean("Looted", looted);
    }
}

