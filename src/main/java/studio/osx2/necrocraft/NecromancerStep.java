package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Temporary, solid rune steps. Expire even if the fight is interrupted by a save or unload. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NecromancerStep extends Block {
    private static final PropertyBool ANCHORED = PropertyBool.create("anchored");
    static final NecromancerStep BLOCK = new NecromancerStep();
    static IBlockState anchored() { return BLOCK.getDefaultState().withProperty(ANCHORED, true); }

    private NecromancerStep() {
        super(Material.ROCK);
        setRegistryName(NecroCraft.ID, "necromancer_soul_step");
        setUnlocalizedName("necrocraft.necromancer_soul_step");
        setBlockUnbreakable();
        setResistance(6000000F);
        setLightLevel(11F / 15F);
        setSoundType(SoundType.STONE);
        setDefaultState(blockState.getBaseState().withProperty(ANCHORED, false));
    }

    @Override protected BlockStateContainer createBlockState() {return new BlockStateContainer(this, ANCHORED);}
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(ANCHORED, (meta & 1) != 0); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(ANCHORED) ? 1 : 0; }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> e) { e.getRegistry().register(BLOCK); }

    @Override public int quantityDropped(Random random) { return 0; }

    @Override public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && !state.getValue(ANCHORED)) world.scheduleUpdate(pos, this, 480);
    }

    @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (!world.isRemote && world.getBlockState(pos).getBlock() == this && !world.getBlockState(pos).getValue(ANCHORED)) world.setBlockToAir(pos);
    }
}
