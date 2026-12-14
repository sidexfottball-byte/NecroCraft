package studio.osx2.necrocraft;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.RegistryEvent;
@Mod.EventBusSubscriber(modid="necrocraft")
public final class EntityHollowMoon extends EntityMoonWolf {
 public EntityHollowMoon(World w){super(w);setSize(1.86f,2.38f);experienceValue=40;}
 public int kind(){return 2;}
 public static final Block COPPER=new Block(Material.IRON).setHardness(-1f).setResistance(5000).setUnlocalizedName("necrocraft.moon_column").setRegistryName("necrocraft","moon_column");
 @SubscribeEvent public static void registerColumn(RegistryEvent.Register<Block> e){e.getRegistry().register(COPPER);}
 static void columns(World w,int id){
  for(int z:new int[]{85,102,119})for(int x:new int[]{-14,0,14}){
   BlockPos p=GateDungeon.at(id,x,65,z);
   boolean ok=w.getBlockState(p.down()).isTopSolid()&&w.checkNoEntityCollision(new AxisAlignedBB(p,p.add(1,5,1)));
   for(int i=0;i<5;i++)ok&=w.isAirBlock(p.up(i));
   if(ok)for(int i=0;i<5;i++)w.setBlockState(p.up(i),COPPER.getDefaultState(),2);
  }
 }
}
