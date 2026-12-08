package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** The furniture of the gate dungeons, modelled in Blockbench: braziers, obelisks, graves and heaps of bones. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GateDecor {
    public static final Block BRAZIER = new Prop("gate_brazier", .875, 0, false).setLightLevel(1F);
    public static final Block OBELISK = new Prop("gate_obelisk", 2, .06, false).setLightLevel(.6F);
    public static final Block GRAVE = new Prop("gate_grave", 1, .1, false);
    public static final Block BONES = new Prop("gate_bones", .3, .06, true);
    /** Its master sits inside its place, so it is not solid; the back behind it is. */
    public static final Block THRONE = new Prop("gate_throne", .6, 0, true).setLightLevel(.7F);
    public static final Block THRONE_BACK = new Prop("gate_throne_back", 2, 0, false).setLightLevel(.7F);
    public static final Block STATUE = new Prop("gate_statue", 2, .06, false);
    public static final Block BANNER = new Prop("gate_banner", 1, .4, true);

    private GateDecor() {}

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(BRAZIER, OBELISK, GRAVE, BONES, THRONE, THRONE_BACK, STATUE, BANNER);
    }

    private static final class Prop extends Block {
        private final AxisAlignedBB shape;
        private final boolean walkThrough;

        private Prop(String name, double height, double margin, boolean walkThrough) {
            super(Material.ROCK);
            setRegistryName(NecroCraft.ID, name);
            setUnlocalizedName(NecroCraft.ID + "." + name);
            setHardness(2F);
            setLightOpacity(0);
            shape = new AxisAlignedBB(margin, 0, margin, 1 - margin, height, 1 - margin);
            this.walkThrough = walkThrough;
        }

        @Override public boolean isOpaqueCube(IBlockState state) { return false; }

        @Override public boolean isFullCube(IBlockState state) { return false; }

        @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return shape; }

        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
            return walkThrough ? NULL_AABB : shape;
        }

        @SideOnly(Side.CLIENT)
        @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

        @SideOnly(Side.CLIENT)
        @Override public void randomDisplayTick(IBlockState state, World world, BlockPos pos, java.util.Random random) {
            if (this != BRAZIER || random.nextInt(3) != 0) return;
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, pos.getX() + .3 + random.nextDouble() * .4, pos.getY() + 1.5,
                    pos.getZ() + .3 + random.nextDouble() * .4, 0, .02, 0);
        }
    }
}
