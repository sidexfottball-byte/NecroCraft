package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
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
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.IWorldGenerator;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Spider nests: small webbed camps on the Overworld surface. A guardian grey spider wakes when a player comes close and
 * the chest in the middle stays shut until it falls.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpiderNests extends WorldSavedData {
    static final String NAME = "necrocraft_spider_nests";
    static final String GUARDIAN_TAG = "necrocraft.nest_guardian";
    static final int KINDS = 7;
    static final int SPACING = 96;
    private static final int WAKE_RANGE = 40, HUNT_RANGE = 24;

    final List<Nest> nests = new ArrayList<>();

    static final class Nest {
        final BlockPos chest;
        final int kind;
        boolean cleared;
        @Nullable UUID guardian;
        int missing;

        Nest(BlockPos chest, int kind) {
            this.chest = chest;
            this.kind = kind;
        }
    }

    public SpiderNests(String name) { super(name); }

    public SpiderNests() { this(NAME); }

    static SpiderNests get(World world) {
        MapStorage storage = world.getMapStorage();
        SpiderNests data = storage == null ? null : (SpiderNests) storage.getOrLoadData(SpiderNests.class, NAME);
        if (data == null) {
            data = new SpiderNests(NAME);
            if (storage != null) storage.setData(NAME, data);
        }
        return data;
    }

    @Nullable
    Nest at(BlockPos pos) {
        for (Nest nest : nests) if (nest.chest.equals(pos)) return nest;
        return null;
    }

    boolean tooClose(BlockPos pos) {
        for (Nest nest : nests) {
            double dx = nest.chest.getX() - pos.getX(), dz = nest.chest.getZ() - pos.getZ();
            if (dx * dx + dz * dz < (double) SPACING * SPACING) return true;
        }
        return false;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        nests.clear();
        NBTTagList list = tag.getTagList("Nests", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            Nest nest = new Nest(BlockPos.fromLong(row.getLong("Chest")), Math.floorMod(row.getInteger("Kind"), KINDS));
            nest.cleared = row.getBoolean("Cleared");
            if (row.hasUniqueId("Guardian")) nest.guardian = row.getUniqueId("Guardian");
            nests.add(nest);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Nest nest : nests) {
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("Chest", nest.chest.toLong());
            row.setInteger("Kind", nest.kind);
            row.setBoolean("Cleared", nest.cleared);
            if (nest.guardian != null) row.setUniqueId("Guardian", nest.guardian);
            list.appendTag(row);
        }
        tag.setTag("Nests", list);
        return tag;
    }

    /** World generation: one nest in roughly every {@code chunkChance} new Overworld chunks. */
    public static final class Generator implements IWorldGenerator {
        @Override
        public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator, IChunkProvider provider) {
            NecroCraftConfig.Nests config = NecroCraftConfig.NESTS;
            if (world.provider.getDimension() != 0 || !(world instanceof WorldServer)
                    || config.chunkChance <= 0 || random.nextInt(config.chunkChance) != 0) return;
            place((WorldServer) world, new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8), random, false);
        }
    }

    /** Builds a nest on the surface above {@code column}. Returns false when the site is unsuitable. */
    static boolean place(WorldServer world, BlockPos column, Random random, boolean force) {
        SpiderNests data = get(world);
        if (!force && data.tooClose(column)) return false;
        BlockPos top = world.getTopSolidOrLiquidBlock(column);
        BlockPos floor = top.down();
        IBlockState ground = world.getBlockState(floor);
        if (floor.getY() < 50 || floor.getY() > 200 || !ground.isSideSolid(world, floor, EnumFacing.UP)
                || ground.getMaterial().isLiquid() || ground.getBlock() == Blocks.ICE || ground.getBlock() == Blocks.PACKED_ICE
                || ground.getBlock() == Blocks.LEAVES || ground.getBlock() == Blocks.LEAVES2) return false;
        if (!force) {
            Biome biome = world.getBiome(floor);
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.RIVER)
                    || BiomeDictionary.hasType(biome, BiomeDictionary.Type.BEACH) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MUSHROOM))
                return false;
            for (int[] corner : new int[][]{{4, 4}, {-4, 4}, {4, -4}, {-4, -4}}) {
                BlockPos edge = world.getTopSolidOrLiquidBlock(column.add(corner[0], 0, corner[1]));
                if (Math.abs(edge.getY() - top.getY()) > 3 || world.getBlockState(edge.down()).getMaterial().isLiquid()) return false;
            }
        }
        build(world, floor, random);
        BlockPos chest = floor.up();
        Nest nest = new Nest(chest, random.nextInt(KINDS));
        data.nests.add(nest);
        data.markDirty();
        return true;
    }

    private static void build(WorldServer world, BlockPos floor, Random random) {
        IBlockState web = Blocks.WEB.getDefaultState();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > 4.4) continue;
                BlockPos base = world.getTopSolidOrLiquidBlock(floor.add(dx, 0, dz)).down();
                BlockPos at = base.up();
                if (world.getBlockState(base).getMaterial().isLiquid()) continue;
                if (distance <= 2.6) {
                    world.setBlockState(base, random.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE.getDefaultState()
                            : Blocks.COBBLESTONE.getDefaultState(), 2);
                }
                for (int up = 1; up <= 3; up++) {
                    BlockPos clear = base.up(up);
                    if (distance <= 3.2 && world.getBlockState(clear).getBlock().isReplaceable(world, clear)
                            && !world.isAirBlock(clear)) world.setBlockToAir(clear);
                }
                if (!world.isAirBlock(at)) continue;
                if (dx == 0 && dz == 0) continue;
                int roll = random.nextInt(100);
                if (distance > 2.6 && roll < 30) world.setBlockState(at, web, 2);
                else if (distance > 2.2 && roll < 44) world.setBlockState(at, LairDecor.GREY_COCOON.getDefaultState(), 2);
                else if (roll < 56) world.setBlockState(at, LairDecor.BONES.getDefaultState(), 2);
                else if (distance > 3 && roll < 64) world.setBlockState(at, LairDecor.heap(1 + random.nextInt(2)), 2);
                else if (distance > 3.4 && roll < 72) {
                    world.setBlockState(at, LairDecor.GREY_DRIPSTONE.getDefaultState(), 2);
                    if (random.nextBoolean() && world.isAirBlock(at.up())) world.setBlockState(at.up(), LairDecor.GREY_DRIPSTONE.getDefaultState(), 2);
                }
            }
        }
        // A web canopy over the chest.
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            BlockPos canopy = floor.add(dx, 4, dz);
            if (Math.abs(dx) + Math.abs(dz) <= 3 && world.isAirBlock(canopy) && random.nextInt(3) != 0) world.setBlockState(canopy, web, 2);
        }
        weaveTrees(world, floor, random, web);
        BlockPos chestPos = floor.up();
        EnumFacing facing = EnumFacing.HORIZONTALS[random.nextInt(4)];
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, facing), 2);
        TileEntity tile = world.getTileEntity(chestPos);
        if (tile instanceof TileEntityChest) fill((TileEntityChest) tile, random);
    }

    /** Cobwebs hang from the trees around the nest, so the place can be spotted from afar. Only loaded chunks are touched. */
    private static void weaveTrees(WorldServer world, BlockPos floor, Random random, IBlockState web) {
        for (int attempt = 0; attempt < 70; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, radius = 5 + random.nextDouble() * 9;
            BlockPos column = floor.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            if (!world.isBlockLoaded(column)) continue;
            BlockPos top = world.getTopSolidOrLiquidBlock(column);
            for (int y = 0; y <= 9; y++) {
                BlockPos at = top.up(y);
                if (!world.isAirBlock(at)) continue;
                boolean hangs = false;
                for (EnumFacing side : EnumFacing.values()) {
                    net.minecraft.block.Block next = world.getBlockState(at.offset(side)).getBlock();
                    if (next == Blocks.LOG || next == Blocks.LOG2 || next == Blocks.LEAVES || next == Blocks.LEAVES2) hangs = true;
                }
                if (hangs) {
                    world.setBlockState(at, web, 2);
                    break;
                }
            }
        }
    }

    static void fill(TileEntityChest chest, Random random) {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(Items.STRING, 6 + random.nextInt(7)));
        loot.add(new ItemStack(Items.SPIDER_EYE, 2 + random.nextInt(4)));
        loot.add(new ItemStack(Items.BONE, 4 + random.nextInt(6)));
        loot.add(new ItemStack(Items.IRON_INGOT, 1 + random.nextInt(4)));
        loot.add(new ItemStack(SpiderQueenLoot.Items.SILK, 1 + random.nextInt(2)));
        if (random.nextInt(100) < 45) loot.add(new ItemStack(Items.FERMENTED_SPIDER_EYE, 1 + random.nextInt(2)));
        if (random.nextInt(100) < 35) loot.add(new ItemStack(Items.GOLD_INGOT, 1 + random.nextInt(3)));
        if (random.nextInt(100) < 12) loot.add(new ItemStack(Items.DIAMOND, 1));
        if (random.nextInt(100) < 8) loot.add(new ItemStack(SpiderQueenLoot.Items.ESSENCE, 1));
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < chest.getSizeInventory(); i++) slots.add(i);
        java.util.Collections.shuffle(slots, random);
        for (int i = 0; i < loot.size() && i < slots.size(); i++) chest.setInventorySlotContents(slots.get(i), loot.get(i));
    }

    static EntityLiving guardian(World world, int kind) {
        switch (Math.floorMod(kind, KINDS)) {
            case 0: return new EntityShieldbearerSpider(world);
            case 1: return new EntityHookSpider(world);
            case 2: return new EntityHammerSpider(world);
            case 3: return new EntityDrillSpider(world);
            case 4: return new EntityAcidSpider(world);
            case 5: return new EntityCrystalSpider(world);
            default: return new EntityScorpionSpider(world);
        }
    }

    private static boolean spawnGuardian(WorldServer world, Nest nest) {
        int[][] offsets = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}, {3, 3}, {-3, -3}};
        for (int[] offset : offsets) {
            BlockPos pos = nest.chest.add(offset[0], 0, offset[1]);
            if (!world.isBlockLoaded(pos)) continue;
            EntityLiving spider = guardian(world, nest.kind);
            spider.setPosition(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            if (!Servants.hasRoom(spider, world, spider.getEntityBoundingBox())) continue;
            double health = spider.getMaxHealth() * NecroCraftConfig.NESTS.guardianHealth;
            spider.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(health);
            spider.setHealth((float) health);
            spider.enablePersistence();
            spider.getEntityData().setLong(GUARDIAN_TAG, nest.chest.toLong());
            if (!world.spawnEntity(spider)) continue;
            nest.guardian = spider.getUniqueID();
            nest.missing = 0;
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, spider.posX, spider.posY + .4, spider.posZ, 14, .5, .3, .5, .06);
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.provider.getDimension() != 0 || event.world.getTotalWorldTime() % 40 != 0
                || event.world.playerEntities.isEmpty()) return;
        WorldServer world = (WorldServer) event.world;
        SpiderNests data = get(world);
        boolean peaceful = world.getDifficulty() == EnumDifficulty.PEACEFUL;
        for (Nest nest : data.nests) {
            if (nest.cleared) continue;
            EntityPlayer near = nearest(world, nest.chest, WAKE_RANGE);
            if (near == null || !world.isBlockLoaded(nest.chest)) continue;
            if (peaceful) {
                nest.cleared = true;
                data.markDirty();
                continue;
            }
            net.minecraft.entity.Entity guard = nest.guardian == null ? null : world.getEntityFromUuid(nest.guardian);
            if (guard instanceof EntityLiving && guard.isEntityAlive()) {
                nest.missing = 0;
                EntityLiving mob = (EntityLiving) guard;
                EntityPlayer prey = nearest(world, guard.getPosition(), HUNT_RANGE);
                if (prey != null && mob.getAttackTarget() == null) mob.setAttackTarget(prey);
            } else if (nest.guardian == null || ++nest.missing >= 4) {
                nest.guardian = null;
                if (spawnGuardian(world, nest) || nest.missing != 0) data.markDirty();
                nest.missing = 0;
            }
        }
    }

    @Nullable
    private static EntityPlayer nearest(WorldServer world, BlockPos pos, double range) {
        EntityPlayer best = null;
        double distance = range * range;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || player.isCreative() || !player.isEntityAlive()) continue;
            double d = player.getDistanceSqToCenter(pos);
            if (d < distance) {
                distance = d;
                best = player;
            }
        }
        return best;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGuardianDeath(LivingDeathEvent event) {
        if (!(event.getEntity().world instanceof WorldServer)
                || !event.getEntity().getEntityData().hasKey(GUARDIAN_TAG, Constants.NBT.TAG_LONG)) return;
        WorldServer world = (WorldServer) event.getEntity().world;
        SpiderNests data = get(world);
        Nest nest = data.at(BlockPos.fromLong(event.getEntity().getEntityData().getLong(GUARDIAN_TAG)));
        if (nest == null || nest.cleared) return;
        nest.cleared = true;
        nest.guardian = null;
        data.markDirty();
        for (EntityPlayer player : world.playerEntities)
            if (player.getDistanceSqToCenter(nest.chest) < 60 * 60) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.nest.cleared"), true);
                if (player instanceof net.minecraft.entity.player.EntityPlayerMP) SystemQuests.event((net.minecraft.entity.player.EntityPlayerMP) player, SystemQuests.Kind.NEST, 1);
            }
    }

    @SubscribeEvent
    public static void guardChest(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHand() != EnumHand.MAIN_HAND) return;
        Nest nest = get(event.getWorld()).at(event.getPos());
        if (nest == null || nest.cleared || event.getEntityPlayer().isCreative()) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        event.getEntityPlayer().sendStatusMessage(new TextComponentTranslation("necrocraft.nest.guarded"), true);
    }

    @SubscribeEvent
    public static void protectChest(BlockEvent.BreakEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getPlayer() == null || event.getPlayer().isCreative()) return;
        Nest nest = get(event.getWorld()).at(event.getPos());
        if (nest != null && !nest.cleared) {
            event.setCanceled(true);
            event.getPlayer().sendStatusMessage(new TextComponentTranslation("necrocraft.nest.guarded"), true);
        }
    }
}
