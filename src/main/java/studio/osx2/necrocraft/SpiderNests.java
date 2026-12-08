package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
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
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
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
    static final int SPACING = 96, SWAMP_SPACING = 60;
    private static final int WAKE_RANGE = 40, HUNT_RANGE = 24;

    final List<Nest> nests = new ArrayList<>();

    static final class Nest {
        final BlockPos chest;
        final int kind;
        boolean cleared;
        boolean improvedLoot;
        String mine="";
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

    boolean tooClose(BlockPos pos) { return tooClose(pos, SPACING); }

    boolean tooClose(BlockPos pos, int spacing) {
        for (Nest nest : nests) {
            double dx = nest.chest.getX() - pos.getX(), dz = nest.chest.getZ() - pos.getZ();
            if (dx * dx + dz * dz < (double) spacing * spacing) return true;
        }
        return false;
    }

    boolean mineOccupied(String mine) {
        for(Nest nest:nests) if(mine.equals(nest.mine)) return true;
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
            nest.improvedLoot = row.getBoolean("ImprovedLoot");
            nest.mine = row.getString("Mine");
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
            row.setBoolean("ImprovedLoot", nest.improvedLoot);
            if(!nest.mine.isEmpty()) row.setString("Mine",nest.mine);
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
            if (world.provider.getDimension() != 0 || !(world instanceof WorldServer) || config.chunkChance <= 0) return;
            WorldServer server=(WorldServer)world;
            BlockPos column=new BlockPos(chunkX*16+8,0,chunkZ*16+8);
            SpiderNests data=get(world);
            if(world.getBiome(column)==InfectedSwamp.biome()
                    && (nearHeartIsland(world,column) || random.nextInt(Math.max(1,config.chunkChance/3))==0)) {
                // The swamp is mostly water and roots, so one spot per chunk often fails: try several.
                for(int attempt=0;attempt<6;attempt++) {
                    BlockPos spot=attempt==0?column:column.add(random.nextInt(11)-5,0,random.nextInt(11)-5);
                    if(data.tooClose(spot,SWAMP_SPACING)) break;
                    if(nearHeart(world,spot)) continue;
                    if(place(server,spot,random,false)) return;
                }
            }
            if(random.nextInt(Math.max(1,config.chunkChance/8))==0) {
                NestSites site=NestSites.mine(server,column,true,data);
                if(site!=null) place(server,site,random,data);
            }
        }
    }

    /** Keeps nests off the Heart clearing itself (the deliberate island nest sits 24 blocks to the side). */
    private static boolean nearHeart(World world,BlockPos spot) {
        for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) {
            BlockPos heart=SwampScenery.heartCenter(Math.floorDiv(spot.getX()-16,96)+dx,Math.floorDiv(spot.getZ()-16,96)+dz,world.getSeed());
            int ox=spot.getX()-heart.getX(), oz=spot.getZ()-heart.getZ();
            boolean island=Math.abs(ox-24)<=8 && Math.abs(oz)<=8;
            if(!island && Math.abs(ox)<=19 && Math.abs(oz)<=19) return true;
        }
        return false;
    }

    private static boolean nearHeartIsland(World world,BlockPos column) {
        BlockPos heart=SwampScenery.heartCenter(Math.floorDiv(column.getX()-16,96),
                Math.floorDiv(column.getZ()-16,96),world.getSeed());
        return Math.abs(column.getX()-heart.getX()-24)<=8 && Math.abs(column.getZ()-heart.getZ())<=8
                && SwampScenery.zone(heart,p->world.getBiomeProvider().getBiome(p)==InfectedSwamp.biome())==SwampScenery.Zone.DEEP;
    }

    static boolean place(WorldServer world, BlockPos column, Random random, boolean force) {
        SpiderNests data = get(world);
        if(world.getBiome(column)!=InfectedSwamp.biome() || (!force && data.tooClose(column,SWAMP_SPACING))) return false;
        NestSites site=NestSites.swamp(world,column,random);
        return site!=null && place(world,site,random,data);
    }

    static boolean place(WorldServer world,NestSites site,Random random,SpiderNests data) {
        BlockPos chest=site.floor.up();
        if(data.at(chest)!=null) return false;
        site.blocks.forEach((p,state)->world.setBlockState(p,state,2));
        build(world,site,random);
        Nest nest = new Nest(chest, random.nextInt(KINDS));
        nest.improvedLoot=true;
        nest.mine=site.mine;
        data.nests.add(nest);
        data.markDirty();
        return true;
    }

    private static void build(WorldServer world, NestSites site, Random random) {
        BlockPos floor=site.floor;
        IBlockState web = Blocks.WEB.getDefaultState();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > 4.4 || dx * site.entrance.getFrontOffsetX() + dz * site.entrance.getFrontOffsetZ() > 0
                        && Math.abs(dx * site.entrance.getFrontOffsetZ() - dz * site.entrance.getFrontOffsetX())<=1) continue;
                BlockPos base = floor.add(dx,0,dz);
                BlockPos at = base.up();
                if (world.getBlockState(base).getMaterial().isLiquid()) continue;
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
        dress(world, site, random, web);
        if(site.mine.isEmpty()) weaveTrees(world, floor, random, web);
        else {
            BlockPos alcove=floor.offset(site.entrance,3).offset(site.entrance.rotateY(),2);
            if(world.isAirBlock(alcove.up())) world.setBlockState(alcove.up(),LairDecor.PLAGUE_LAMP.getDefaultState(),2);
        }
        BlockPos chestPos = floor.up();
        EnumFacing facing = site.entrance;
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, facing), 2);
        TileEntity tile = world.getTileEntity(chestPos);
        if (tile instanceof TileEntityChest) SwampLoot.fill((TileEntityChest) tile, random,false);
    }

    /**
     * The composition of a nest: pillars of stone drip ring the chest and one of them carries a green lantern, cocoons
     * hang from the web canopy on silk, and a trail of bones leads in from the entrance.
     */
    private static void dress(WorldServer world, NestSites site, Random random, IBlockState web) {
        BlockPos floor = site.floor;
        IBlockState drip = LairDecor.GREY_DRIPSTONE.getDefaultState();
        boolean lamp = true;
        double turn = random.nextDouble() * Math.PI / 2;
        for (int k = 0; k < 4; k++) {
            double angle = turn + k * Math.PI / 2 + (random.nextDouble() - .5) * .5;
            BlockPos base = floor.add(Math.round(Math.cos(angle) * 3.7), 1, Math.round(Math.sin(angle) * 3.7));
            if (world.getBlockState(base.down()).getMaterial().isLiquid() || !world.isAirBlock(base)) continue;
            int height = 2 + random.nextInt(2);
            boolean clear = true;
            for (int y = 0; y < height + 1; y++) clear &= world.isAirBlock(base.up(y)) || world.getBlockState(base.up(y)).getBlock() == Blocks.WEB;
            if (!clear) continue;
            for (int y = 0; y < height; y++) world.setBlockState(base.up(y), drip, 2);
            if (lamp && site.mine.isEmpty()) {
                world.setBlockState(base.up(height), LairDecor.PLAGUE_LAMP.getDefaultState(), 2);
                lamp = false;
            } else {
                world.setBlockState(base.up(height), web, 2);
            }
        }
        // Cocoons on silk strands, high enough to walk under.
        int cocoons = 0;
        for (int attempt = 0; attempt < 24 && cocoons < 4; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, radius = 1.6 + random.nextDouble() * 2.2;
            BlockPos column = floor.add(Math.round(Math.cos(angle) * radius), 0, Math.round(Math.sin(angle) * radius));
            if (column.equals(floor)) continue;
            BlockPos cocoon = column.up(3);
            boolean clear = true;
            for (int y = 3; y <= 6; y++) clear &= world.isAirBlock(column.up(y)) || world.getBlockState(column.up(y)).getBlock() == Blocks.WEB;
            if (!clear) continue;
            world.setBlockState(column.up(6), web, 2);
            world.setBlockState(column.up(5), SwampCocoons.SILK.getDefaultState(), 2);
            world.setBlockState(column.up(4), SwampCocoons.SILK.getDefaultState(), 2);
            world.setBlockState(cocoon, SwampCocoons.at(cocoon), 2);
            cocoons++;
        }
        // Bones along the way in.
        for (int step = 2; step <= 6; step++) {
            BlockPos at = floor.offset(site.entrance, step).up();
            if (world.isAirBlock(at) && !world.getBlockState(at.down()).getMaterial().isLiquid() && random.nextInt(100) < 55) {
                world.setBlockState(at, LairDecor.BONES.getDefaultState(), 2);
            }
        }
    }

    /** Cobwebs hang from the trees around the nest, so the place can be spotted from afar. Only loaded chunks are touched. */
    private static void weaveTrees(WorldServer world, BlockPos floor, Random random, IBlockState web) {
        for (int attempt = 0; attempt < 70; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, radius = 5 + random.nextDouble() * 9;
            BlockPos column = floor.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            if (!world.isBlockLoaded(column,false)) continue;
            BlockPos top = world.getTopSolidOrLiquidBlock(column);
            for (int y = 0; y <= 9; y++) {
                BlockPos at = top.up(y);
                if (!world.isAirBlock(at)) continue;
                boolean hangs = false;
                for (EnumFacing side : EnumFacing.values()) {
                    if(!world.isBlockLoaded(at.offset(side),false)) continue;
                    net.minecraft.block.Block next = world.getBlockState(at.offset(side)).getBlock();
                    if (next == SwampBlocks.LOG || next == SwampBlocks.LEAVES || next == SwampBlocks.TWIG) hangs = true;
                }
                if (hangs) {
                    world.setBlockState(at, web, 2);
                    break;
                }
            }
        }
    }

    private static void upgradeSealedLoot(World world,Nest nest) {
        if(nest.improvedLoot || nest.cleared || !world.isBlockLoaded(nest.chest,false)) return;
        TileEntity tile=world.getTileEntity(nest.chest);
        if(tile instanceof TileEntityChest) {
            TileEntityChest chest=(TileEntityChest)tile;
            chest.clear();
            SwampLoot.fill(chest,world.rand,false);
        }
        nest.improvedLoot=true;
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
                upgradeSealedLoot(world,nest);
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
        upgradeSealedLoot(world,nest);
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
