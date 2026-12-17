package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionUtils;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.EnumDifficulty;

import javax.annotation.Nullable;
import java.util.Random;

public final class QueenMarker extends Entity {
    public static final int HEALING_HITS = 5;
    public static final int HATCH_ANIMATION_TICKS = 18;
    public static final double HANGING_LIFT = .36;
    static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "queen_marker");
    private static final DataParameter<Integer> BOSS = EntityDataManager.createKey(QueenMarker.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> TARGET = EntityDataManager.createKey(QueenMarker.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> HEALING = EntityDataManager.createKey(QueenMarker.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> HITS = EntityDataManager.createKey(QueenMarker.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> HITS_TAKEN = EntityDataManager.createKey(QueenMarker.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> HATCH_AT = EntityDataManager.createKey(QueenMarker.class, DataSerializers.VARINT);
    private static final DataParameter<Float> ANCHOR_HEIGHT = EntityDataManager.createKey(QueenMarker.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> CAN_HATCH = EntityDataManager.createKey(QueenMarker.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> CAVE_HATCHLING = EntityDataManager.createKey(QueenMarker.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> LOOT = EntityDataManager.createKey(QueenMarker.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> BROOD = EntityDataManager.createKey(QueenMarker.class, DataSerializers.BOOLEAN);
    private EntitySpiderQueen owner;
    private EntityPlayerMP victim;
    private boolean themedBrood;
    private boolean wallBrood;
    @Nullable private BlockPos nestEntrance;
    @Nullable private BlockPos lootEntrance;
    @Nullable private BlockPos broodFloor;
    private boolean themedFixture;
    private int lairRoom;
    private long expires;

    public QueenMarker(World world) {
        super(world);
        setSize(.82F, 1.13F);
        setNoGravity(true);
        noClip = true;
    }

    static QueenMarker cocoon(EntitySpiderQueen queen, BlockPos pos, int duration, boolean themed) {
        QueenMarker marker = new QueenMarker(queen.world);
        marker.owner = queen;
        marker.themedBrood = themed;
        int ceiling = ceilingHeight(queen.world, pos);
        marker.prepareEgg(pos, duration, ceiling, ceiling > 0 ? HANGING_LIFT : 0);
        return marker;
    }

    static QueenMarker wallEgg(EntitySpiderQueen queen,BlockPos pos,int duration) {
        QueenMarker marker=cocoon(queen,pos,duration,false);
        marker.wallBrood=true;
        return marker;
    }

    @Nullable
    static QueenMarker lootCocoon(WorldServer world, BlockPos entrance, BlockPos pos, double desiredLift) {
        return fixture(world,entrance,pos,desiredLift,false,true,false);
    }

    @Nullable
    static QueenMarker fixture(WorldServer world, BlockPos entrance, BlockPos pos, double desiredLift,
                               boolean themed, boolean loot, boolean cave) {
        int ceiling = ceilingHeight(world, pos);
        if (ceiling < 4) return null;
        QueenMarker marker = new QueenMarker(world);
        marker.lootEntrance = entrance;
        marker.themedFixture = themed;
        marker.broodFloor = loot ? null : pos;
        marker.dataManager.set(LOOT, loot);
        marker.dataManager.set(BROOD, !loot);
        marker.dataManager.set(CAVE_HATCHLING, cave);
        marker.prepareEgg(pos, 0, ceiling, Math.min(desiredLift, ceiling - 2.5));
        marker.expires = 0;
        AxisAlignedBB occupied = marker.getEntityBoundingBox().grow(.35, .10, .35);
        if (!world.getCollisionBoxes(marker, occupied).isEmpty() || LairDecor.overlapsHeap(world, occupied)
                || !world.getEntitiesWithinAABB(QueenMarker.class, occupied).isEmpty()) return null;
        return marker;
    }

    @Nullable
    static QueenMarker lairEgg(WorldServer world, BlockPos entrance, int room, BlockPos pos, int duration, boolean cave, double lift) {
        int ceiling = ceilingHeight(world, pos);
        if (ceiling == 0) return null;
        double hangingHeight = Math.min(lift, ceiling - 2.7);
        QueenMarker marker = new QueenMarker(world);
        marker.nestEntrance = entrance;
        marker.lairRoom = room;
        marker.dataManager.set(CAVE_HATCHLING, cave);
        marker.prepareEgg(pos, duration, ceiling, hangingHeight);
        if (LairDecor.overlapsHeap(world, marker.getEntityBoundingBox().grow(.25))) return null;
        return marker;
    }

    private void prepareEgg(BlockPos pos, int duration, int ceiling, double lift) {
        expires = world.getTotalWorldTime() + duration;
        dataManager.set(HATCH_AT, (int) expires);
        dataManager.set(ANCHOR_HEIGHT, (float) (ceiling - lift));
        setPosition(pos.getX() + .5, pos.getY() + lift, pos.getZ() + .5);
    }

    private static int ceilingHeight(World world, BlockPos floor) {
        for (int height = 1; height <= 24 && floor.getY() + height < world.getHeight(); height++) {
            BlockPos above = floor.up(height);
            if (world.getBlockState(above).isSideSolid(world, above, EnumFacing.DOWN)) {
                return height >= 3 ? height : 0;
            }
            if (!world.isAirBlock(above)) return 0;
        }
        return 0;
    }

    static QueenMarker thread(EntitySpiderQueen queen, EntityPlayerMP target) {
        QueenMarker marker = new QueenMarker(queen.world);
        marker.owner = queen;
        marker.victim = target;
        marker.setSize(.72F, .95F);
        marker.expires = queen.world.getTotalWorldTime() + QueenPose.HARPOON.bossTicks() + 3;
        marker.dataManager.set(BOSS, queen.getEntityId());
        marker.dataManager.set(TARGET, target.getEntityId());
        marker.trackThread();
        return marker;
    }

    static QueenMarker healing(EntitySpiderQueen queen) {
        QueenMarker marker = new QueenMarker(queen.world);
        marker.owner = queen;
        marker.dataManager.set(HEALING, true);
        marker.dataManager.set(HITS, HEALING_HITS);
        marker.setPosition(queen.posX, queen.posY, queen.posZ);
        return marker;
    }

    @Override protected void entityInit() {
        dataManager.register(BOSS, -1);
        dataManager.register(TARGET, -1);
        dataManager.register(HEALING, false);
        dataManager.register(HITS, 0);
        dataManager.register(HITS_TAKEN, 0);
        dataManager.register(HATCH_AT, 0);
        dataManager.register(ANCHOR_HEIGHT, 0F);
        dataManager.register(CAN_HATCH, false);
        dataManager.register(CAVE_HATCHLING, true);
        dataManager.register(LOOT, false);
        dataManager.register(BROOD, false);
    }

    @Override public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (HEALING.equals(key) && isHealing()) {
            setSize(6.4F, 5.4F);
            setPosition(posX, posY, posZ);
        } else if (TARGET.equals(key) && isThread()) {
            setSize(.72F, .95F);
        } else if (LOOT.equals(key) && isLootCocoon()) {
            setSize(1.51F, 2.05F);
            setPosition(posX, posY, posZ);
        }
    }

    public boolean isHealing() { return dataManager.get(HEALING); }
    public boolean isLootCocoon() { return dataManager.get(LOOT); }
    public int hitsLeft() { return dataManager.get(HITS); }
    public int hitsTaken() { return dataManager.get(HITS_TAKEN); }
    public boolean isThread() { return dataManager.get(TARGET) >= 0; }
    public float anchorHeight() { return dataManager.get(ANCHOR_HEIGHT); }
    public boolean canHatch() { return dataManager.get(CAN_HATCH); }
    public boolean caveHatchling() { return dataManager.get(CAVE_HATCHLING); }
    int lairRoom() { return lairRoom; }
    @Nullable BlockPos nestEntrance() { return nestEntrance; }
    public float hatchProgress(float partial) {
        if (isLootCocoon() || dataManager.get(BROOD) && !canHatch()) return 0;
        int ticksLeft = dataManager.get(HATCH_AT) - (int) world.getTotalWorldTime();
        return MathHelper.clamp(1 - (ticksLeft - partial) / HATCH_ANIMATION_TICKS, 0, 1);
    }
    @Nullable public Entity origin() { return world.getEntityByID(dataManager.get(BOSS)); }
    @Nullable public Entity end() { return world.getEntityByID(dataManager.get(TARGET)); }
    @Nullable EntityPlayerMP target() { return victim; }

    @Override public boolean canBeCollidedWith() { return !isDead; }
    @Override public float getCollisionBorderSize() { return isThread() ? super.getCollisionBorderSize() : .15F; }
    @Override public boolean isInRangeToRenderDist(double distance) { return distance < 4096; }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (world.isRemote || isDead || amount <= 0 || !(source.getTrueSource() instanceof EntityPlayerMP)) return false;
        if (isLootCocoon()) {
            setDead();
            playSound(SoundEvents.BLOCK_CLOTH_BREAK, .92F, .76F);
            silkPuff(21);
            dropLoot();
            return true;
        }
        if (isHealing()) {
            EntityPlayerMP attacker = (EntityPlayerMP) source.getTrueSource();
            if (owner == null || !owner.canCounterPlacement(attacker)) return false;
            int remaining = hitsLeft() - 1;
            dataManager.set(HITS, remaining);
            dataManager.set(HITS_TAKEN, hitsTaken() + 1);
            playSound(remaining == 0 ? SoundEvents.BLOCK_CLOTH_BREAK : SoundEvents.BLOCK_CLOTH_HIT, 1, 1.05F);
            attacker.sendStatusMessage(new TextComponentTranslation(remaining == 0 ? "necrocraft.queen.cocoon.broken"
                    : "necrocraft.queen.cocoon.remaining", remaining), true);
            if (remaining <= 0) setDead();
            return true;
        }
        playSound(isThread() ? SoundEvents.BLOCK_CLOTH_BREAK : SoundEvents.BLOCK_CLOTH_HIT, 1, 1.2F);
        setDead();
        if (nestEntrance != null) {
            LairRoomEncounters.resolveLairEgg(this, false);
            silkPuff(12);
        }
        return true;
    }

    private void dropLoot() {
        entityDropItem(new ItemStack(Items.BONE, 1 + rand.nextInt(4)), .24F);
        entityDropItem(rollCocoonLoot(rand), .26F);
    }

    static ItemStack rollCocoonLoot(Random random) {
        int roll = random.nextInt(100);
        ItemStack prize;
        if (roll < 12) {
            prize = new ItemStack(random.nextBoolean() ? Items.DIAMOND : Items.EMERALD, 1 + random.nextInt(2));
        } else if (roll < 42) {
            net.minecraft.item.Item[] armor = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
            prize = new ItemStack(armor[random.nextInt(armor.length)]);
            prize.setItemDamage(prize.getMaxDamage() / 4 + random.nextInt(prize.getMaxDamage() / 3));
        } else if (roll < 64) {
            prize = new ItemStack(random.nextBoolean() ? Items.GOLD_INGOT : Items.IRON_INGOT, 2 + random.nextInt(4));
        } else if (roll < 82) {
            prize = PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),
                    random.nextBoolean() ? PotionTypes.HEALING : PotionTypes.REGENERATION);
        } else {
            prize = new ItemStack(random.nextBoolean() ? Items.GOLDEN_APPLE : Items.EXPERIENCE_BOTTLE, 1 + random.nextInt(2));
        }
        return prize;
    }

    private void trackThread() {
        Vec3d start = owner.getPositionVector().addVector(0, owner.height * .58, 0);
        Vec3d finish = victim.getPositionVector().addVector(0, victim.height * .62, 0);
        Vec3d middle = start.add(finish).scale(.5);
        setPosition(middle.x, middle.y - .35, middle.z);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (lootEntrance != null) {
            WorldServer server = (WorldServer) world;
            if (themedFixture ? !QueenDungeons.hasCocoonSite(server,lootEntrance)
                    : !lootEntrance.equals(LairEntranceData.get(server).entrance)) setDead();
            else if (broodFloor != null) tickBrood(server);
            return;
        }
        boolean nest = nestEntrance != null;
        if (nest ? !LairRoomEncounters.isActiveLairEgg(this)
                : owner == null || !owner.fighting() || victim != null && (!victim.isEntityAlive()
                        || victim.world != world || !owner.canFightAt(victim))) {
            setDead();
            return;
        }
        if (isHealing()) {
            setPosition(owner.posX, owner.posY, owner.posZ);
            return;
        }
        long ticksLeft = expires - world.getTotalWorldTime();
        if (ticksLeft <= 0) {
            BlockPos hatchPos = getPosition();
            setDead();
            boolean hatched = nest ? LairRoomEncounters.resolveLairEgg(this, true)
                    : victim == null && (wallBrood ? owner.spawnWallHelper(hatchPos) : owner.spawnHelper(hatchPos, posY - hatchPos.getY() + .94, themedBrood)
                            || owner.spawnHelper(hatchPos, 0, themedBrood));
            if (hatched) {
                playSound(SoundEvents.ENTITY_SPIDER_AMBIENT, .7F, 1.65F);
                silkPuff(18);
            }
        } else if (victim != null) {
            trackThread();
        } else if (ticksLeft <= HATCH_ANIMATION_TICKS) {
            dataManager.set(CAN_HATCH, nest || owner.hasHelperSlot());
            if (ticksLeft == HATCH_ANIMATION_TICKS || ticksLeft == 8) {
                playSound(SoundEvents.BLOCK_CLOTH_BREAK, .65F, ticksLeft == 8 ? .65F : .93F);
                silkPuff(ticksLeft == 8 ? 8 : 4);
            }
        } else if (nest && (ticksExisted + getEntityId() * 11) % 104 == 0) {
            silkPuff(3);
        }
    }

    private void tickBrood(WorldServer server) {
        if (!themedFixture) {
            LairEntranceData lair = LairEntranceData.find(server);
            if (lair != null && lair.entrance != null && lair.layout.rooms[1].bounds(lair).contains(getPositionVector())) {
                setDead();
                return;
            }
        }
        if (server.getDifficulty() == EnumDifficulty.PEACEFUL) {
            expires = 0;
            dataManager.set(CAN_HATCH,false);
            return;
        }
        if (expires == 0) {
            if ((ticksExisted + getEntityId()) % 10 != 0 || !server.playerEntities.stream().anyMatch(p ->
                    p.isEntityAlive() && !p.isSpectator() && p.getDistanceSq(this) <= 30
                    && p.canEntityBeSeen(this))) return;
            expires = server.getTotalWorldTime() + HATCH_ANIMATION_TICKS;
            dataManager.set(HATCH_AT,(int)expires);
            dataManager.set(CAN_HATCH,true);
            silkPuff(5);
            return;
        }
        if (server.getTotalWorldTime() < expires) return;
        net.minecraft.entity.EntityLiving spider = themedFixture && QueenDungeons.isGreyOrGreen(server,lootEntrance)
                ? new EntityParasiteSpider(server) : caveHatchling() ? new EntityCaveSpider(server) : new EntitySpider(server);
        spider.setPosition(broodFloor.getX()+.5,broodFloor.getY(),broodFloor.getZ()+.5);
        if (lootEntrance!=null)spider.getEntityData().setLong(QueenDungeons.RETALIATION_HATCH,lootEntrance.toLong());
        if (ServantAi.safeGround(server,broodFloor) && Servants.hasRoom(spider,server,spider.getEntityBoundingBox())
                && server.spawnEntity(spider)) {
            playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,.75F,1.32F);
            silkPuff(16);
        }
        setDead();
    }

    private void silkPuff(int count) {
        ((WorldServer) world).spawnParticle(EnumParticleTypes.CLOUD, posX, posY + height * .8,
                posZ, count, .22, .1, .22, .025);
    }

    @Override public void onKillCommand() {
        if (!world.isRemote && nestEntrance != null && !isDead) LairRoomEncounters.resolveLairEgg(this, false);
        super.onKillCommand();
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound nbt) {
        return (nestEntrance != null || lootEntrance != null) && super.writeToNBTOptional(nbt);
    }

    @Override protected void readEntityFromNBT(NBTTagCompound nbt) {
        if (nbt.hasKey("LootEntrance")) {
            lootEntrance = BlockPos.fromLong(nbt.getLong("LootEntrance"));
            themedFixture = nbt.getBoolean("ThemedFixture");
            broodFloor = nbt.hasKey("BroodFloor") ? BlockPos.fromLong(nbt.getLong("BroodFloor")) : null;
            dataManager.set(LOOT, broodFloor == null);
            dataManager.set(BROOD, broodFloor != null);
            dataManager.set(CAVE_HATCHLING,nbt.getBoolean("CaveHatchling"));
            dataManager.set(ANCHOR_HEIGHT, nbt.getFloat("AnchorHeight"));
            return;
        }
        if (!nbt.hasKey("NestEntrance")) {
            setDead();
            return;
        }
        nestEntrance = BlockPos.fromLong(nbt.getLong("NestEntrance"));
        lairRoom = nbt.hasKey("LairRoom") ? nbt.getInteger("LairRoom") : 3;
        expires = nbt.getLong("HatchAt");
        dataManager.set(HATCH_AT, (int) expires);
        dataManager.set(ANCHOR_HEIGHT, nbt.getFloat("AnchorHeight"));
        dataManager.set(CAVE_HATCHLING, !nbt.hasKey("CaveHatchling") || nbt.getBoolean("CaveHatchling"));
    }

    @Override protected void writeEntityToNBT(NBTTagCompound nbt) {
        if (lootEntrance != null) {
            nbt.setLong("LootEntrance", lootEntrance.toLong());
            nbt.setBoolean("ThemedFixture",themedFixture);
            if (broodFloor != null) {
                nbt.setLong("BroodFloor",broodFloor.toLong());
                nbt.setBoolean("CaveHatchling",caveHatchling());
            }
            nbt.setFloat("AnchorHeight", anchorHeight());
            return;
        }
        if (nestEntrance == null) return;
        nbt.setLong("NestEntrance", nestEntrance.toLong());
        nbt.setInteger("LairRoom", lairRoom);
        nbt.setLong("HatchAt", expires);
        nbt.setFloat("AnchorHeight", anchorHeight());
        nbt.setBoolean("CaveHatchling", caveHatchling());
    }
}
