package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** The rising juice of the worm's stomach: seen through, walked into, and it burns (see PenaltyZone). */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class BlockWormAcid extends Block {
    static final BlockWormAcid BLOCK = new BlockWormAcid();

    private BlockWormAcid() {
        super(Material.GOURD, MapColor.LIME);
        setRegistryName(NecroCraft.ID, "worm_acid");
        setUnlocalizedName(NecroCraft.ID + ".worm_acid");
        setBlockUnbreakable();
        setLightLevel(.6F);
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) { event.getRegistry().register(BLOCK); }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }
    @Override public boolean canCollideCheck(IBlockState state, boolean hitIfLiquid) { return false; }
    @Override public boolean isPassable(IBlockAccess world, BlockPos pos) { return true; }

    /**
     * The juice is thick: whoever falls in floats up like in water and can climb out at the edge, instead of sinking to the
     * bottom of a pool two blocks deep with no way up. Runs on both sides, so the player's own movement feels it at once.
     */
    @Override
    public void onEntityCollidedWithBlock(net.minecraft.world.World world, BlockPos pos, IBlockState state, net.minecraft.entity.Entity entity) {
        if (entity.motionY < .28) entity.motionY = Math.min(.28, entity.motionY * .7 + .11);
        entity.fallDistance = 0;
    }

    /** Nothing can be built inside the worm: the way out is through the growths and the heart, not up a tower. */
    @SubscribeEvent
    public static void noBuilding(net.minecraftforge.event.world.BlockEvent.PlaceEvent event) {
        if (event.getWorld().provider.getDimension() != PenaltyZone.ID) return;
        BlockPos pos = event.getPos();
        if (Math.abs(pos.getZ() - WormStomach.Z) <= WormStomach.HALF + 1 && pos.getY() >= WormStomach.Y - 3
                && pos.getY() <= WormStomach.Y + WormStomach.HEIGHT + 1) {
            event.setCanceled(true);
            if (event.getPlayer() != null) event.getPlayer().sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.worm.no_building"), true);
        }
    }

    @SideOnly(Side.CLIENT) @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.TRANSLUCENT; }

    @SideOnly(Side.CLIENT) @Override
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return world.getBlockState(pos.offset(side)).getBlock() != this && super.shouldSideBeRendered(state, world, pos, side);
    }
}
