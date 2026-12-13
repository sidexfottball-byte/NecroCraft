package studio.osx2.necrocraft;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.util.function.Function;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SwampCocoons {
    static final Block LOOT = new Cocoon("swamp_loot_cocoon", true);
    static final Block BROOD = new Cocoon("swamp_brood_cocoon", false);
    static final Block SILK = new Silk();
    private static final String MIGRATED = "NecroCraftSwampCocoonSilk";

    private SwampCocoons() {}

    @SubscribeEvent public static void register(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(LOOT, BROOD, SILK);
    }

    static void registerTile() {
        GameRegistry.registerTileEntity(Visual.class, new ResourceLocation(NecroCraft.ID, "swamp_cocoon_visual"));
    }

    static IBlockState at(BlockPos pos) {
        return (Math.floorMod(pos.hashCode(), 5) < 3 ? LOOT : BROOD).getDefaultState();
    }

    static boolean isCocoon(Block block) {
        return block == LOOT || block == BROOD;
    }

    static void hang(Map<BlockPos,IBlockState> plan, Function<BlockPos,IBlockState> stateAt,
                     BlockPos branch, int lowestY) {
        BlockPos firstHanger = branch.down();
        BlockPos cocoon = firstHanger.down();
        if (plan.containsKey(firstHanger) || plan.containsKey(cocoon)
                || !InfectedSwamp.canReplace(stateAt.apply(firstHanger))
                || !InfectedSwamp.canReplace(stateAt.apply(cocoon))) return;
        while (cocoon.getY() > lowestY && !plan.containsKey(cocoon.down())
                && stateAt.apply(cocoon.down()).getMaterial() == Material.AIR) {
            cocoon = cocoon.down();
        }
        for (BlockPos hanger = firstHanger; hanger.getY() > cocoon.getY(); hanger = hanger.down()) {
            plan.put(hanger, SILK.getDefaultState());
        }
        plan.put(cocoon, at(cocoon));
    }

    @SubscribeEvent public static void upgrade(ChunkDataEvent.Load event) {
        World world = event.getWorld();
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || InfectedSwamp.biome() == null || event.getData().getBoolean(MIGRATED)) return;
        Chunk chunk = event.getChunk();
        byte swampId = (byte) Biome.getIdForBiome(InfectedSwamp.biome());
        byte[] biomes = chunk.getBiomeArray();
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        boolean changed = false;
        // Only the height band used by the original mangroves and Heart of the Swamp.
        int sea = world.getSeaLevel();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (biomes[z * 16 + x] != swampId) continue;
            for (int y = Math.max(0, sea - 2); y <= Math.min(253, sea + 18); y++) {
                Block old = stored(sections, x, y, z);
                boolean legacySac = old == LairDecor.PLAGUE_SAC;
                if (!legacySac && !isCocoon(old)) continue;
                int branch = y + 1;
                while (branch < 255 && stored(sections, x, branch, z) == LairDecor.GALLERY_HANGER) branch++;
                if (legacySac && (branch == y + 1 || stored(sections, x, branch, z) != SwampBlocks.LOG)) continue;
                BlockPos pos = new BlockPos((chunk.x << 4) + x, y, (chunk.z << 4) + z);
                // Keep the cocoon position and the original chain of occupied blocks.
                if (legacySac) {
                    sections[y >> 4].set(x, y & 15, z, at(pos));
                    changed = true;
                }
                if (stored(sections, x, branch, z) == SwampBlocks.LOG) {
                    for (int h = y + 1; h < branch; h++) {
                        sections[h >> 4].set(x, h & 15, z, SILK.getDefaultState());
                        changed = true;
                    }
                }
                if (chunk.getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK) == null) {
                    chunk.addTileEntity(pos, new Visual());
                    changed = true;
                }
            }
        }
        if (changed) chunk.markDirty();
    }

    private static Block stored(ExtendedBlockStorage[] sections, int x, int y, int z) {
        ExtendedBlockStorage section = sections[y >> 4];
        return section == null ? null : section.get(x, y & 15, z).getBlock();
    }

    @SubscribeEvent public static void save(ChunkDataEvent.Save event) {
        if (event.getWorld() instanceof WorldServer && event.getWorld().provider.getDimension() == 0) {
            event.getData().setBoolean(MIGRATED, true);
        }
    }

    // ---- Listening cocoons: they react to noise like a warden, and burst when the noise goes on ----
    private static final Set<Visual> ACTIVE = ConcurrentHashMap.newKeySet();
    private static final int MAX_AGITATION = 10;
    private static final int PROBLEM_SPIDERS = 6;

    /** Something made a noise at {@code at}: cocoons inside {@code radius} blocks hear it, the closer the louder. */
    public static void noise(World world, Vec3d at, double radius, int strength) {
        if (world.isRemote || ACTIVE.isEmpty()) return;
        for (Visual cocoon : ACTIVE) {
            if (cocoon.getWorld() != world || CrimsonCocoonRoom.managed(world, cocoon.getPos())) continue;
            double d = Math.sqrt(cocoon.getPos().distanceSq(at.x, at.y, at.z));
            if (d <= radius) cocoon.hear(Math.max(1, (int) Math.round(strength * (1 - d / radius))));
        }
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload event) {
        ACTIVE.removeIf(cocoon -> cocoon.getWorld() == event.getWorld());
    }

    @SubscribeEvent public static void attacked(LivingAttackEvent event) {
        if (event.getSource().getTrueSource() instanceof EntityPlayer) {
            EntityLivingBase player = (EntityLivingBase) event.getSource().getTrueSource();
            noise(player.world, player.getPositionVector(), 16, 6);
        }
    }

    @SubscribeEvent public static void hurt(LivingHurtEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayer) {
            noise(event.getEntityLiving().world, event.getEntityLiving().getPositionVector(), 14, 5);
        }
    }

    @SubscribeEvent public static void broke(BlockEvent.BreakEvent event) {
        noise(event.getWorld(), new Vec3d(event.getPos()), 12, 4);
    }

    @SubscribeEvent public static void listen(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (event.phase != TickEvent.Phase.END || world.isRemote || !(world instanceof WorldServer)
                || world.provider.getDimension() != 0 || ACTIVE.isEmpty() || world.getTotalWorldTime() % 4 != 0) return;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator()) continue;
            double step = Math.hypot(player.posX - player.prevPosX, player.posZ - player.prevPosZ);
            double lift = player.posY - player.prevPosY;
            if (!player.onGround && lift > .3) noise(world, player.getPositionVector(), 12, 3);
            else if (player.isSneaking() || GoblinBrews.softWalk(player)) continue;
            else if (step > .2) noise(world, player.getPositionVector(), 14, 3);
            else if (step > .05) noise(world, player.getPositionVector(), 8, 2);
        }
        for (Visual cocoon : ACTIVE) {
            if (cocoon.getWorld() == world && !CrimsonCocoonRoom.managed(world, cocoon.getPos()))
                cocoon.listen((WorldServer) world);
        }
    }

    private static EntityLiving rollBrood(WorldServer world, BlockPos pos) {
        int kind = world.rand.nextInt(7);
        EntityLiving spider = kind == 2 ? new EntityScorpionSpider(world) : kind == 3 ? new EntityCrystalSpider(world)
                : kind == 4 ? new EntityAcidSpider(world) : new EntityParasiteSpider(world);
        spider.setLocationAndAngles(pos.getX() + .5, pos.getY() + .12, pos.getZ() + .5, world.rand.nextFloat() * 360F, 0);
        if (!world.getCollisionBoxes(spider, spider.getEntityBoundingBox()).isEmpty()) {
            spider = new EntityParasiteSpider(world);
            spider.setLocationAndAngles(pos.getX() + .5, pos.getY() + .12, pos.getZ() + .5, world.rand.nextFloat() * 360F, 0);
        }
        spider.motionY = -.24;
        return spider;
    }

    // Same body, twitch animation, sounds and spider roster as the swamp,
    // but the Crimson room owns the exact three-action threshold.
    static void passageWarning(WorldServer world, BlockPos pos, int strength) {
        if (world.getBlockState(pos).getBlock() != BROOD) return;
        world.addBlockEvent(pos, BROOD, strength, 0);
        world.playSound(null, pos, strength < 5 ? SoundEvents.BLOCK_TRIPWIRE_CLICK_ON
                : SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE,
                strength < 5 ? .35F : .7F, .55F);
    }

    static EntityLiving burstPassage(WorldServer world, BlockPos pos, int expedition) {
        if (world.getBlockState(pos).getBlock() != BROOD || !world.setBlockToAir(pos)) return null;
        EntityLiving spider = rollBrood(world, pos);
        CrimsonCocoonRoom.tagBrood(spider, expedition);
        if (!world.spawnEntity(spider)) {
            world.setBlockState(pos, BROOD.getDefaultState(), 3);
            return null;
        }
        world.playSound(null, pos, SoundEvents.BLOCK_CLOTH_BREAK, SoundCategory.BLOCKS, .9F, .7F);
        world.playSound(null, pos, SoundEvents.ENTITY_SPIDER_DEATH, SoundCategory.HOSTILE, .8F, .45F);
        world.spawnParticle(EnumParticleTypes.BLOCK_DUST, pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5,
                14, .22, .25, .22, .06, Block.getStateId(Blocks.WEB.getDefaultState()));
        return spider;
    }

    private static int spidersNear(WorldServer world, BlockPos pos) {
        net.minecraft.util.math.AxisAlignedBB area = new net.minecraft.util.math.AxisAlignedBB(pos).grow(20);
        return world.getEntitiesWithinAABB(EntityLiving.class, area, e -> e instanceof EntityParasiteSpider
                || e instanceof EntityScorpionSpider || e instanceof EntityCrystalSpider || e instanceof EntityAcidSpider).size();
    }
    public static final class Visual extends TileEntity {
        private int agitation, quiet, cooldown;
        private long shakeStart = -100;
        private float shakePower;

        public boolean loot() { return getBlockType() == LOOT; }

        @Override public double getMaxRenderDistanceSquared() { return 48 * 48; }

        // Only the brood cocoons listen; the ones with the skull and loot stay silent.
        @Override public void onLoad() { if (world != null && !world.isRemote && !loot()) ACTIVE.add(this); }
        @Override public void invalidate() { super.invalidate(); ACTIVE.remove(this); }
        @Override public void onChunkUnload() { ACTIVE.remove(this); }

        void hear(int gain) {
            agitation = Math.min(MAX_AGITATION, agitation + gain);
            quiet = 0;
        }

        /** Server, every 4 ticks: calm down slowly, twitch while disturbed, burst when the noise goes on. */
        void listen(WorldServer world) {
            if (agitation <= 0) return;
            quiet += 4;
            if (quiet >= 36) { agitation--; quiet = 0; }
            cooldown -= 4;
            if (agitation < 2 || cooldown > 0) return;
            cooldown = Math.max(8, 44 - agitation * 4);
            Block block = getBlockType();
            world.addBlockEvent(pos, block, agitation, 0);
            double x = pos.getX() + .5, y = pos.getY() + .5, z = pos.getZ() + .5;
            float calm = agitation / (float) MAX_AGITATION;
            if (agitation < 5) {
                world.playSound(null, pos, SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, SoundCategory.BLOCKS, .35F, .6F + calm * .3F);
            } else if (agitation < 8) {
                world.playSound(null, pos, SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, .55F, .55F);
                world.playSound(null, pos, SoundEvents.BLOCK_SLIME_STEP, SoundCategory.BLOCKS, .6F, .7F);
                world.spawnParticle(EnumParticleTypes.SLIME, x, y, z, 3, .2, .25, .2, 0);
            } else {
                world.playSound(null, pos, SoundEvents.ENTITY_SPIDER_HURT, SoundCategory.HOSTILE, .8F, .5F);
                world.playSound(null, pos, SoundEvents.ENTITY_SILVERFISH_AMBIENT, SoundCategory.HOSTILE, .9F, .5F);
                world.spawnParticle(EnumParticleTypes.SLIME, x, y, z, 8, .25, .3, .25, 0);
                world.spawnParticle(EnumParticleTypes.BLOCK_DUST, x, y, z, 6, .2, .25, .2, .04, Block.getStateId(Blocks.WEB.getDefaultState()));
            }
            if (agitation < MAX_AGITATION || loot() || world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
            if (spidersNear(world, pos) >= PROBLEM_SPIDERS) { agitation = 5; return; }
            // The cocoon tears open. Its shriek wakes the neighbours.
            agitation = 0;
            if (world.setBlockToAir(pos)) {
                world.playSound(null, pos, SoundEvents.BLOCK_CLOTH_BREAK, SoundCategory.BLOCKS, .9F, .7F);
                world.playSound(null, pos, SoundEvents.ENTITY_SPIDER_DEATH, SoundCategory.HOSTILE, .8F, .45F);
                world.spawnParticle(EnumParticleTypes.BLOCK_DUST, x, y, z, 14, .22, .25, .22, .06, Block.getStateId(Blocks.WEB.getDefaultState()));
                world.spawnEntity(rollBrood(world, pos));
                noise(world, new Vec3d(x, y, z), 7, 5);
            }
        }

        @Override public boolean receiveClientEvent(int id, int param) {
            shakePower = Math.min(1F, id / (float) MAX_AGITATION + .15F);
            shakeStart = world == null ? 0 : world.getTotalWorldTime();
            return true;
        }

        /** Client: 0..1 strength of the twitch that is playing now, 0 when the cocoon is still. */
        public float shake(float partial) {
            if (world == null) return 0;
            float t = world.getTotalWorldTime() + partial - shakeStart;
            return t < 0 || t >= 14 ? 0 : shakePower * (1 - t / 14F);
        }

        public float shakePhase(float partial) {
            return world == null ? 0 : (world.getTotalWorldTime() + partial - shakeStart) * 2.4F;
        }
    }

    private static final class Silk extends Block {
        private static final AxisAlignedBB BOUNDS = new AxisAlignedBB(.47, 0, .47, .53, 1, .53);

        Silk() {
            super(Material.CLOTH);
            setRegistryName(NecroCraft.ID, "swamp_cocoon_silk");
            setUnlocalizedName(NecroCraft.ID + ".swamp_cocoon_silk");
            setSoundType(SoundType.CLOTH);
            setLightOpacity(0);
            setHardness(.2F);
        }

        @Override public boolean isOpaqueCube(IBlockState state) { return false; }
        @Override public boolean isFullCube(IBlockState state) { return false; }
        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return BOUNDS; }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
            return BlockFaceShape.UNDEFINED;
        }
    }

    private static final class Cocoon extends Block {
        private final boolean loot;
        private final AxisAlignedBB bounds;

        Cocoon(String name, boolean loot) {
            super(Material.CLOTH);
            this.loot = loot;
            bounds = loot ? new AxisAlignedBB(.04, .02, .04, .96, 1, .96)
                    : new AxisAlignedBB(.17, .11, .17, .83, 1, .83);
            setRegistryName(NecroCraft.ID, name);
            setUnlocalizedName(NecroCraft.ID + "." + name);
            setHardness(.35F);
            setSoundType(SoundType.CLOTH);
            setLightOpacity(0);
        }

        @Override public boolean isOpaqueCube(IBlockState state) { return false; }
        @Override public boolean isFullCube(IBlockState state) { return false; }
        @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.INVISIBLE; }
        @Override public boolean hasTileEntity(IBlockState state) { return true; }
        @Override public TileEntity createTileEntity(World world, IBlockState state) { return new Visual(); }
        @Override public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int param) {
            TileEntity tile = world.getTileEntity(pos);
            return tile != null && tile.receiveClientEvent(id, param);
        }
        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return bounds; }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
            return BlockFaceShape.UNDEFINED;
        }

        @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
            if (hand != EnumHand.MAIN_HAND || player.isSpectator() || !world.isBlockModifiable(player, pos)
                    || !player.canPlayerEdit(pos, face, player.getHeldItem(hand))) return false;
            if (!world.isRemote && CrimsonCocoonRoom.managed(world, pos)) return true;
            if (world.isRemote) player.swingArm(hand);
            else if (world.setBlockToAir(pos)) release((WorldServer) world, pos);
            return true;
        }

        @Override public boolean removedByPlayer(IBlockState state, World world, BlockPos pos,
                EntityPlayer player, boolean willHarvest) {
            boolean removed = super.removedByPlayer(state, world, pos, player, willHarvest);
            if (removed && !world.isRemote && !player.isSpectator()) release((WorldServer) world, pos);
            return removed;
        }

        private void release(WorldServer world, BlockPos pos) {
            world.playSound(null, pos, SoundEvents.BLOCK_CLOTH_BREAK, SoundCategory.BLOCKS, .72F, .82F);
            world.playSound(null, pos, SoundEvents.BLOCK_TRIPWIRE_DETACH, SoundCategory.BLOCKS, .33F, .88F);
            world.spawnParticle(EnumParticleTypes.BLOCK_DUST, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
                    8, .18, .20, .18, .055, Block.getStateId(Blocks.WEB.getDefaultState()));
            if (loot) {
                spawnAsEntity(world, pos, new ItemStack(Items.BONE, 1 + world.rand.nextInt(4)));
                spawnAsEntity(world, pos, QueenMarker.rollCocoonLoot(world.rand));
            } else if (world.getDifficulty() != EnumDifficulty.PEACEFUL) {
                world.spawnEntity(rollBrood(world, pos));
            }
        }
    }
}
