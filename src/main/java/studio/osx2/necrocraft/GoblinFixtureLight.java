package studio.osx2.necrocraft;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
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

/** Light belonging to an existing, loaded and lit goblin furnishing. Never writes over a real block. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinFixtureLight {
    private static final Fixture LIGHT = new Fixture();
    private static final int UPDATE_FLAGS = 2 | 16;
    private static final int CHECK_TICKS = 20;
    private static final Map<WorldServer, Set<BlockPos>> ACTIVE = new IdentityHashMap<>();

    private GoblinFixtureLight() {}

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(LIGHT);
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 10 != 0) return;
        WorldServer world = (WorldServer) event.world;
        Set<BlockPos> next = new HashSet<>();
        for (Entity entity : world.loadedEntityList) {
            if (!(entity instanceof EntityGoblinProp) || entity.isDead) continue;
            EntityGoblinProp prop = (EntityGoblinProp) entity;
            int kind = prop.kind();
            boolean cage=kind==EntityGoblinProp.CAGE && prop.cageTorchKind()>0;
            if ((kind != EntityGoblinProp.LAMP_POST && kind != EntityGoblinProp.BRAZIER && !cage) || !prop.isFurnishingLit()) continue;
            BlockPos pos = new BlockPos(prop.posX, prop.posY + (cage?-1.98D:kind==EntityGoblinProp.LAMP_POST?2.3D:.65D), prop.posZ);
            if (!world.isBlockLoaded(pos, false)) continue;
            Block existing = world.getBlockState(pos).getBlock();
            if (existing == LIGHT || existing == Blocks.AIR && world.setBlockState(pos, LIGHT.getDefaultState(), UPDATE_FLAGS)) {
                if (existing != LIGHT) world.scheduleUpdate(pos, LIGHT, CHECK_TICKS);
                next.add(pos);
            }
        }
        Set<BlockPos> old = ACTIVE.getOrDefault(world, Collections.emptySet());
        for (BlockPos pos : old) if (!next.contains(pos)) remove(world, pos);
        if (next.isEmpty()) ACTIVE.remove(world); else ACTIVE.put(world, next);
    }

    private static void remove(World world, BlockPos pos) {
        if (world.isBlockLoaded(pos, false) && world.getBlockState(pos).getBlock() == LIGHT)
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), UPDATE_FLAGS);
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        ACTIVE.remove(event.getWorld());
    }

    private static final class Fixture extends Block {
        Fixture() {
            // Unlike a Material.AIR block, this receives scheduled updates after load.
            super(Material.CIRCUITS);
            setRegistryName(NecroCraft.ID, "goblin_furnishing_light");
            setLightOpacity(0);
            setLightLevel(12F / 15F);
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
        @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
            if (ACTIVE.getOrDefault(world, Collections.emptySet()).contains(pos)) world.scheduleUpdate(pos, this, CHECK_TICKS);
            else remove(world, pos);
        }
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        @SubscribeEvent
        public static void register(ModelRegistryEvent event) {
            ModelLoader.setCustomStateMapper(LIGHT, block -> Collections.emptyMap());
        }
    }
}
