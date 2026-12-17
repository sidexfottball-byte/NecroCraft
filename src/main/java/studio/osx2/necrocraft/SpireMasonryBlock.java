package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Solid generated masonry for the Spire; each variant is fully opaque. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpireMasonryBlock extends Block {
    private static final PropertyInteger KIND = PropertyInteger.create("kind", 0, 3);
    public static final SpireMasonryBlock BLOCK = new SpireMasonryBlock();
    private SpireMasonryBlock() {
        super(Material.ROCK);
        setRegistryName(NecroCraft.ID, "spire_masonry");
        setUnlocalizedName("necrocraft.spire_masonry");
        setDefaultState(blockState.getBaseState().withProperty(KIND, 0));
        setBlockUnbreakable();
        setResistance(6000000F);
        setSoundType(SoundType.STONE);
    }
    public static IBlockState state(int meta) { return BLOCK.getStateFromMeta(meta); }
    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, KIND); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(KIND, meta & 3); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(KIND); }
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e) { e.getRegistry().register(BLOCK); }
}
