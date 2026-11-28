package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockWeb;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class QueenWeb extends BlockWeb {
    public static final QueenWeb BLOCK = new QueenWeb();
    private static final Map<World, Map<BlockPos, UUID>> QA_WEBS = new WeakHashMap<>();

    private QueenWeb() {
        setRegistryName(NecroCraft.ID, "queen_web");
        setUnlocalizedName(NecroCraft.ID + ".queen_web");
        setHardness(.65F);
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Block> event) { event.getRegistry().register(BLOCK); }

    @Override public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) world.scheduleUpdate(pos, this, EntitySpiderQueen.CONFIG.webShotSeconds * 20);
    }

    static void placeQaWeb(WorldServer world, BlockPos pos, UUID queen) {
        if (world.isAirBlock(pos) && world.setBlockState(pos, BLOCK.getDefaultState(), 3)) {
            QA_WEBS.computeIfAbsent(world, key -> new HashMap<>()).put(pos, queen);
        }
    }

    static void clearQaWebs(WorldServer world, UUID queen) {
        Map<BlockPos, UUID> installed = QA_WEBS.get(world);
        if (installed == null) return;
        Iterator<Map.Entry<BlockPos, UUID>> iterator = installed.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, UUID> entry = iterator.next();
            if (!queen.equals(entry.getValue())) continue;
            BlockPos pos = entry.getKey();
            iterator.remove();
            if (world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock() == BLOCK) world.setBlockToAir(pos);
        }
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) {
            Map<BlockPos, UUID> installed = QA_WEBS.get(world);
            if (installed != null) installed.remove(pos);
        }
        super.breakBlock(world, pos, state);
    }

    @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (world.getBlockState(pos).getBlock() == this) world.setBlockToAir(pos);
    }

    @Override public int quantityDropped(Random random) { return 0; }

    @Override public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.emptyList();
    }
}
