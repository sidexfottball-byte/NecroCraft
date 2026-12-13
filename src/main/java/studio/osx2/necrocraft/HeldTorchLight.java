package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.util.Collections;
import java.util.HashSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class HeldTorchLight {
    private static final Fixture LIGHT = new Fixture("held_torch_light", 9);
    private static final Fixture COCOON_LIGHT = new Fixture("cocoon_torch_light", 15);
    private static final Block ABYSS_TORCH = new AbyssTorch();
    private static final int FLAGS = 2 | 16;
    private static final int RECHECK_TICKS = 20;
    private static final int MOVE_INTERVAL = 6;
    private static final Map<WorldServer, Set<BlockPos>> ACTIVE = new IdentityHashMap<>();
    private static final Map<WorldServer, Set<BlockPos>> PLACEMENTS = new IdentityHashMap<>();

    private HeldTorchLight() {}

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(LIGHT, COCOON_LIGHT, ABYSS_TORCH);
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % MOVE_INTERVAL != 0) return;
        WorldServer world = (WorldServer) event.world;
        Set<BlockPos> placed = PLACEMENTS.remove(world);
        if (placed != null) for (BlockPos pos : placed) {
            if (!world.isBlockLoaded(pos, false)) continue;
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() == Blocks.TORCH)
                world.setBlockState(pos, ABYSS_TORCH.getDefaultState().withProperty(BlockTorch.FACING,
                        state.getValue(BlockTorch.FACING)), FLAGS);
        }
        Set<BlockPos> previous = ACTIVE.getOrDefault(world, Collections.emptySet());
        Map<BlockPos, Block> wanted = new HashMap<>();
        for (EntityPlayer player : world.playerEntities) {
            if (!player.isEntityAlive() || player.isSpectator()
                    || !holdingTorch(player)
                    || !DungeonSpawnRules.blocksSpawns(world, player.getPosition())) continue;
            BlockPos body = new BlockPos(player.posX, player.posY + 1, player.posZ);
            if (!lightable(world, body)) body = player.getPosition();
            if (lightable(world, body)) {
                Block light = CrimsonCocoonRoom.managed(world, player.getPosition()) ? COCOON_LIGHT : LIGHT;
                if (wanted.get(body) != COCOON_LIGHT) wanted.put(body, light);
            }
        }
        for (Map.Entry<BlockPos, Block> entry : wanted.entrySet()) {
            BlockPos pos = entry.getKey();
            Block old = world.getBlockState(pos).getBlock(), light = entry.getValue();
            if (old != light && (old == Blocks.AIR || old == LIGHT || old == COCOON_LIGHT)
                    && world.setBlockState(pos, light.getDefaultState(), FLAGS))
                world.scheduleUpdate(pos, light, RECHECK_TICKS);
        }
        Set<BlockPos> next = new HashSet<>(wanted.keySet());
        for (BlockPos pos : previous) if (!next.contains(pos)) remove(world, pos);
        if (next.isEmpty()) ACTIVE.remove(world);
        else ACTIVE.put(world, next);
    }

    static boolean holdingTorch(EntityPlayer player) {
        Item torch = Item.getItemFromBlock(Blocks.TORCH);
        return player.getHeldItemMainhand().getItem() == torch || player.getHeldItemOffhand().getItem() == torch;
    }

    static void placedInAbyss(WorldServer world, BlockPos pos) {
        PLACEMENTS.computeIfAbsent(world, key -> new HashSet<>()).add(pos.toImmutable());
    }

    static boolean isPlacedTorch(Block block) { return block == Blocks.TORCH || block == ABYSS_TORCH; }

    private static boolean lightable(WorldServer world, BlockPos pos) {
        if (!world.isBlockLoaded(pos, false)) return false;
        Block block = world.getBlockState(pos).getBlock();
        return block == Blocks.AIR || block == LIGHT || block == COCOON_LIGHT;
    }

    private static void remove(World world, BlockPos pos) {
        if (world.isBlockLoaded(pos, false) && (world.getBlockState(pos).getBlock() == LIGHT || world.getBlockState(pos).getBlock() == COCOON_LIGHT)) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        ACTIVE.remove(event.getWorld());
        PLACEMENTS.remove(event.getWorld());
    }

    private static final class AbyssTorch extends BlockTorch {
        AbyssTorch() {
            setRegistryName(NecroCraft.ID, "abyss_placed_torch");
            setLightLevel(1F);
            setHardness(0);
            setSoundType(net.minecraft.block.SoundType.WOOD);
        }

        @Override public Item getItemDropped(IBlockState state, Random random, int fortune) {
            return Item.getItemFromBlock(Blocks.TORCH);
        }

        @Override public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
            return new ItemStack(Blocks.TORCH);
        }
    }

    static void clearBeforeSave() {
        ACTIVE.forEach((world, positions) -> positions.forEach(pos -> remove(world, pos)));
        ACTIVE.clear();
    }

    private static final class Fixture extends Block {
        Fixture(String name, int level) {
            // Scheduled block updates skip Material.AIR, including after a chunk is reloaded.
            super(Material.CIRCUITS);
            setRegistryName(NecroCraft.ID, name);
            setLightOpacity(0);
            setLightLevel(level / 15F);
        }

        @Override public boolean isAir(IBlockState state, IBlockAccess world, BlockPos pos) { return true; }
        @Override public boolean isOpaqueCube(IBlockState state) { return false; }
        @Override public boolean isFullCube(IBlockState state) { return false; }
        @Override public boolean isReplaceable(IBlockAccess world, BlockPos pos) { return true; }
        @Override public boolean canCollideCheck(IBlockState state, boolean hitLiquid) { return false; }
        @Override public EnumPushReaction getMobilityFlag(IBlockState state) { return EnumPushReaction.DESTROY; }
        @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.INVISIBLE; }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }
        @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
            return BlockFaceShape.UNDEFINED;
        }

        @Override
        public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
            if (ACTIVE.getOrDefault(world, Collections.emptySet()).contains(pos)) world.scheduleUpdate(pos, this, RECHECK_TICKS);
            else remove(world, pos);
        }
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        @SubscribeEvent
        public static void register(ModelRegistryEvent event) {
            ModelLoader.setCustomStateMapper(LIGHT, block -> Collections.emptyMap());
            ModelLoader.setCustomStateMapper(COCOON_LIGHT, block -> Collections.emptyMap());
            ModelLoader.setCustomStateMapper(ABYSS_TORCH, block -> {
                Map<IBlockState, net.minecraft.client.renderer.block.model.ModelResourceLocation> models = new HashMap<>();
                for (IBlockState state : block.getBlockState().getValidStates()) {
                    models.put(state, new net.minecraft.client.renderer.block.model.ModelResourceLocation(
                            new ResourceLocation("minecraft", "torch"), "facing=" + state.getValue(BlockTorch.FACING).getName()));
                }
                return models;
            });
        }
    }
}
