package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockWeb;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Collections;
import java.util.List;
import java.util.Random;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class QueenWeb extends BlockWeb {
    public static final QueenWeb BLOCK = new QueenWeb();

    private QueenWeb() {
        setRegistryName(NecroCraft.ID, "queen_web");
        setUnlocalizedName(NecroCraft.ID + ".queen_web");
        setHardness(.65F);
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Block> event) { event.getRegistry().register(BLOCK); }

    @Override public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) world.scheduleUpdate(pos, this, EntitySpiderQueen.CONFIG.webShotSeconds * 20);
    }

    @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (world.getBlockState(pos).getBlock() == this) world.setBlockToAir(pos);
    }

    @Override public int quantityDropped(Random random) { return 0; }

    @Override public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.emptyList();
    }
}
