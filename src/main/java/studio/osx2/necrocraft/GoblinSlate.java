package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** The slate of the goblin ravine. Mined like stone: the whole kinds break into broken slate, which drops itself; Silk Touch keeps the block. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinSlate {
    static final Block PLAIN = new Bed("goblin_slate",1.5F,10,()->Blocks.STONE.getStateFromMeta(5));
    static final Block DARK = new Bed("goblin_slate_dark",1.25F,7,()->Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(9));
    static final Block FOLDED = new Bed("goblin_slate_folded",1.8F,9,()->Blocks.CONCRETE.getStateFromMeta(7));
    static final Block VEIN = new Bed("goblin_slate_vein",1.5F,10,()->Blocks.STONE.getStateFromMeta(6));
    static final Block BROKEN = new Bed("goblin_slate_broken",2.0F,10,()->Blocks.COBBLESTONE.getDefaultState());
    private GoblinSlate() {}
    private static final Block[] ALL={PLAIN,DARK,FOLDED,VEIN,BROKEN};
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e) {
        e.getRegistry().registerAll(ALL);
    }
    @SubscribeEvent public static void items(RegistryEvent.Register<Item> e) {
        for(Block b:ALL) e.getRegistry().register(new net.minecraft.item.ItemBlock(b).setRegistryName(b.getRegistryName()));
    }
    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = net.minecraftforge.fml.relauncher.Side.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void models(net.minecraftforge.client.event.ModelRegistryEvent e) {
            for(Block b:ALL) net.minecraftforge.client.model.ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(b),0,
                    new net.minecraft.client.renderer.block.model.ModelResourceLocation(b.getRegistryName(),"inventory"));
        }
    }
    /** Broken slate counts as cobblestone for tools and furnaces, and bakes back into slate. */
    static void recipes() {
        net.minecraftforge.oredict.OreDictionary.registerOre("cobblestone",BROKEN);
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(BROKEN,new ItemStack(PLAIN),.1F);
    }
    static boolean isSlate(Block block) { return block instanceof Bed; }
    private static final class Bed extends Block {
        private final java.util.function.Supplier<IBlockState> old;
        Bed(String id,float hardness,float resistance,java.util.function.Supplier<IBlockState> old) {
            super(Material.ROCK);
            this.old=old;
            setRegistryName(NecroCraft.ID,id);
            setUnlocalizedName(NecroCraft.ID+"."+id);
            setHardness(hardness);
            setResistance(resistance);
            setSoundType(SoundType.STONE);
            setHarvestLevel("pickaxe",0);
        }
        @Override public boolean isReplaceableOreGen(IBlockState s,net.minecraft.world.IBlockAccess w,BlockPos p,
                com.google.common.base.Predicate<IBlockState> target) {
            IBlockState v=old.get();
            return v.getBlock().isReplaceableOreGen(v,w,p,target);
        }
        @Override public Item getItemDropped(IBlockState s,Random rand,int fortune) {return Item.getItemFromBlock(BROKEN);}
        @Override public int damageDropped(IBlockState s) {return 0;}
        @Override protected ItemStack getSilkTouchDrop(IBlockState s) {return new ItemStack(this);}
        @Override public ItemStack getItem(World w,BlockPos p,IBlockState s) {return new ItemStack(this);}
    }
}
