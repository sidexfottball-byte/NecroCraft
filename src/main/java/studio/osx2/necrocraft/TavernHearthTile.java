package studio.osx2.necrocraft;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
public final class TavernHearthTile extends TileEntity {
    @Override public boolean shouldRefresh(World w,BlockPos p,IBlockState a,IBlockState b){return a.getBlock()!=b.getBlock();}
    public boolean lit(IBlockState s){return s.getValue(TavernFurniture.ON);}
}
