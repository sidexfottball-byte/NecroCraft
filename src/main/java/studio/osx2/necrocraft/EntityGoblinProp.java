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
    private static final DataParameter<Integer> BANNER_PATTERN = EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> BANNER_DYE = EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> LIT = EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.BOOLEAN);
    // Stable server-assigned slots: rebuilding the passenger list on clients must not shuffle riders.
    private static final java.util.List<DataParameter<Integer>> GREAT_SEATS = java.util.Arrays.asList(
            EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT),
            EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT),
            EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT));
    private static final double[] GREAT_SEAT_SIDE = {0, -.95, .95};
    private final int[] facingInitialized = {-1, -1, -1};
    private static final int GOLD_LIMIT = 32;
    private GoblinCauldron cauldron;
    GoblinCauldron kitchen() {
        if (cauldron == null) cauldron = new GoblinCauldron();
        return cauldron;
    }
    private InventoryBasic storage;
    private static final DataParameter<Integer> STORED_GOLD = EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT);

    private static final DataParameter<ItemStack> DOMESTIC_ITEM =
            EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.ITEM_STACK);
    private static final DataParameter<Integer> CAGE_TORCH =
            EntityDataManager.createKey(EntityGoblinProp.class, DataSerializers.VARINT);
    private static final byte TROPHY_MOVE=71;
    private int lastTrophyMove=-1000;
    private long nextTrophyMove;

    public ItemStack domesticDisplay() {return dataManager.get(DOMESTIC_ITEM);}
    void setDomesticDisplay(ItemStack stack) {dataManager.set(DOMESTIC_ITEM,stack);}
    public int cageTorchKind() {return dataManager.get(CAGE_TORCH);}
    void setCageTorchKind(int kind) {dataManager.set(CAGE_TORCH,Math.max(0,Math.min(2,kind)));}
    public ItemStack cageTorchVisual() {
        int kind=cageTorchKind();
        return kind==0?ItemStack.EMPTY:new ItemStack(kind==2?GoblinDecor.ROOM_TORCH:net.minecraft.init.Blocks.TORCH);
    }
    void setCageLit(boolean lit) {dataManager.set(LIT,lit);}
    boolean swingTrophy() {
        long now=world.getTotalWorldTime();
        if(world.isRemote || now<nextTrophyMove)return false;
        nextTrophyMove=now+36;
        world.setEntityState(this,TROPHY_MOVE);
        return true;
    }
    public float trophySwing(float partial) {
        float age=ticksExisted-lastTrophyMove+partial;
        return age<0 || age>30?0F:(float)(Math.sin(age*.46F)*13.5F*(1F-age/30F));
    }

    public int storedGold() { return dataManager.get(STORED_GOLD); }

    private void setStoredGold(int amount) { dataManager.set(STORED_GOLD, Math.max(0, Math.min(GOLD_LIMIT, amount))); }
    private Entity throneRider;
    private static final byte DRUM_HIT = 70;
    private long nextDrumHit;
    private int lastDrumStrike = -1000;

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
        dataManager.register(BANNER_PATTERN, 0);
        dataManager.register(BANNER_DYE, 0);
        dataManager.register(LIT, true);
        for (DataParameter<Integer> key : GREAT_SEATS) dataManager.register(key, -1);
        dataManager.register(STORED_GOLD, 0);
        dataManager.register(DOMESTIC_ITEM,ItemStack.EMPTY);
        dataManager.register(CAGE_TORCH,0);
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
        else {
            int seat = GREAT_SEATS.indexOf(key);
            if (seat >= 0 && facingInitialized != null) facingInitialized[seat] = -1;
        }
    }

    @Override public void onUpdate() {
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        GoblinDomesticProps.tick(this);
        if(world.isRemote && kind()==CAGE && cageTorchKind()>0 && isFurnishingLit() && rand.nextInt(7)==0)
            {
                double turn=Math.toRadians(180F-rotationYaw);
                world.spawnParticle(net.minecraft.util.EnumParticleTypes.FLAME,
                        posX+.23*Math.cos(turn)+.24*Math.sin(turn),posY-1.93D,
                        posZ-.23*Math.sin(turn)+.24*Math.cos(turn),0,.012,0);
            }
        if (!world.isRemote && kind() == CAULDRON && cauldron != null) cauldron.tick(this);
        if (world.isRemote && (kind() == BRAZIER || kind() == LAMP_POST) && isFurnishingLit()
                && rand.nextInt(kind() == BRAZIER ? 3 : 10) == 0)
            world.spawnParticle(kind() == BRAZIER ? net.minecraft.util.EnumParticleTypes.FLAME : net.minecraft.util.EnumParticleTypes.SMOKE_NORMAL,
                    posX + (rand.nextDouble() - .5) * .3, posY + (kind() == BRAZIER ? .79 : 2.3), posZ + (rand.nextDouble() - .5) * .3, 0, .02, 0);
        if (!world.isRemote && kind() == GREAT_THRONE && !getPassengers().isEmpty()
                && ticksExisted % 5 == 0 && kingInSeat()) removePassengers();
        // whatever it hung from is gone: it comes down
        // (The cage the king threw stands on the ground on its own, and is never picked up.)
        if (world.isRemote || !hung(kind()) || ticksExisted % 20 != 19 || getEntityData().hasKey(EntityGoblinKing.THROWN_CAGE)) return;
        BlockPos hold = new BlockPos(posX, posY, posZ);
        if (world.isBlockLoaded(hold) && world.isAirBlock(hold) && world.isAirBlock(hold.down())) {
            GoblinCageLamp.spill(this);
            entityDropItem(item(), 0);
            setDead();
        }
    }

    public int bannerPattern() { return dataManager.get(BANNER_PATTERN); }
    public int bannerDye() { return dataManager.get(BANNER_DYE); }
    void setBannerPattern(int pattern) {
        if (kind() == BANNER_POLE && !world.isRemote && pattern >= 0 && pattern < GoblinBannerMenu.PATTERN_COUNT)
            dataManager.set(BANNER_PATTERN, pattern);
    }
    void readBanner(NBTTagCompound tag) {
        if (kind() != BANNER_POLE || tag == null) return;
        int p = tag.getInteger("BannerPattern"), d = tag.getInteger("BannerDye");
        dataManager.set(BANNER_PATTERN, p >= 0 && p < GoblinBannerMenu.PATTERN_COUNT ? p : 0);
        dataManager.set(BANNER_DYE, d >= 0 && d <= 16 ? d : 0);
    }
    private void saveBanner(NBTTagCompound tag) {
        tag.setInteger("BannerPattern", bannerPattern());
        tag.setInteger("BannerDye", bannerDye());
    }
    private ItemStack item() {
        ItemStack stack = new ItemStack(GoblinDecor.PROP, 1, kind());
        if (kind() == BANNER_POLE && (bannerPattern() != 0 || bannerDye() != 0)) {
            NBTTagCompound tag = new NBTTagCompound();
            saveBanner(tag);
            stack.setTagCompound(tag);
        }
        return stack;
    }

    @Override public ItemStack getPickedResult(RayTraceResult target) { return item(); }

    @Override public boolean canBeCollidedWith() { return !isDead; }
    // Hung props are anchored at the ceiling. Test visibility at their hanging body,
    // not in the supporting solid block above it.
    @Override public float getEyeHeight() { return hung(kind()) ? -.58F*height : super.getEyeHeight(); }


    private boolean isThrone() { return kind() == THRONE || kind() == GREAT_THRONE; }

    private float seatScale() { return kind() == GREAT_THRONE ? EntityGoblinKing.THRONE_SIZE : 1F; }

    /** The king's own seated animation is not a riding entity. Keep his chair clear when he is sitting. */
    private boolean kingInSeat() {
        return !world.getEntitiesWithinAABB(EntityGoblinKing.class, getEntityBoundingBox(), king ->
                king.isEntityAlive() && king.seated() && Math.abs(king.posY - posY) < 1.5
                        && king.getDistanceSq(posX, king.posY, posZ) <= 2.25).isEmpty();
    }

    // Only the throne model scales; the player's hip height stays the same on both chairs.
    @Override public double getMountedYOffset() {
        return isThrone() ? (8.99 * seatScale() - 12.0) / 16.0 + .35 : super.getMountedYOffset();
    }

    private int greatSeatOf(Entity passenger) {
        for (int i = 0; i < GREAT_SEATS.size(); ++i)
            if (dataManager.get(GREAT_SEATS.get(i)) == passenger.getEntityId()) return i;
        return -1;
    }

    private int openGreatSeat() {
        for (int i = 0; i < GREAT_SEATS.size(); ++i)
            if (dataManager.get(GREAT_SEATS.get(i)) == -1) return i;
        return -1;
    }

    @Override protected boolean canFitPassenger(Entity passenger) {
        if (kind() != GREAT_THRONE) return super.canFitPassenger(passenger);
        return passenger instanceof EntityPlayer && getPassengers().size() < GREAT_SEATS.size()
                && openGreatSeat() >= 0;
    }

    @Override protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!world.isRemote && kind() == GREAT_THRONE && greatSeatOf(passenger) < 0) {
            int seat = openGreatSeat();
            if (seat >= 0) dataManager.set(GREAT_SEATS.get(seat), passenger.getEntityId());
        }
    }

    @Override public void updatePassenger(Entity passenger) {
        if (!isThrone()) {
            super.updatePassenger(passenger);
            return;
        }
        if (!isPassenger(passenger)) return;
        boolean great = kind() == GREAT_THRONE;
        int seat = great ? greatSeatOf(passenger) : 0;
        // The metadata packet may follow the mount packet on a client. Never stack riders in the meantime.
        if (seat < 0) return;
        double direction = Math.toRadians(rotationYaw);
        double forward = great ? .70 : .06;
        double lateral = great ? GREAT_SEAT_SIDE[seat] : 0;
        passenger.setPosition(posX - Math.sin(direction) * forward + Math.cos(direction) * lateral,
                posY + getMountedYOffset() + passenger.getYOffset(),
                posZ + Math.cos(direction) * forward + Math.sin(direction) * lateral);
        if (great ? facingInitialized[seat] != passenger.getEntityId() : throneRider != passenger) {
            if (great) facingInitialized[seat] = passenger.getEntityId();
            else throneRider = passenger;
            // Face out of the chair once on entering, without locking the player's view.
            passenger.rotationYaw = passenger.prevRotationYaw = rotationYaw;
            if (passenger instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) passenger;
                player.renderYawOffset = player.prevRenderYawOffset = rotationYaw;
                player.rotationYawHead = player.prevRotationYawHead = rotationYaw;
            }
        }
    }

    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (throneRider == passenger) throneRider = null;
        if (!world.isRemote && kind() == GREAT_THRONE) {
            int seat = greatSeatOf(passenger);
            if (seat >= 0) {
                dataManager.set(GREAT_SEATS.get(seat), -1);
                facingInitialized[seat] = -1;
            }
        }
    }

    @Override public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (hand != EnumHand.MAIN_HAND || isDead) return false;
        if (GoblinDomesticProps.handles(kind())) return GoblinDomesticProps.interact(this,player);
        if (GoblinTrophyUses.use(this,player,hand)) return true;
        if (kind()==CAGE) return GoblinCageLamp.use(this,player);
        if (kind() == CAULDRON) {
            if (player.isSpectator()) return false;
            if (!world.isRemote) {
                ItemStack held = player.getHeldItemMainhand();
                if (held.getItem() == net.minecraft.init.Items.BOOK || (held.isEmpty() && player.isSneaking()))
                    player.openGui(NecroCraft.instance, GoblinKitchenMenu.ID, world, getEntityId(), 0, 0);
                else kitchen().use(this, player);
            }
            return true;
        }
        if (kind() == DRUM) {
            if (player.isSpectator()) return false;
            if (!world.isRemote && world.getTotalWorldTime() >= nextDrumHit) {
                nextDrumHit = world.getTotalWorldTime() + 24;
                world.setEntityState(this, DRUM_HIT);
                playSound(SoundEvents.BLOCK_NOTE_BASEDRUM, 1F, .72F + rand.nextFloat() * .10F);
                GoblinWarDrum.heard(this);
            }
            return true;
        }
        if (isThrone()) {
            if (player.isSpectator() || player.isSneaking() || player.isRiding()) return false;
            if (!world.isRemote && (kind() != GREAT_THRONE || !kingInSeat())) player.startRiding(this);
            return true;
        }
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
                    if (player.isSneaking()) {
                        BlockPos rail = getPosition();
                        if (!EntityGoblinRailCart.onRail(world,rail)) rail = rail.down();
                        if (!EntityGoblinRailCart.onRail(world,rail)) {
                            GoblinFurnishingUses.message(player,"cart.need_track");
                            return true;
                        }
                        if (EntityGoblinRailCart.occupied(world,rail,this)) {
                            GoblinFurnishingUses.message(player,"cart.track_busy");
                            return true;
                        }
                        EntityGoblinRailCart cart = EntityGoblinRailCart.at(world,rail,rotationYaw);
                        for (int i=0;i<storage().getSizeInventory();i++)
                            cart.setInventorySlotContents(i,storage().getStackInSlot(i).copy());
                        if (world.spawnEntity(cart)) {
                            storage().clear();
                            setDead();
                            cart.push(player);
                        }
                        return true;
                    }
                    player.displayGUIChest(storage());
                    return true;
                case GOLD_PILE:
                    interactWithGold(player);
                    return true;
                case MAP_TABLE:
                    if (!player.isSneaking() || !GoblinFurnishingUses.mapTableShortcut(this, player))
                        player.openGui(NecroCraft.instance, GoblinCartographyMenu.ID, world, getEntityId(), 0, 0);
                    return true;
                case BANNER_POLE:
                    ItemStack dye = player.getHeldItemMainhand();
                    if (dye.getItem() == net.minecraft.init.Items.DYE) {
                        int tint = dye.getMetadata() + 1;
                        if (tint >= 1 && tint <= 16 && tint != bannerDye()) {
                            dataManager.set(BANNER_DYE, tint);
                            if (!player.isCreative()) dye.shrink(1);
                            GoblinFurnishingUses.message(player, "banner.dyed");
                        }
                    } else player.openGui(NecroCraft.instance, GoblinBannerMenu.ID, world, getEntityId(), 0, 0);
                    return true;
                case RUNE_STONE:
                    GoblinFurnishingUses.touchRunes(player, this);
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

    @Override public void handleStatusUpdate(byte id) {
        if (id == DRUM_HIT) lastDrumStrike = ticksExisted;
        else if(id==TROPHY_MOVE) lastTrophyMove=ticksExisted;
        else super.handleStatusUpdate(id);
    }

    /** Client model-unit deflection; the save contains no animation or cooldown. */
    public float drumDeflection(float partial) {
        float ticks = ticksExisted - lastDrumStrike + partial;
        if (ticks < 0 || ticks >= 12) return 0;
        float fade = 1 - ticks / 12;
        return -.48F * fade * fade * (float) Math.cos(ticks * 1.28F);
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
        int gold = storedGold();
        if (held.getItem() == Items.GOLD_INGOT) {
            if (gold >= GOLD_LIMIT) {
                GoblinFurnishingUses.message(player, "gold.full");
                return;
            }
            // Only deposited gold is withdrawable. The client shows its current volume.
            held.shrink(1);
            setStoredGold(++gold);
            playSound(SoundEvents.ENTITY_ITEM_PICKUP, .65F, .85F);
            GoblinFurnishingUses.message(player, "gold.deposited", gold, GOLD_LIMIT);
        } else if (held.isEmpty() && gold > 0) {
            setStoredGold(--gold);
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
        int amount = storedGold();
        if (amount > 0) {
            setStoredGold(0);
            entityDropItem(new ItemStack(Items.GOLD_INGOT, amount), .2F);
        }
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (world.isRemote || isDead || !(source.getTrueSource() instanceof EntityPlayer)) return false;
        // The cage the goblin king threw: three blows break it, and nothing is left to take.
        if (getEntityData().hasKey(EntityGoblinKing.THROWN_CAGE)) {
            int blows = getEntityData().getInteger(EntityGoblinKing.THROWN_CAGE) + 1;
            getEntityData().setInteger(EntityGoblinKing.THROWN_CAGE, blows);
            playSound(SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, 1F, 1.2F);
            if (blows >= 3) {
                playSound(SoundEvents.ENTITY_ZOMBIE_BREAK_DOOR_WOOD, 1F, 1F);
                setDead();
            }
            return true;
        }
        // the cage of a prisoner is opened, not broken up
        if (Desertion.isPen(this)) {
            if (source.getTrueSource() instanceof net.minecraft.entity.player.EntityPlayerMP)
                Desertion.open((net.minecraft.entity.player.EntityPlayerMP) source.getTrueSource(), this);
            return true;
        }
        EntityPlayer player = (EntityPlayer) source.getTrueSource();
        if(!GoblinDomesticProps.mayBreak(this,player))return false;
        GoblinDomesticProps.dropContents(this);
        GoblinCageLamp.spill(this);
        if (isThrone()) removePassengers();
        playSound(SoundEvents.ENTITY_ARMORSTAND_BREAK, 1F, .8F);
        if (kind() == CAULDRON && cauldron != null) cauldron.spill(this);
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
        readBanner(tag);
        looted = tag.getBoolean("Looted");
        cauldron = kind() == CAULDRON ? GoblinCauldron.load(tag) : null;
        // Legacy lamps and braziers have no light flag and start lit.
        dataManager.set(LIT, !tag.hasKey("FurnishingLit", Constants.NBT.TAG_BYTE) || tag.getBoolean("FurnishingLit"));
        setStoredGold(kind() == GOLD_PILE ? tag.getInteger("StoredGold") : 0);
        if(kind()==CAGE) setCageTorchKind(tag.getInteger("CageTorch"));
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
        if (kind() == BANNER_POLE) saveBanner(tag);
        tag.setBoolean("Looted", looted);
        if (kind() == CAULDRON && cauldron != null) cauldron.save(tag);
        if (kind() == LAMP_POST || kind() == BRAZIER || kind()==CAGE) tag.setBoolean("FurnishingLit", isFurnishingLit());
        if (kind()==CAGE && cageTorchKind()!=0) tag.setInteger("CageTorch",cageTorchKind());
        if (kind() == GOLD_PILE && storedGold() > 0) tag.setInteger("StoredGold", storedGold());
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

