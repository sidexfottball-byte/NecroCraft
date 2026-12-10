package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Slanted, reproducible ore lenses. Only used in the Goblin Wilds terrain pass. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinVeins {
    static final Block COAL=new Ore("goblin_slate_coal",0,()->Blocks.COAL_ORE);
    static final Block IRON=new Ore("goblin_slate_iron",1,()->Blocks.IRON_ORE);
    static final Block GOLD=new Ore("goblin_slate_gold",2,()->Blocks.GOLD_ORE);
    private static final Block[] ORES={COAL,IRON,GOLD};
    private GoblinVeins(){}
    @SubscribeEvent public static void blocks(RegistryEvent.Register<Block> e){e.getRegistry().registerAll(ORES);}
    @SubscribeEvent public static void items(RegistryEvent.Register<Item> e){
        for(Block b:ORES)e.getRegistry().register(new ItemBlock(b).setRegistryName(b.getRegistryName()));
    }
    @Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void models(ModelRegistryEvent e){
            for(Block b:ORES)ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(b),0,
                new ModelResourceLocation(b.getRegistryName(),"inventory"));
        }
    }
    static void smelting(){
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(COAL,new ItemStack(net.minecraft.init.Items.COAL),0.1F);
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(IRON,new ItemStack(net.minecraft.init.Items.IRON_INGOT),0.7F);
        net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(GOLD,new ItemStack(net.minecraft.init.Items.GOLD_INGOT),1.0F);
    }
    static boolean isOre(Block b){return b instanceof Ore;}
    private static final class Ore extends Block{
        private final java.util.function.Supplier<Block> original;
        Ore(String name,int pickaxe,java.util.function.Supplier<Block> original){
            super(Material.ROCK);
            this.original=original;
            setRegistryName(NecroCraft.ID,name);
            setUnlocalizedName(NecroCraft.ID+"."+name);
            setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
            setSoundType(SoundType.STONE);
            setHardness(3F);
            setResistance(5F);
            setHarvestLevel("pickaxe",pickaxe);
        }
        @Override public Item getItemDropped(IBlockState s,Random rand,int fortune){
            Block b=original.get();return b.getItemDropped(b.getDefaultState(),rand,fortune);
        }
        @Override public int quantityDroppedWithBonus(int fortune,Random rand){
            return original.get().quantityDroppedWithBonus(fortune,rand);
        }
        @Override public int getExpDrop(IBlockState s,IBlockAccess w,BlockPos p,int fortune){
            Block b=original.get();return b.getExpDrop(b.getDefaultState(),w,p,fortune);
        }
        @Override protected ItemStack getSilkTouchDrop(IBlockState s){return new ItemStack(this);}
        @Override public boolean isReplaceableOreGen(IBlockState s,IBlockAccess w,BlockPos p,
                com.google.common.base.Predicate<IBlockState> target){return false;}
    }
    private static long hash(long seed,int x,int y,int z,int salt){
        long h=seed^(x*341873128712L)^(z*132897987541L)^(y*4213371397L)^(salt*0x165667B19L);
        h=(h^(h>>>30))*0xBF58476D1CE4E5B9L;
        h=(h^(h>>>27))*0x94D049BB133111EBL;
        return h^(h>>>31);
    }
    private static boolean lens(long seed,int x,int y,int z,int cell,int rise,int salt,double major,double minor,int scarcity){
        int i=Math.floorDiv(x,cell), j=Math.floorDiv(y,rise), k=Math.floorDiv(z,cell);
        long h=hash(seed,i,j,k,salt);
        if(((h>>>5)&15)>=scarcity)return false;
        int pad=7;
        double dx=Math.floorMod(x,cell)-pad-((h>>>10)&127)%(cell-2*pad);
        double dz=Math.floorMod(z,cell)-pad-((h>>>17)&127)%(cell-2*pad);
        double dy=Math.floorMod(y,rise)-3-((h>>>24)&127)%(rise-6);
        if((h&1)==0){double a=dx;dx=dz;dz=a;}
        if((h&2)!=0)dz=-dz;
        dz-=dx*.38;dy-=dx*.22;
        double r=(dx*dx)/(major*major)+(dz*dz)/(minor*minor)+dy*dy*.43;
        // Erode the fringe so the exposed face is not a chain of perfect ovals.
        return r<1.10-((x*13+y*17+z*37)&7)*.055;
    }
    static IBlockState choose(long seed,int x,int y,int z){
        if(y>=9&&y<=28&&lens(seed,x,y,z,30,11,91,3.8,1.8,4))return GOLD.getDefaultState();
        if(y>=12&&y<=75&&lens(seed,x,y,z,22,10,57,4.7,2.1,13))return IRON.getDefaultState();
        if(y>=18&&y<=96&&lens(seed,x,y,z,20,10,19,5.7,2.55,15))return COAL.getDefaultState();
        return null;
    }
}
