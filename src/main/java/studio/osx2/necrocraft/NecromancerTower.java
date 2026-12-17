package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockStone;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The Necromancer's tower: a round stone tower of five chambers. The path of souls on the floor, the hourglass of four
 * timed levers, the tribute of the dead, three waves of the dead and, on top, the Necromancer himself. Each chamber's
 * ladder is closed by iron bars until it is beaten. Towers saved by the first version keep their three chambers.
 *
 * <p>Coordinates inside the tower are local: x to the right, z forward from the door side, y relative to the floor.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NecromancerTower extends WorldSavedData {
    static final String NAME = "necrocraft_necromancer_towers";
    static final String MOB_TAG = "necrocraft.tower_mob";
    static final String BOSS_TAG = "necrocraft.tower_boss";
    static final String TRIBUTE_TAG = "necrocraft.tower_tribute";
    static final int CHAMBER = 10, FIRST_LAYER = -4;
    static final double INNER = 6.6, OUTER = 8.0, DISC = 8.3;
    static final int WAVES = 3, SPACING = 300;
    private static final int LAYERS_PER_STEP = 3;

    enum Chamber { PATH, HOURGLASS, TRIBUTE, WAVES, BOSS }

    static final Chamber[] LEGACY = {Chamber.PATH, Chamber.WAVES, Chamber.BOSS};
    static final Chamber[] FULL = {Chamber.PATH, Chamber.HOURGLASS, Chamber.TRIBUTE, Chamber.WAVES, Chamber.BOSS};
    /** What the three altars of the tribute chamber ask for. */
    static final Item[] OFFERINGS = {Items.BONE, Items.ROTTEN_FLESH, Items.SPIDER_EYE};
    static final int[] OFFERING_BASE = {8, 8, 6};
    static final int[][] ALTARS = {{5, 0}, {-2, 4}, {-2, -4}};
    static final int[][] BIG_ALTARS = {{8, 0}, {-4, 7}, {-4, -7}};
    static final int[][] LAMPS = {{7, 0}, {-7, 0}, {0, 7}, {5, 5}, {-5, 5}, {5, -5}, {-5, -5}, {0, -7}};
    static final int[][] BIG_LAMPS = {{11, 0}, {-11, 0}, {0, 11}, {8, 8}, {-8, 8}, {8, -8}, {-8, -8}, {0, -11}};
    static final double BIG_INNER = 10.6, BIG_OUTER = 12;
    /** The boss hall of a tower of the fourth version: a wider, taller crown that overhangs the shaft. */
    static final double BOSS_INNER = 14.6, BOSS_OUTER = 16;
    static final int BOSS_HEIGHT = 16;

    final List<Tower> towers = new ArrayList<>();

    static final class Tower {
        final BlockPos base;
        final EnumFacing facing;
        final int version;
        NBTTagCompound spire = new NBTTagCompound();
        final TowerPath path;
        final TowerLevers levers;
        int built;
        boolean decorated, pathSolved, hourglassSolved, tributeSolved, wavesCleared, bossDead;
        int wave, missing;
        int crownStage, crownProgress;
        boolean crownVictory;
        long crownStart;
        NBTTagCompound crownSoul = new NBTTagCompound();
        final int[] given = new int[3];
        long nextTribute;
        final Set<UUID> mobs = new LinkedHashSet<>();
        @Nullable UUID boss;
        final Map<UUID, Integer> lastTile = new HashMap<>();
        /** The tile entered last. In a wide tower only this one glows: the rest of the path has to be remembered. */
        int lastVisit = -1;

        Tower(BlockPos base, EnumFacing facing) { this(base, facing, 4); }

        Tower(BlockPos base, EnumFacing facing, int version) {
            this.base = base;
            this.facing = facing;
            this.version = version;
            this.path = TowerPath.create(base.toLong());
            this.levers = new TowerLevers(version >= 3 ? TowerLevers.BIG_HOLD : TowerLevers.HOLD);
        }

        EnumFacing right() { return facing.rotateY(); }

        BlockPos pos(int lx, int ry, int lz) { return base.offset(facing, lz).offset(right(), lx).up(ry); }

        double localX(Vec3d p) {
            return (p.x - base.getX() - .5) * right().getFrontOffsetX() + (p.z - base.getZ() - .5) * right().getFrontOffsetZ();
        }

        double localZ(Vec3d p) {
            return (p.x - base.getX() - .5) * facing.getFrontOffsetX() + (p.z - base.getZ() - .5) * facing.getFrontOffsetZ();
        }

        boolean big() { return version >= 3; }
        /** Whether the boss hall is the wide crown (four) or the same shaft as the other chambers. */
        boolean wide() { return version >= 4; }
        boolean sky() { return version >= NecromancerCrown.VERSION; }
        boolean spire() { return version >= SpireLayout.VERSION; }
        boolean vestibule() { return version >= SpireVestibule.VERSION; }
        int bossHeight() { return sky() ? NecromancerCrownPlan.TOP : wide() ? BOSS_HEIGHT : CHAMBER; }
        int crownFloor() { return spire() ? SpireLayout.HEIGHT[SpireLayout.BOSS] : bossChamber() * CHAMBER; }
        BlockPos entry() { return pos(0, 0, spire() ? -SpireLayout.ENTRY_OFFSET : -17); }
        double inner() { return big() ? BIG_INNER : INNER; }
        double outer() { return big() ? BIG_OUTER : OUTER; }
        double disc() { return big() ? BIG_OUTER + .4 : DISC; }
        /** Cells around the middle that the builder visits on each layer. */
        int reach() { return spire() ? SpireLayout.RANGE : sky() ? 22 : wide() ? 19 : big() ? 13 : 9; }
        int hole() { return big() ? 10 : 6; }
        int[][] leverSpots() { return big() ? TowerLevers.BIG_POSITIONS : TowerLevers.POSITIONS; }
        int[][] altarSpots() { return big() ? BIG_ALTARS : ALTARS; }
        int[][] lampSpots() { return big() ? BIG_LAMPS : LAMPS; }
        /** Distance of the mobs' spawn circle from the middle. */
        double ring() { return big() ? 8 : 4.5; }

        Chamber[] kinds() { return version >= 2 ? FULL : LEGACY; }
        int chambers() { return kinds().length; }
        int lastLayer() { return crownFloor() + bossHeight(); }
        int layers() { return lastLayer() - FIRST_LAYER + 1; }
        int bossChamber() { return chambers() - 1; }
        BlockPos bossPos() { return pos(0, crownFloor(), 2); }

        int indexOf(Chamber kind) {
            Chamber[] kinds = kinds();
            for (int i = 0; i < kinds.length; i++) if (kinds[i] == kind) return i;
            return -1;
        }

        boolean solved(int chamber) {
            switch (kinds()[chamber]) {
                case PATH: return pathSolved;
                case HOURGLASS: return hourglassSolved;
                case TRIBUTE: return tributeSolved;
                case WAVES: return wavesCleared;
                default: return bossDead;
            }
        }

        /** A chamber can be played once the one below it is beaten. */
        boolean opened(int chamber) { return chamber <= 0 || solved(chamber - 1); }

        /** Ladder of a chamber, and the bars above it. */
        int holeZ(int chamber) { return chamber % 2 == 0 ? hole() : -hole(); }

        /** The chamber the entity stands in, or -1. */
        int chamberOf(net.minecraft.entity.Entity entity) {
            Vec3d p = entity.getPositionVector();
            double lx = localX(p), lz = localZ(p), dy = entity.posY - base.getY();
            if (spire()) {
                if (Math.abs(lx)>SpireLayout.RANGE || Math.abs(lz)>SpireLayout.RANGE || dy<-.5 || dy>=lastLayer()+1) return -1;
                return dy>=crownFloor()-.3 ? bossChamber() : 0;
            }
            boolean crown = wide() && dy >= (chambers() - 1) * CHAMBER;
            double radius = crown ? (sky() ? NecromancerCrownPlan.INNER : BOSS_INNER) : inner();
            if (lx * lx + lz * lz > (radius + .4) * (radius + .4) || dy < -0.5 || dy >= lastLayer()) return -1;
            return Math.min(chambers() - 1, Math.max(0, (int) Math.floor(dy / CHAMBER)));
        }

        int tileUnder(net.minecraft.entity.Entity entity) {
            Vec3d p = entity.getPositionVector();
            return TowerPath.tile((int) Math.floor((localX(p) + 4) / 2), (int) Math.floor((localZ(p) + 4) / 2));
        }

        BlockPos resetPlate() { return pos(-3, 0, -5); }

        int need(int altar) { return OFFERING_BASE[altar] + (int) Math.floorMod(base.toLong() >> (altar * 5 + 3), 3L); }

        boolean tributeFull() {
            for (int i = 0; i < 3; i++) if (given[i] < need(i)) return false;
            return true;
        }

        BlockPos lever(int i) {
            return pos(leverSpots()[i][0], indexOf(Chamber.HOURGLASS) * CHAMBER + 2, leverSpots()[i][1]);
        }

        /** The lever points away from its wall: towards the middle of the chamber. */
        EnumFacing leverFacing(int i) {
            int x = leverSpots()[i][0], z = leverSpots()[i][1];
            if (Math.abs(x) >= Math.abs(z)) return x > 0 ? right().getOpposite() : right();
            return z > 0 ? facing.getOpposite() : facing;
        }

        BlockPos leverWall(int i) { return lever(i).offset(leverFacing(i).getOpposite()); }

        BlockPos altarPlate(int altar) { return pos(altarSpots()[altar][0], indexOf(Chamber.TRIBUTE) * CHAMBER + 1, altarSpots()[altar][1]); }
    }

    public NecromancerTower(String name) { super(name); }

    public NecromancerTower() { this(NAME); }

    static NecromancerTower get(World world) {
        // The towers of the world of the lairs belong to that world alone; those of old worlds stay where they were saved.
        MapStorage storage = LairWorld.is(world) ? world.getPerWorldStorage() : world.getMapStorage();
        NecromancerTower data = storage == null ? null : (NecromancerTower) storage.getOrLoadData(NecromancerTower.class, NAME);
        if (data == null) {
            data = new NecromancerTower(NAME);
            if (storage != null) storage.setData(NAME, data);
        }
        return data;
    }

    /** Null denotes an unregistered/owned entity, never a global tower match. */
    @Nullable
    static java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> retaliationRoom(EntityLiving mob) {
        if (!(mob.world instanceof WorldServer) || Servants.ownerOf(mob) != null) return null;
        if (mob instanceof EntitySealWarden) {
            java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> floor = SpireSealWaves.retaliationRoom((EntitySealWarden) mob);
            return floor != null || !(mob instanceof EntitySealLamp) ? floor : NecromancerCrownSoul.retaliationRoom((EntitySealLamp) mob);
        }
        WorldServer w = (WorldServer) mob.world;
        NBTTagCompound tags = mob.getEntityData();
        String kind = tags.hasKey(BOSS_TAG,4) ? BOSS_TAG : tags.hasKey(MOB_TAG,4) ? MOB_TAG : tags.hasKey(TRIBUTE_TAG,4) ? TRIBUTE_TAG : null;
        if (kind == null && !tags.hasKey(EntityNecromancer.MINION_TAG,8)) return null;
        NecromancerTower data = get(w);
        Tower tower;
        if (kind != null) tower = data.at(BlockPos.fromLong(tags.getLong(kind)));
        else if (tags.hasKey(EntityNecromancer.MINION_TAG,8)) {
            try {
                net.minecraft.entity.Entity lord = w.getEntityFromUuid(UUID.fromString(tags.getString(EntityNecromancer.MINION_TAG)));
                tower = lord instanceof EntityNecromancer && lord.getEntityData().hasKey(BOSS_TAG,4)
                        ? data.at(BlockPos.fromLong(lord.getEntityData().getLong(BOSS_TAG))) : null;
                kind = BOSS_TAG;
            } catch (IllegalArgumentException ex) { return e -> false; }
        } else return null;
        if (tower == null) return e -> false;
        int chamber = tower.indexOf(BOSS_TAG.equals(kind) ? Chamber.BOSS : MOB_TAG.equals(kind) ? Chamber.WAVES : Chamber.TRIBUTE);
        final boolean bossRoom = BOSS_TAG.equals(kind);
        return other -> {
            if (other.world != w || tower.bossDead || tower.chamberOf(other) != chamber || chamber < 0
                    || (other!=mob && !outsideTowerRoster(other))) return false;
            if (!bossRoom) return true;
            if (tower.sky() && tower.crownStage == NecromancerCrown.DUEL)
                return NecromancerCrown.upstairs(tower,other.getPositionVector(),0);
            if (tower.sky() && tower.crownStage != 0) return false;
            if (!tower.spire()) return !tower.sky()
                    || other.posY < tower.base.getY() + tower.crownFloor() + NecromancerCrownPlan.ROOF;
            Vec3d at = other.getPositionVector();
            int x = (int)Math.round(tower.localX(at)), z = (int)Math.round(tower.localZ(at));
            return !SpireLayout.clipped(x,z,SpireLayout.WIDTH[SpireLayout.BOSS])
                    && at.y < tower.base.getY() + tower.crownFloor() + NecromancerCrownPlan.ROOF;
        };
    }

    /** Unrecruited members of the tower's own roster are allies, never retaliation targets. */
    static boolean outsideTowerRoster(net.minecraft.entity.EntityLivingBase actor) {
        if (Servants.ownerOf(actor) != null) return true;
        NBTTagCompound tag = actor.getEntityData();
        return !tag.hasKey(BOSS_TAG,4) && !tag.hasKey(MOB_TAG,4) && !tag.hasKey(TRIBUTE_TAG,4)
                && !tag.hasKey(EntityNecromancer.MINION_TAG,8) && !SpireSealWaves.tagged(actor)
                && !(actor instanceof EntitySealLamp && NecromancerCrownSoul.bound((EntitySealLamp) actor));
    }

    boolean tooClose(BlockPos pos) {
        for (Tower tower : towers) {
            double dx = tower.base.getX() - pos.getX(), dz = tower.base.getZ() - pos.getZ();
            if (dx * dx + dz * dz < (double) SPACING * SPACING) return true;
        }
        return false;
    }

    @Nullable
    Tower around(BlockPos pos) {
        for (Tower tower : towers) {
            double dx = tower.base.getX() - pos.getX(), dz = tower.base.getZ() - pos.getZ();
            if ((tower.spire() ? NecromancerSpire.within(tower,pos) : dx * dx + dz * dz <= tower.reach() * tower.reach()) && pos.getY() >= tower.base.getY() - 4 && pos.getY() <= tower.base.getY() + tower.lastLayer() + 1) return tower;
        }
        return null;
    }

    @Nullable
    Tower at(BlockPos base) {
        for (Tower tower : towers) if (tower.base.equals(base)) return tower;
        return null;
    }

    // ------------------------------------------------------------------------------------------ persistence

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        towers.clear();
        NBTTagList list = tag.getTagList("Towers", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            int version = row.hasKey("Version") ? row.getInteger("Version") : 1;
            Tower tower = new Tower(BlockPos.fromLong(row.getLong("Base")), EnumFacing.getHorizontal(row.getInteger("Facing")), version);
            tower.built = Math.max(0, Math.min(tower.layers(), row.getInteger("Built")));
            if (tower.spire()) tower.spire = row.getCompoundTag("Spire");
            tower.decorated = row.getBoolean("Decorated");
            tower.pathSolved = row.getBoolean("PathSolved");
            tower.hourglassSolved = row.getBoolean("HourglassSolved");
            tower.tributeSolved = row.getBoolean("TributeSolved");
            tower.wavesCleared = row.getBoolean("WavesCleared");
            tower.bossDead = row.getBoolean("BossDead");
            if (tower.sky()) {
                tower.crownStage = Math.max(0, Math.min(NecromancerCrown.DUEL, row.getInteger("CrownStage")));
                tower.crownStart = row.getLong("CrownStart");
                tower.crownVictory = row.getBoolean("CrownVictory");
                tower.crownSoul = row.getCompoundTag("CrownSoul");
                tower.crownProgress = Math.max(0, Math.min(NecromancerCrownPlan.LANDINGS.length + NecromancerCrown.deckRows(tower), row.getInteger("CrownProgress")));
            }
            tower.wave = Math.max(0, Math.min(WAVES, row.getInteger("Wave")));
            tower.path.restore(row.getInteger("Visited"));
            int[] given = row.getIntArray("Given");
            for (int g = 0; g < 3 && g < given.length; g++) tower.given[g] = Math.max(0, Math.min(tower.need(g), given[g]));
            NBTTagList until = row.getTagList("LeverUntil", Constants.NBT.TAG_COMPOUND);
            long[] levers = new long[TowerLevers.COUNT];
            for (int l = 0; l < until.tagCount() && l < levers.length; l++) levers[l] = until.getCompoundTagAt(l).getLong("T");
            tower.levers.restore(levers);
            NBTTagList mobs = row.getTagList("Mobs", Constants.NBT.TAG_COMPOUND);
            for (int m = 0; m < mobs.tagCount(); m++) tower.mobs.add(mobs.getCompoundTagAt(m).getUniqueId("Id"));
            if (row.hasUniqueId("Boss")) tower.boss = row.getUniqueId("Boss");
            towers.add(tower);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Tower tower : towers) {
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("Base", tower.base.toLong());
            row.setInteger("Facing", tower.facing.getHorizontalIndex());
            row.setInteger("Version", tower.version);
            row.setInteger("Built", tower.built);
            if (tower.spire()) row.setTag("Spire",tower.spire);
            row.setBoolean("Decorated", tower.decorated);
            row.setBoolean("PathSolved", tower.pathSolved);
            row.setBoolean("HourglassSolved", tower.hourglassSolved);
            row.setBoolean("TributeSolved", tower.tributeSolved);
            row.setBoolean("WavesCleared", tower.wavesCleared);
            row.setBoolean("BossDead", tower.bossDead);
            if (tower.sky()) {
                row.setInteger("CrownStage", tower.crownStage);
                row.setLong("CrownStart", tower.crownStart);
                row.setBoolean("CrownVictory", tower.crownVictory);
                if (!tower.crownSoul.hasNoTags()) row.setTag("CrownSoul",tower.crownSoul);
                row.setInteger("CrownProgress", tower.crownProgress);
            }
            row.setInteger("Wave", tower.wave);
            row.setInteger("Visited", tower.path.visited());
            row.setIntArray("Given", tower.given.clone());
            NBTTagList until = new NBTTagList();
            for (long t : tower.levers.state()) {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setLong("T", t);
                until.appendTag(entry);
            }
            row.setTag("LeverUntil", until);
            NBTTagList mobs = new NBTTagList();
            for (UUID id : tower.mobs) {
                NBTTagCompound mob = new NBTTagCompound();
                mob.setUniqueId("Id", id);
                mobs.appendTag(mob);
            }
            row.setTag("Mobs", mobs);
            if (tower.boss != null) row.setUniqueId("Boss", tower.boss);
            list.appendTag(row);
        }
        tag.setTag("Towers", list);
        return tag;
    }

    // ---------------------------------------------------------------------------------------- world generation

    /** Chooses the sites of towers in new chunks; the tower itself is built later, when a player comes near. */
    public static final class Generator implements IWorldGenerator {
        @Override
        public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator, IChunkProvider provider) {
            int chance = NecroCraftConfig.TOWERS.chunkChance;
            swamp(random, chunkX, chunkZ, world);
            if (world.provider.getDimension() != 0 || !(world instanceof WorldServer) || chance <= 0 || random.nextInt(chance) != 0) return;
            site((WorldServer) world, new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8), random, false);
        }

        /** Towers also rise in the Infected Swamp, where the usual flat, dry ground test almost never passes. */
        private static void swamp(Random random, int chunkX, int chunkZ, World world) {
            if (world.provider.getDimension() != 0 || !(world instanceof WorldServer)) return;
            int chance = NecroCraftConfig.TOWERS.chunkChance;
            if (chance <= 0 || random.nextInt(Math.max(1, chance / 4)) != 0) return;
            BlockPos middle = new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
            if (world.getBiome(middle) != InfectedSwamp.biome()) return;
            for (int attempt = 0; attempt < 8; attempt++)
                if (swampSite((WorldServer) world, middle.add(random.nextInt(11) - 5, 0, random.nextInt(11) - 5), random)) return;
        }
    }

    /**
     * The tower of the world of the lairs: a round plateau of earth is raised in the dark and the tower is marked on it
     * (it rises when a player comes near). Returns the spot in front of its door, where the portal leads.
     */
    static NaturalLairRoutes.Route lairSite(WorldServer world, BlockPos top, int version) {
        int radius = 34;
        IBlockState dirt = Blocks.DIRT.getDefaultState(), grass = Blocks.GRASS.getDefaultState();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                for (int y = top.getY() - 7; y < top.getY() - 1; y++) world.setBlockState(top.add(dx, y - top.getY(), dz), dirt, 2);
                world.setBlockState(top.add(dx, -1, dz), grass, 2);
            }
        }
        NecromancerTower data = get(world);
        Tower tower = data.at(top);
        if (tower == null) {
            tower = new Tower(top, EnumFacing.SOUTH, version);
            data.towers.add(tower);
            data.markDirty();
        }
        return new NaturalLairRoutes.Route(tower.entry(), tower.facing);
    }

    /** A swamp tower stands on a patch of solid ground, away from the Heart of the swamp. */
    static boolean swampSite(WorldServer world, BlockPos column, Random random) {
        if (world.getBiome(column) != InfectedSwamp.biome()) return false;
        NecromancerTower data = get(world);
        if (data.tooClose(column)) return false;
        int sea = world.getSeaLevel();
        BlockPos top = world.getTopSolidOrLiquidBlock(column);
        BlockPos floor = top.down();
        IBlockState ground = world.getBlockState(floor);
        if (floor.getY() < sea - 1 || floor.getY() > sea + 6 || ground.getMaterial().isLiquid()
                || !(SwampBlocks.soil(ground.getBlock()) || ground.getBlock() == Blocks.STONE || ground.getBlock() == Blocks.SAND)
                || !world.isAirBlock(top)) return false;
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
            BlockPos heart = SwampScenery.heartCenter(Math.floorDiv(column.getX() - 16, 96) + cx, Math.floorDiv(column.getZ() - 16, 96) + cz, world.getSeed());
            if (Math.abs(heart.getX() - column.getX()) < 56 && Math.abs(heart.getZ() - column.getZ()) < 56) return false;
        }
        data.towers.add(new Tower(top, EnumFacing.HORIZONTALS[random.nextInt(4)]));
        data.markDirty();
        return true;
    }

    /** Marks a tower site; returns false when the ground is unsuitable. */
    static boolean site(WorldServer world, BlockPos column, Random random, boolean force) {
        NecromancerTower data = get(world);
        if (!force && data.tooClose(column)) return false;
        BlockPos top = world.getTopSolidOrLiquidBlock(column);
        BlockPos floor = top.down();
        IBlockState ground = world.getBlockState(floor);
        if (floor.getY() < 55 || floor.getY() > 140 || !ground.isSideSolid(world, floor, EnumFacing.UP) || ground.getMaterial().isLiquid()
                || ground.getBlock() == Blocks.LEAVES || ground.getBlock() == Blocks.LEAVES2) return false;
        if (!force) {
            Biome biome = world.getBiome(floor);
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.RIVER)
                    || BiomeDictionary.hasType(biome, BiomeDictionary.Type.BEACH) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MUSHROOM))
                return false;
            int low = top.getY(), high = top.getY();
            for (int[] d : new int[][]{{12, 0}, {-12, 0}, {0, 12}, {0, -12}, {9, 9}, {-9, 9}, {9, -9}, {-9, -9}}) {
                BlockPos edge = world.getTopSolidOrLiquidBlock(column.add(d[0], 0, d[1]));
                if (world.getBlockState(edge.down()).getMaterial().isLiquid()) return false;
                low = Math.min(low, edge.getY());
                high = Math.max(high, edge.getY());
            }
            if (high - low > 6) return false;
        }
        data.towers.add(new Tower(top, EnumFacing.HORIZONTALS[random.nextInt(4)]));
        data.markDirty();
        return true;
    }

    // ---------------------------------------------------------------------------------------------- building

    /** The tower's wall: a patchwork of old brick, cobblestone, moss, andesite and a few dark stones, for a grim look. */
    static IBlockState brick(int x, int y, int z) {
        int h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791);
        h = Math.floorMod(h ^ (h >>> 13), 100);
        if (h < 9) return Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);
        if (h < 18) return Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
        if (h < 25) return Blocks.COBBLESTONE.getDefaultState();
        if (h < 31) return Blocks.MOSSY_COBBLESTONE.getDefaultState();
        if (h < 37) return Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE);
        if (h < 43) return Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE_SMOOTH);
        if (h < 47) return Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CHISELED);
        if (h < 52) return Blocks.NETHER_BRICK.getDefaultState();
        if (h < 55) return Blocks.RED_NETHER_BRICK.getDefaultState();
        if (h < 58) return Blocks.BONE_BLOCK.getDefaultState();
        if (h < 61) return Blocks.COAL_BLOCK.getDefaultState();
        if (h < 63) return Blocks.OBSIDIAN.getDefaultState();
        return Blocks.STONEBRICK.getDefaultState();
    }
    private static void put(WorldServer world, BlockPos pos, IBlockState state) {
        if (!world.getBlockState(pos).equals(state)) world.setBlockState(pos, state, 2);
    }

    /**
     * The block the tower wants at a local position, or null outside the tower. Air means "clear this cell".
     * Positions are given by the local x, the height above the floor and the local z.
     */
    @Nullable
    static IBlockState blockAt(Tower tower, int lx, int rel, int lz) {
        double d2 = lx * lx + lz * lz;
        double inner = tower.inner(), outer = tower.outer(), disc = tower.disc();
        int last = tower.chambers() - 1;
        // The crown of a wide tower starts one layer lower, with the floor that carries it.
        if (tower.wide() && rel >= last * CHAMBER - 1) {
            inner = tower.sky() ? NecromancerCrownPlan.INNER : BOSS_INNER;
            outer = tower.sky() ? NecromancerCrownPlan.OUTER : BOSS_OUTER;
            disc = outer + .4;
        }
        if (d2 > disc * disc) return null;
        BlockPos pos = tower.pos(lx, rel, lz);
        if (rel < 0) return brick(pos.getX(), pos.getY(), pos.getZ());
        int chamber = Math.min(rel / CHAMBER, last), ry = rel - chamber * CHAMBER;
        int height = chamber == last ? tower.bossHeight() : CHAMBER;
        if (rel == tower.lastLayer()) {
            boolean ring = d2 > inner * inner && d2 <= outer * outer && ((lx + lz) & 1) == 0;
            return ring ? brick(pos.getX(), pos.getY(), pos.getZ()) : Blocks.AIR.getDefaultState();
        }
        if (rel > tower.lastLayer()) return null;
        if (tower.sky() && chamber == last) {
            if (ry == NecromancerCrownPlan.ROOF && NecromancerCrownPlan.hatch(lx,lz)) return NecromancerCrown.roofPanel(lx,lz);
            if (ry == NecromancerCrownPlan.ROOF && d2 <= outer * outer) return brick(pos.getX(), pos.getY(), pos.getZ());
            if (ry >= NecromancerCrownPlan.TOP - 2 && d2 > inner*inner && ((lx + lz) & 1) == 1) return Blocks.AIR.getDefaultState();
        }
        if (ry == height - 1 && (!tower.sky() || chamber != last)) {
            boolean hole = chamber < tower.chambers() - 1 && lx == 0 && lz == tower.holeZ(chamber);
            return hole ? Blocks.IRON_BARS.getDefaultState() : brick(pos.getX(), pos.getY(), pos.getZ());
        }
        if (d2 <= inner * inner) return Blocks.AIR.getDefaultState();
        if (d2 > outer * outer) return null;
        boolean door = chamber == 0 && ry <= 2 && Math.abs(lx) <= 1 && lz < 0;
        boolean slit = (ry == 4 || ry == 5) && lz == 0 && Math.abs(lx) >= tower.hole() + 1 && chamber > 0;
        if (door) return Blocks.AIR.getDefaultState();
        if (slit) return Blocks.IRON_BARS.getDefaultState();
        return brick(pos.getX(), pos.getY(), pos.getZ());
    }

    private static void layer(WorldServer world, Tower tower, int rel) {
        int reach = tower.reach();
        for (int lx = -reach; lx <= reach; lx++) {
            for (int lz = -reach; lz <= reach; lz++) {
                IBlockState state = blockAt(tower, lx, rel, lz);
                if (state == null) continue;
                BlockPos pos = tower.pos(lx, rel, lz);
                if (state.getBlock() == Blocks.AIR) {
                    if (!world.isAirBlock(pos)) world.setBlockToAir(pos);
                } else put(world, pos, state);
            }
        }
    }

    private static void decorate(WorldServer world, Tower tower) {
        int chambers = tower.chambers();
        // Ladders in every chamber but the last.
        for (int chamber = 0; chamber < chambers - 1; chamber++) {
            int z = tower.holeZ(chamber);
            EnumFacing face = z > 0 ? tower.facing.getOpposite() : tower.facing;
            for (int ry = 0; ry < CHAMBER - 1; ry++)
                put(world, tower.pos(0, chamber * CHAMBER + ry, z), Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING, face));
        }
        // Glowing stones in the walls.
        int[][] lamps = tower.lampSpots();
        for (int chamber = 0; chamber < chambers; chamber++)
            for (int[] lamp : lamps) {
                if (tower.wide() && chamber == chambers - 1) continue;
                if (chamber == 0 && lamp[1] < 0 && lamp[0] == 0) continue;
                put(world, tower.pos(lamp[0], chamber * CHAMBER + 6, lamp[1]), Blocks.GLOWSTONE.getDefaultState());
            }
        if (tower.big()) {
            // Soul braziers, rune pillars and a bone chandelier in every chamber.
            int[][] braziers = {{9, 4}, {9, -4}, {-9, 4}, {-9, -4}};
            int[][] pillars = {{6, 8}, {-6, 8}, {6, -8}, {-6, -8}};
            for (int chamber = 0; chamber < chambers; chamber++) {
                if (tower.wide() && chamber == chambers - 1) continue;
                int floor = chamber * CHAMBER;
                for (int[] spot : braziers) put(world, tower.pos(spot[0], floor, spot[1]), LairDecor.NECRO_BRAZIER.getDefaultState());
                for (int[] spot : pillars) {
                    if (chamber == 0 && spot[1] < 0 && Math.abs(spot[0]) <= 6) continue;
                    put(world, tower.pos(spot[0], floor, spot[1]), LairDecor.NECRO_PILLAR.getDefaultState());
                    put(world, tower.pos(spot[0], floor + 1, spot[1]), LairDecor.NECRO_PILLAR.getDefaultState());
                }
                put(world, tower.pos(0, floor + CHAMBER - 2, 0), LairDecor.NECRO_CHANDELIER.getDefaultState());
            }
        }
        // The path of souls: obsidian pillars on the blocked tiles.
        for (int tile = 0; tile < TowerPath.CELLS; tile++) {
            int x0 = -4 + 2 * TowerPath.x(tile), z0 = -4 + 2 * TowerPath.z(tile);
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                if (tower.path.isBlocked(tile)) {
                    put(world, tower.pos(x0 + dx, 0, z0 + dz), Blocks.OBSIDIAN.getDefaultState());
                    put(world, tower.pos(x0 + dx, 1, z0 + dz), Blocks.OBSIDIAN.getDefaultState());
                }
            }
        }
        put(world, tower.resetPlate(), AbyssPuzzleFixtures.rune(10));
        if (tower.version >= 2) {
            for (int i = 0; i < TowerLevers.COUNT; i++) {
                put(world, tower.lever(i), Blocks.LEVER.getDefaultState().withProperty(BlockLever.FACING,
                        BlockLever.EnumOrientation.forFacings(tower.leverFacing(i), tower.facing)).withProperty(BlockLever.POWERED, false));
                put(world, tower.leverWall(i).up(), Blocks.COAL_BLOCK.getDefaultState());
            }
            int tribute = tower.indexOf(Chamber.TRIBUTE) * CHAMBER;
            for (int altar = 0; altar < 3; altar++) {
                put(world, tower.pos(tower.altarSpots()[altar][0], tribute, tower.altarSpots()[altar][1]), Blocks.OBSIDIAN.getDefaultState());
                put(world, tower.altarPlate(altar), AbyssPuzzleFixtures.rune(1 + altar));
            }
        }
        if (tower.big()) {
            // A summoning circle inlaid in the floor of the boss chamber: obsidian ring, glowing spokes, coal heart.
            int rel = tower.bossChamber() * CHAMBER - 1;
            for (int lx = -10; lx <= 10; lx++) for (int lz = -8; lz <= 12; lz++) {
                int cz = lz - 2;
                double d2 = lx * lx + cz * cz;
                if (d2 > 90) continue;
                if (d2 >= 72) put(world, tower.pos(lx, rel, lz), Blocks.OBSIDIAN.getDefaultState());
                else if (d2 <= 9) put(world, tower.pos(lx, rel, lz), Blocks.COAL_BLOCK.getDefaultState());
                else if (d2 >= 36 && d2 <= 42) put(world, tower.pos(lx, rel, lz), Blocks.MAGMA.getDefaultState());
            }
            for (int a = 0; a < 8; a++) {
                double angle = a * Math.PI / 4;
                put(world, tower.pos((int) Math.round(Math.cos(angle) * 9), rel, (int) Math.round(Math.sin(angle) * 9) + 2), Blocks.SEA_LANTERN.getDefaultState());
            }
            decorateOutside(world, tower);
        }
        if (tower.sky()) {
            int floor = tower.crownFloor();
            // The active lane and hatch are free, the existing fitted lights mark the outer wall.
            for (int a = 0; a < 12; ++a) {
                double theta = Math.PI * a / 6;
                int x = (int)Math.round(Math.cos(theta) * 17);
                int z = (int)Math.round(Math.sin(theta) * 17);
                for (int h : new int[]{0,1,6,7,12,13})
                    put(world, tower.pos(x, floor+h, z), LairDecor.NECRO_PILLAR.getDefaultState());
                put(world, tower.pos(x, floor+2, z), LairDecor.NECRO_BRAZIER.getDefaultState());
            }
            put(world, tower.pos(1, floor+NecromancerCrownPlan.ROOF-1, 2), LairDecor.NECRO_CHANDELIER.getDefaultState());
        } else if (tower.wide()) {
            // The crown: eight lit niches in the wall, eight braziers on the floor, four pillars and a great chandelier.
            int floor = tower.bossChamber() * CHAMBER;
            for (int a = 0; a < 8; a++) {
                double angle = a * Math.PI / 4 + Math.PI / 8;
                put(world, tower.pos((int) Math.round(Math.cos(angle) * (BOSS_INNER + .9)), floor + 6, (int) Math.round(Math.sin(angle) * (BOSS_INNER + .9))), Blocks.GLOWSTONE.getDefaultState());
                put(world, tower.pos((int) Math.round(Math.cos(angle) * 12.5), floor, (int) Math.round(Math.sin(angle) * 12.5)), LairDecor.NECRO_BRAZIER.getDefaultState());
            }
            for (int a = 0; a < 4; a++) {
                double angle = a * Math.PI / 2 + Math.PI / 4;
                for (int h = 0; h < 3; h++) put(world, tower.pos((int) Math.round(Math.cos(angle) * 11), floor + h, (int) Math.round(Math.sin(angle) * 11)), LairDecor.NECRO_PILLAR.getDefaultState());
            }
            put(world, tower.pos(0, floor + BOSS_HEIGHT - 2, 0), LairDecor.NECRO_CHANDELIER.getDefaultState());
        }
        // The boss chamber: a ring of bones.
        for (int a = 0; a < 8; a++) {
            double angle = a * Math.PI / 4;
            BlockPos pos = tower.pos((int) Math.round(Math.cos(angle) * tower.ring()), tower.bossChamber() * CHAMBER, (int) Math.round(Math.sin(angle) * tower.ring()) + 2);
            if (!tower.sky()) put(world, pos, LairDecor.BONES.getDefaultState());
        }
    }

    /** Braziers by the door, a worn path and a few graves round the tower. Only loaded ground is touched. */
    private static void decorateOutside(WorldServer world, Tower tower) {
        Random random = new Random(tower.base.toLong());
        for (int side = -1; side <= 1; side += 2) {
            BlockPos brazier = tower.pos(3 * side, 0, -13);
            if (world.isBlockLoaded(brazier) && world.getBlockState(brazier).getBlock().isReplaceable(world, brazier))
                put(world, brazier, LairDecor.NECRO_BRAZIER.getDefaultState());
        }
        for (int lz = -13; lz >= -21; lz--) {
            for (int lx = -1; lx <= 1; lx++) {
                BlockPos column = tower.pos(lx, 0, lz);
                if (!world.isBlockLoaded(column) || random.nextInt(4) == 0) continue;
                BlockPos ground = world.getTopSolidOrLiquidBlock(column).down();
                if (world.getBlockState(ground).getMaterial().isLiquid()) continue;
                put(world, ground, random.nextBoolean() ? Blocks.GRAVEL.getDefaultState() : Blocks.COBBLESTONE.getDefaultState());
            }
        }
        for (int i = 0; i < 14; i++) {
            double angle = random.nextDouble() * Math.PI * 2, radius = 14.5 + random.nextDouble() * 5;
            if (Math.abs(Math.sin(angle) + 1) < .12 && Math.abs(Math.cos(angle)) < .25) continue;
            BlockPos column = tower.pos((int) Math.round(Math.cos(angle) * radius), 0, (int) Math.round(Math.sin(angle) * radius));
            if (!world.isBlockLoaded(column)) continue;
            BlockPos top = world.getTopSolidOrLiquidBlock(column);
            if (world.getBlockState(top.down()).getMaterial().isLiquid() || !world.isAirBlock(top)) continue;
            int roll = random.nextInt(4);
            if (roll == 0) {
                put(world, top, Blocks.COBBLESTONE_WALL.getDefaultState());
                put(world, top.up(), Blocks.COBBLESTONE_WALL.getDefaultState());
            } else if (roll == 1) {
                put(world, top, Blocks.BONE_BLOCK.getDefaultState());
            } else if (roll == 2) {
                put(world, top, Blocks.WEB.getDefaultState());
            } else {
                put(world, top, LairDecor.BONES.getDefaultState());
            }
        }
    }
    /** Brings the ladders and the path floor in line with the saved state. */
    private static void apply(WorldServer world, Tower tower, List<EntityPlayer> inside) {
        for (int chamber = 0; chamber < tower.chambers() - 1; chamber++) {
            int z = tower.holeZ(chamber);
            EnumFacing face = z > 0 ? tower.facing.getOpposite() : tower.facing;
            IBlockState open = Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING, face);
            put(world, tower.pos(0, (chamber + 1) * CHAMBER - 1, z), tower.solved(chamber) ? open : Blocks.IRON_BARS.getDefaultState());
        }
        for (int tile = 0; tile < TowerPath.CELLS; tile++) {
            if (tower.path.isBlocked(tile)) continue;
            int x0 = -4 + 2 * TowerPath.x(tile), z0 = -4 + 2 * TowerPath.z(tile);
            boolean visited = tower.path.isVisited(tile);
            // In a wide tower the walked tiles go dark again; only the last one and, once solved, all of them glow.
            boolean shown = visited && (!tower.big() || tower.pathSolved || tile == tower.lastVisit);
            boolean occupied = false;
            for (EntityPlayer player : inside) {
                double lx = tower.localX(player.getPositionVector()), lz = tower.localZ(player.getPositionVector());
                if (lx > x0 - .45 && lx < x0 + 2.45 && lz > z0 - .45 && lz < z0 + 2.45) occupied = true;
            }
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                IBlockState floor = shown ? Blocks.GLOWSTONE.getDefaultState()
                        : tile == tower.path.start ? Blocks.SEA_LANTERN.getDefaultState()
                        : brick(tower.pos(x0 + dx, -1, z0 + dz).getX(), 0, tower.pos(x0 + dx, -1, z0 + dz).getZ());
                put(world, tower.pos(x0 + dx, -1, z0 + dz), floor);
                boolean pillar = visited && !occupied && !tower.pathSolved && !tower.big();
                for (int ry = 0; ry < 2; ry++) {
                    BlockPos pos = tower.pos(x0 + dx, ry, z0 + dz);
                    Block there = world.getBlockState(pos).getBlock();
                    if (pillar) {
                        if (world.isAirBlock(pos)) world.setBlockState(pos, Blocks.BONE_BLOCK.getDefaultState(), 2);
                    } else if (there == Blocks.BONE_BLOCK) world.setBlockToAir(pos);
                }
            }
        }
    }

    /** Levers and their indicator blocks follow the timers. */
    private static void applyHourglass(WorldServer world, Tower tower) {
        long now = world.getTotalWorldTime();
        for (int i = 0; i < TowerLevers.COUNT; i++) {
            boolean on = tower.hourglassSolved || tower.levers.active(i, now);
            IBlockState lever = world.getBlockState(tower.lever(i));
            if (lever.getBlock() == Blocks.LEVER && lever.getValue(BlockLever.POWERED) != on)
                world.setBlockState(tower.lever(i), lever.withProperty(BlockLever.POWERED, on), 3);
            put(world, tower.leverWall(i).up(), on ? Blocks.SEA_LANTERN.getDefaultState() : Blocks.COAL_BLOCK.getDefaultState());
        }
    }

    /** Altar plates light up once their offering is complete. */
    private static void applyAltars(WorldServer world, Tower tower) {
        for (int altar = 0; altar < 3; altar++) {
            if (world.getBlockState(tower.altarPlate(altar)).getBlock() != AbyssPuzzleFixtures.RUNE) continue;
            put(world, tower.altarPlate(altar), AbyssPuzzleFixtures.rune((tower.given[altar] >= tower.need(altar) ? 4 : 1) + altar));
        }
    }

    // ------------------------------------------------------------------------------------------------ ticking

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.provider.getDimension() != 0 && !LairWorld.is(event.world)
                || event.world.playerEntities.isEmpty()) return;
        WorldServer world = (WorldServer) event.world;
        NecromancerTower data = get(world);
        for (Tower tower : data.towers) {
            if (tower.spire()) NecromancerSpire.update(world,data,tower);
            else if(world.getTotalWorldTime()%5==0) update(world,data,tower);
        }
    }

    private static void update(WorldServer world, NecromancerTower data, Tower tower) {
        List<EntityPlayer> near = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities) {
            double dx = player.posX - tower.base.getX(), dz = player.posZ - tower.base.getZ();
            if (dx * dx + dz * dz < 72 * 72 && player.isEntityAlive() && !player.isSpectator()) near.add(player);
        }
        if (near.isEmpty()) return;
        if (tower.built < tower.layers()) {
            int span = tower.reach() + 1;
            BlockPos low = tower.base.add(-span, FIRST_LAYER, -span), high = tower.base.add(span, tower.lastLayer(), span);
            if (!world.isAreaLoaded(low, high, false)) return;
            for (int i = 0; i < LAYERS_PER_STEP && tower.built < tower.layers(); i++) layer(world, tower, FIRST_LAYER + tower.built++);
            data.markDirty();
            return;
        }
        if (!tower.decorated) {
            decorate(world, tower);
            tower.decorated = true;
            data.markDirty();
        }
        List<EntityPlayer>[] chambers = chamberPlayers(tower, near);
        if (tower.crownVictory && !chambers[tower.bossChamber()].isEmpty())
            NecromancerCrown.ensureExit(world, tower, false);
        boolean changed = false;
        changed |= path(world, tower, chambers[0]);
        apply(world, tower, chambers[0]);
        for (int chamber = 1; chamber < tower.chambers(); chamber++) {
            if (chambers[chamber].isEmpty() || !tower.opened(chamber)) continue;
            switch (tower.kinds()[chamber]) {
                case HOURGLASS: applyHourglass(world, tower); break;
                case TRIBUTE: changed |= tribute(world, tower, chambers[chamber]); break;
                case WAVES: if (!tower.wavesCleared) changed |= waves(world, tower, chambers[chamber]); break;
                case BOSS: if (!tower.bossDead) changed |= boss(world, tower, chambers[chamber]); break;
                default: break;
            }
        }
        if (changed) data.markDirty();
    }

    @SuppressWarnings("unchecked")
    private static List<EntityPlayer>[] chamberPlayers(Tower tower, List<EntityPlayer> players) {
        List<EntityPlayer>[] result = new List[tower.chambers()];
        for (int i = 0; i < result.length; i++) result[i] = new ArrayList<>();
        for (EntityPlayer player : players) {
            int chamber = tower.chamberOf(player);
            if (chamber >= 0 && chamber < result.length) result[chamber].add(player);
        }
        return result;
    }

    private static void credit(Iterable<? extends EntityPlayer> players, SystemQuests.Kind kind) {
        for (EntityPlayer player : players) if (player instanceof EntityPlayerMP) SystemQuests.event((EntityPlayerMP) player, kind, 1);
    }

    private static List<EntityPlayer> inChamber(World world, Tower tower, Chamber kind) {
        List<EntityPlayer> result = new ArrayList<>();
        int index = tower.indexOf(kind);
        for (EntityPlayer player : world.playerEntities) if (tower.chamberOf(player) == index) result.add(player);
        return result;
    }

    private static boolean path(WorldServer world, Tower tower, List<EntityPlayer> players) {
        if (tower.pathSolved) return false;
        boolean changed = false;
        for (EntityPlayer player : players) {
            if (player.isCreative() || !player.onGround) continue;
            int tile = tower.tileUnder(player);
            Integer last = tower.lastTile.get(player.getUniqueID());
            if (last != null && last == tile) continue;
            tower.lastTile.put(player.getUniqueID(), tile);
            if (tile < 0) continue;
            BlockPos at = player.getPosition();
            switch (tower.path.enter(tile)) {
                case NEW:
                    changed = true;
                    tower.lastVisit = tile;
                    world.playSound(null, at, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, .8F, .6F + Integer.bitCount(tower.path.visited()) * .06F);
                    if (tower.path.complete()) {
                        tower.pathSolved = true;
                        world.playSound(null, at, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, .8F, 1.2F);
                        for (EntityPlayer p : players) p.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.path_done"), true);
                        credit(players, SystemQuests.Kind.TOWER_PATH);
                    } else {
                        player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.path_progress",
                                Integer.bitCount(tower.path.visited()), Integer.bitCount(tower.path.free())), true);
                    }
                    break;
                case WRONG_START:
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.path_start"), true);
                    break;
                case REVISIT:
                    tower.path.reset();
                    tower.lastVisit = -1;
                    changed = true;
                    world.playSound(null, at, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, .8F, .6F);
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.path_fault"), true);
                    break;
                default:
                    break;
            }
        }
        return changed;
    }

    // ------------------------------------------------------------------------------------------- the hourglass

    private static int leverAt(Tower tower, BlockPos pos) {
        for (int i = 0; i < TowerLevers.COUNT; i++) if (tower.lever(i).equals(pos)) return i;
        return -1;
    }

    @SubscribeEvent
    public static void useLever(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHand() != EnumHand.MAIN_HAND
                || event.getWorld().getBlockState(event.getPos()).getBlock() != Blocks.LEVER) return;
        NecromancerTower data = get(event.getWorld());
        Tower tower = data.around(event.getPos());
        if (tower == null || tower.version < 2) return;
        int lever = leverAt(tower, event.getPos());
        if (lever < 0) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        EntityPlayer player = event.getEntityPlayer();
        if (player.isSpectator() || (!tower.opened(tower.indexOf(Chamber.HOURGLASS)) && !player.isCreative())) return;
        WorldServer world = (WorldServer) event.getWorld();
        if (tower.hourglassSolved) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.hourglass_done"), true);
            return;
        }
        long now = world.getTotalWorldTime();
        boolean full = tower.levers.pull(lever, now);
        world.playSound(null, event.getPos(), SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, .9F, .8F + lever * .12F);
        if (full) {
            tower.hourglassSolved = true;
            world.playSound(null, event.getPos(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, .8F, 1.2F);
            List<EntityPlayer> room = inChamber(world, tower, Chamber.HOURGLASS);
            for (EntityPlayer nearby : room) nearby.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.hourglass_full"), true);
            credit(room, SystemQuests.Kind.TOWER_HOURGLASS);
        } else {
            int lit = 0;
            for (int i = 0; i < TowerLevers.COUNT; i++) if (tower.levers.active(i, now)) lit++;
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.hourglass", lit, TowerLevers.COUNT), true);
        }
        applyHourglass(world, tower);
        data.markDirty();
    }

    // --------------------------------------------------------------------------------------------- the tribute

    private static boolean tribute(WorldServer world, Tower tower, List<EntityPlayer> players) {
        applyAltars(world, tower);
        if (tower.tributeSolved) return false;
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            for (int i = 0; i < 3; i++) tower.given[i] = tower.need(i);
            tower.tributeSolved = true;
            return true;
        }
        long now = world.getTotalWorldTime();
        if (now < tower.nextTribute) return false;
        tower.nextTribute = now + 120;
        long id = tower.base.toLong();
        int alive = world.getEntities(EntityLiving.class, e -> e != null && e.isEntityAlive() && e.getEntityData().hasKey(TRIBUTE_TAG)
                && e.getEntityData().getLong(TRIBUTE_TAG) == id).size();
        if (alive >= 5) return false;
        int kind = world.rand.nextInt(3);
        // Favour a kind whose offering is still missing.
        for (int i = 0; i < 3; i++) if (tower.given[i] < tower.need(i) && world.rand.nextBoolean()) { kind = i; break; }
        EntityLiving mob = kind == 0 ? new EntitySkeleton(world) : kind == 1 ? new EntityZombie(world) : new EntitySpider(world);
        double angle = world.rand.nextDouble() * Math.PI * 2;
        int floor = tower.indexOf(Chamber.TRIBUTE) * CHAMBER;
        BlockPos pos = tower.pos((int) Math.round(Math.cos(angle) * (tower.ring() + .5)), floor, (int) Math.round(Math.sin(angle) * (tower.ring() + .5)));
        mob.setPosition(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        mob.enablePersistence();
        mob.getEntityData().setLong(TRIBUTE_TAG, id);
        if (mob instanceof EntitySkeleton) mob.onInitialSpawn(world.getDifficultyForLocation(pos), null);
        if (world.spawnEntity(mob)) {
            mob.setAttackTarget(players.get(world.rand.nextInt(players.size())));
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, mob.posX, mob.posY + .5, mob.posZ, 10, .4, .4, .4, .05);
        }
        return false;
    }

    /** The mobs of the tribute chamber always drop the thing their altar asks for. */
    @SubscribeEvent
    public static void tributeDrops(LivingDropsEvent event) {
        net.minecraft.entity.Entity mob = event.getEntity();
        if (mob.world.isRemote || !mob.getEntityData().hasKey(TRIBUTE_TAG)) return;
        Item item = mob instanceof EntitySkeleton ? OFFERINGS[0] : mob instanceof EntityZombie ? OFFERINGS[1] : OFFERINGS[2];
        event.getDrops().add(new EntityItem(mob.world, mob.posX, mob.posY + .3, mob.posZ, new ItemStack(item, 1 + mob.world.rand.nextInt(2))));
    }

    @SubscribeEvent
    public static void useAltar(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHand() != EnumHand.MAIN_HAND
                || event.getWorld().getBlockState(event.getPos()).getBlock() != AbyssPuzzleFixtures.RUNE) return;
        NecromancerTower data = get(event.getWorld());
        Tower tower = data.around(event.getPos());
        if (tower == null || tower.version < 2) return;
        int altar = -1;
        for (int i = 0; i < 3; i++) if (tower.altarPlate(i).equals(event.getPos())) altar = i;
        if (altar < 0) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        WorldServer world = (WorldServer) event.getWorld();
        EntityPlayer player = event.getEntityPlayer();
        if (!tower.opened(tower.indexOf(Chamber.TRIBUTE)) && !player.isCreative()) return;
        if (tower.tributeSolved) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.tribute_done"), true);
            return;
        }
        ItemStack held = player.getHeldItemMainhand();
        int need = tower.need(altar) - tower.given[altar];
        if (!held.isEmpty() && held.getItem() == OFFERINGS[altar] && need > 0) {
            int take = Math.min(need, held.getCount());
            if (!player.isCreative()) held.shrink(take);
            tower.given[altar] += take;
            world.playSound(null, event.getPos(), SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, .9F, .7F + altar * .25F);
            if (tower.tributeFull()) {
                tower.tributeSolved = true;
                List<EntityPlayer> room = inChamber(world, tower, Chamber.TRIBUTE);
                for (EntityPlayer nearby : room) nearby.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.tribute_full"), true);
                credit(room, SystemQuests.Kind.TOWER_TRIBUTE);
            } else {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.tribute_given", tower.given[altar], tower.need(altar)), true);
            }
            applyAltars(world, tower);
        } else {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.tribute_ask." + altar,
                    tower.given[altar], tower.need(altar)), true);
        }
        data.markDirty();
    }

    // ----------------------------------------------------------------------------------------------- the waves

    private static EntityLiving mob(WorldServer world, int wave, int slot) {
        EntityLiving mob;
        // The tribe serves the Necromancer too: a spear in the first two waves, a trap maker in the second.
        if (wave < 2 && slot == 1) return new EntityGoblinWarrior(world);
        if (wave == 1 && slot == 2) return new EntityGoblinTrapper(world);
        if (wave == 0 || wave == 1 && slot >= 3) {
            EntityZombie zombie = new EntityZombie(world);
            zombie.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            zombie.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            mob = zombie;
        } else if (wave == 2 && slot == 0) {
            EntityZombie knight = new EntityZombie(world);
            knight.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            knight.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            knight.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            knight.setItemStackToSlot(EntityEquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            knight.setItemStackToSlot(EntityEquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            knight.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(90);
            knight.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.29);
            knight.setHealth(90);
            mob = knight;
        } else if (wave == 2 && slot == 4) {
            mob = new EntityStray(world);
        } else {
            mob = new EntitySkeleton(world);
        }
        return mob;
    }

    private static boolean waves(WorldServer world, Tower tower, List<EntityPlayer> players) {
        boolean changed = false;
        int floor = tower.indexOf(Chamber.WAVES) * CHAMBER;
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            tower.wavesCleared = true;
            return true;
        }
        Iterator<UUID> it = tower.mobs.iterator();
        while (it.hasNext()) {
            net.minecraft.entity.Entity mob = world.getEntityFromUuid(it.next());
            if (mob != null && mob.isEntityAlive()) {
                tower.missing = 0;
                if (mob instanceof EntityLiving && ((EntityLiving) mob).getAttackTarget() == null)
                    ((EntityLiving) mob).setAttackTarget(players.get(world.rand.nextInt(players.size())));
            } else if (mob == null && ++tower.missing >= 8) {
                it.remove();
                changed = true;
            } else if (mob != null) {
                it.remove();
                changed = true;
            }
        }
        if (!tower.mobs.isEmpty()) return changed;
        if (tower.wave >= WAVES) {
            tower.wavesCleared = true;
            for (EntityPlayer player : players) player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.waves_done"), true);
            credit(players, SystemQuests.Kind.TOWER_WAVES);
            world.playSound(null, tower.pos(0, floor, 0), SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1, .8F);
            return true;
        }
        int count = tower.wave == 0 ? 4 : 5;
        for (int slot = 0; slot < count; slot++) {
            double angle = slot * 2 * Math.PI / count + tower.wave * .5;
            BlockPos pos = tower.pos((int) Math.round(Math.cos(angle) * tower.ring()), floor, (int) Math.round(Math.sin(angle) * tower.ring()));
            EntityLiving mob = mob(world, tower.wave, slot);
            mob.setPosition(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            mob.enablePersistence();
            mob.getEntityData().setLong(MOB_TAG, tower.base.toLong());
            if (mob instanceof EntitySkeleton) mob.onInitialSpawn(world.getDifficultyForLocation(pos), null);
            if (world.spawnEntity(mob)) {
                tower.mobs.add(mob.getUniqueID());
                mob.setAttackTarget(players.get(world.rand.nextInt(players.size())));
                world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, mob.posX, mob.posY + .5, mob.posZ, 10, .4, .4, .4, .05);
            }
        }
        tower.wave++;
        tower.missing = 0;
        for (EntityPlayer player : players)
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.wave", tower.wave, WAVES), true);
        return true;
    }

    // ------------------------------------------------------------------------------------------------ the boss

    static boolean boss(WorldServer world, Tower tower, List<EntityPlayer> players) {
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) return false;
        net.minecraft.entity.Entity existing = tower.boss == null ? null : world.getEntityFromUuid(tower.boss);
        if (existing != null && existing.isEntityAlive()) return false;
        if (tower.boss != null && existing == null && !world.isBlockLoaded(tower.bossPos())) return false;
        EntityNecromancer lord = new EntityNecromancer(world);
        BlockPos pos = tower.bossPos();
        lord.setLocationAndAngles(pos.getX() + .5, pos.getY(), pos.getZ() + .5, tower.facing.getOpposite().getHorizontalAngle(), 0);
        lord.getEntityData().setLong(BOSS_TAG, tower.base.toLong());
        if (!world.spawnEntity(lord)) return false;
        tower.boss = lord.getUniqueID();
        for (EntityPlayer player : players) player.sendStatusMessage(new TextComponentTranslation("necrocraft.tower.boss"), true);
        return true;
    }

    /** Records exactly one paid victory for a registered boss; a crown victory pays and exits upstairs. */
    static boolean bossKilled(WorldServer world, long base, UUID defeated) {
        NecromancerTower data = get(world);
        Tower tower = data.at(BlockPos.fromLong(base));
        if (tower == null || tower.bossDead || tower.boss != null && !tower.boss.equals(defeated)) return false;
        tower.bossDead = true;
        tower.crownVictory = tower.sky() && tower.crownStage == NecromancerCrown.DUEL;
        tower.boss = null;
        // The tower is a gate of rank B: those who stand with the Necromancer's fall are paid for it.
        for (EntityPlayer player : world.playerEntities)
            if (player instanceof net.minecraft.entity.player.EntityPlayerMP && tower.chamberOf(player) >= 0) GateSystem.lairCleared((net.minecraft.entity.player.EntityPlayerMP) player, LairPortalKind.NECROMANCER.rank());
        BlockPos chest = tower.crownVictory ? NecromancerCrown.rewardChest(tower) : tower.bossPos();
        world.setBlockState(chest, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, tower.facing.getOpposite()), 2);
        TileEntity tile = world.getTileEntity(chest);
        if (tile instanceof TileEntityChest) {
            TileEntityChest box = (TileEntityChest) tile;
            Random random = world.rand;
            List<ItemStack> loot = new ArrayList<>();
            loot.add(new ItemStack(Items.DIAMOND, 4 + random.nextInt(4)));
            loot.add(new ItemStack(Items.GOLD_INGOT, 8 + random.nextInt(8)));
            loot.add(new ItemStack(Items.EMERALD, 6 + random.nextInt(6)));
            loot.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 16 + random.nextInt(16)));
            loot.add(new ItemStack(Items.GOLDEN_APPLE, 1 + random.nextInt(2), 1));
            for (int i = 0; i < loot.size(); i++) box.setInventorySlotContents(13 - loot.size() / 2 + i, loot.get(i));
        }
        if (tower.crownVictory) NecromancerCrown.ensureExit(world, tower, true);
        data.markDirty();
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMobDeath(LivingDeathEvent event) {
        if (!(event.getEntity().world instanceof WorldServer)
                || !event.getEntity().getEntityData().hasKey(MOB_TAG, Constants.NBT.TAG_LONG)) return;
        WorldServer world = (WorldServer) event.getEntity().world;
        NecromancerTower data = get(world);
        Tower tower = data.at(BlockPos.fromLong(event.getEntity().getEntityData().getLong(MOB_TAG)));
        if (tower != null && tower.mobs.remove(event.getEntity().getUniqueID())) data.markDirty();
    }

    @SubscribeEvent
    public static void resetPath(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHand() != EnumHand.MAIN_HAND
                || event.getWorld().getBlockState(event.getPos()).getBlock() != AbyssPuzzleFixtures.RUNE) return;
        NecromancerTower data = get(event.getWorld());
        Tower tower = data.around(event.getPos());
        if (tower == null || tower.spire() || !tower.resetPlate().equals(event.getPos())) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (tower.pathSolved) {
            event.getEntityPlayer().sendStatusMessage(new TextComponentTranslation("necrocraft.tower.path_done"), true);
            return;
        }
        tower.path.reset();
        tower.lastVisit = -1;
        tower.lastTile.clear();
        data.markDirty();
        event.getWorld().playSound(null, event.getPos(), SoundEvents.BLOCK_STONE_BREAK, SoundCategory.BLOCKS, .8F, .7F);
        event.getEntityPlayer().sendStatusMessage(new TextComponentTranslation("necrocraft.tower.path_reset"), true);
    }

    /** Nothing spawns by itself inside a built tower: the dark chambers would fill with creepers that blow it up. */
    @SubscribeEvent
    public static void noNaturalSpawns(net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn event) {
        if (!(event.getWorld() instanceof WorldServer) || event.isSpawner()) return;
        Tower tower = get(event.getWorld()).around(new BlockPos(event.getX(), event.getY(), event.getZ()));
        if (tower != null && tower.built >= tower.layers()) event.setResult(net.minecraftforge.fml.common.eventhandler.Event.Result.DENY);
    }

    /** A broken soul crystal would explode like an end crystal; inside a tower no explosion starts at all. */
    @SubscribeEvent
    public static void noBang(net.minecraftforge.event.world.ExplosionEvent.Start event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        Tower tower = get(event.getWorld()).around(new BlockPos(event.getExplosion().getPosition()));
        if (tower != null && tower.built >= tower.layers()) event.setCanceled(true);
    }

    /** Explosions (creepers, TNT, fireballs) never break the tower. */
    @SubscribeEvent
    public static void noBlast(net.minecraftforge.event.world.ExplosionEvent.Detonate event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        NecromancerTower data = get(event.getWorld());
        event.getAffectedBlocks().removeIf(pos -> {
            Tower tower = data.around(pos);
            return tower != null && tower.built >= tower.layers();
        });
    }

    @SubscribeEvent
    public static void protectTower(BlockEvent.BreakEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getPlayer() == null || event.getPlayer().isCreative()) return;
        Tower tower = get(event.getWorld()).around(event.getPos());
        if (tower != null && tower.built >= tower.layers()) {
            event.setCanceled(true);
            event.getPlayer().sendStatusMessage(new TextComponentTranslation("necrocraft.tower.sealed"), true);
        }
    }
}
