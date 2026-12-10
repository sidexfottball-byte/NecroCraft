package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;

/** The land before settlement: a river trench with joined walking ledges and layered slate walls. */
final class GoblinRavine {
    static final int GRID = 128, ANCHOR_Z = 96, HX = 34, HZ = 55;
    static final IBlockState SLATE = GoblinSlate.PLAIN.getDefaultState();
    static final IBlockState DARK_SLATE = GoblinSlate.DARK.getDefaultState();
    private static final IBlockState SHALE = GoblinSlate.FOLDED.getDefaultState();
    private static final IBlockState SILVER = GoblinSlate.VEIN.getDefaultState();
    static final IBlockState SCREE = GoblinSlate.BROKEN.getDefaultState();
    private static final int HALO=12, SIZE=16+2*HALO;
    private static final ThreadLocal<Border> CACHE=new ThreadLocal<>();
    private GoblinRavine() {}
    static int centerX(int x) { return GRID * Math.floorDiv(x + GRID/2, GRID); }
    static int centerZ(int z) { return ANCHOR_Z + GRID * Math.floorDiv(z-ANCHOR_Z+GRID/2, GRID); }
    static boolean central(int x,int z) { return Math.abs(x-centerX(x))<=HX && Math.abs(z-centerZ(z))<=HZ; }
    static double blend(double a) { a=Math.max(0,Math.min(1,a)); return a*a*(3-2*a); }
    static double along(long seed,int x,int z) {
        double wander=blend((Math.abs(z-centerZ(z))-51)/12.0);
        return (x-centerX(x)) - wander*(9*Math.sin(z*.041+(seed & 255)*.022)+4*Math.sin(z*.077+x*.013));
    }
    static int cut(long seed,int x,int z) {
        double d=Math.abs(along(seed,x,z));
        double w=blend((Math.abs(z-centerZ(z))-51)/12.0);
        double h=64+7*blend((d-1.6)/3.6)+7*blend((d-9)/4.3)+13*blend((d-18)/6.7)+8*blend((d-28)/15.0);
        double rough=(Math.sin(x*.13+z*.09)*1.3+Math.sin(z*.08)*1.7)*w;
        double shoulder=(Math.sin(z*.097+x*.055)*3.4 + Math.sin(z*.047-x*.129)*2.3)*blend((d-34)/14);
        return (int)Math.round(h+rough+shoulder);
    }
    private static final class Border {
        final World world;final int x,z;final Biome[] biomes; final boolean royal, southWorks;
        Border(World w,int x,int z) { world=w;this.x=x;this.z=z;biomes=w.getBiomeProvider().getBiomes(null,x-HALO,z-HALO,SIZE,SIZE,false); royal=GoblinCliffHamlet.royalFits(w,centerX(x+8),centerZ(z+8)); southWorks=royal&&GoblinCliffHamlet.wingFits(w,centerX(x+8),centerZ(z+8),1); }
        double weight(int x,int z) {
            int i=x-this.x+HALO+(z-this.z+HALO)*SIZE;
            Biome self=GoblinWilds.biome();
            if(biomes[i]!=self)return 0;
            for(int j=1;j<=HALO;j++)if(biomes[i-j]!=self||biomes[i+j]!=self||biomes[i-j*SIZE]!=self||biomes[i+j*SIZE]!=self)
                return blend((j-1)/(double)HALO);
            return 1;
        }
    }
    static void cutTerrain(World w,ChunkPrimer p,int xArg,int zArg,double surface) {
        if(w.provider.getDimension()!=0)return;
        // Match the vanilla biome surfacer's transposed low bits.
        int lx=zArg&15,lz=xArg&15,bx=xArg&~15,bz=zArg&~15,x=bx+lx,z=bz+lz;
        Border edge=CACHE.get();
        if(edge==null||edge.world!=w||edge.x!=bx||edge.z!=bz){edge=new Border(w,bx,bz);CACHE.set(edge);}
        double t=edge.weight(x,z);
        if(t<=0)return;
        int y=255;
        while(y>5&&!p.getBlockState(lx,y,lz).getMaterial().blocksMovement())y--;
        if(y<55&&t<.98)return;
        int top=Math.max(w.getSeaLevel()-2,(int)Math.round(y+(cut(w.getSeed(),x,z)-y)*t));
        double d=Math.abs(along(w.getSeed(),x,z));
        int start=Math.max(5,Math.min(y,top)-4);
        for(int k=start;k<=Math.max(y,top+2);k++){
            IBlockState block=k<=top ? (k>=top-7 ? stratum(w.getSeed(),x,k,z,d) : Blocks.STONE.getDefaultState())
                    : d<1.6&&t>.92&&k<=65 ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
            p.setBlockState(lx,k,lz,block);
        }
        if(t>=.999){
            for(int k=Math.max(9,top-12);k<=top;k++){
                IBlockState previous=p.getBlockState(lx,k,lz);
                if(previous.getBlock()!=Blocks.STONE&&!GoblinSlate.isSlate(previous.getBlock()))continue;
                IBlockState ore=GoblinVeins.choose(w.getSeed(),x,k,z);
                if(ore!=null)p.setBlockState(lx,k,lz,ore);
            }
        }
        if(edge.royal && t>=.999)
            GoblinRoyalCave.cut(p,lx,lz,w.getSeed(),x-centerX(x),z-centerZ(z),x,z,top,edge.southWorks);
    }

    /** Blue-gray slate beds: no dirt or red strata, even at the crest. */
    static IBlockState stratum(long seed,int x,int y,int z,double bank){
        double fold=2.1*Math.sin(z*.048+(seed&31)*.17)+1.4*Math.sin(x*.076+z*.051);
        double grain=Math.sin(x*.43+z*.22+y*.12)+Math.sin(z*.57-x*.24);
        int bed=Math.floorMod((int)Math.floor(y+fold),19);
        if(bank<3.6)return grain>1.3?SCREE:bed<5?SLATE:DARK_SLATE;
        if(bed==0)return grain<.95?SILVER:SLATE;
        if(bed<5)return grain>1.20?SHALE:DARK_SLATE;
        if(bed<9)return grain>1.28?SCREE:SLATE;
        if(bed<14)return grain<-.63?DARK_SLATE:SHALE;
        return grain>1?SCREE:SLATE;
    }

    static int grass(BlockPos p) {
        double v=Math.sin(p.getX()*.023+p.getZ()*.029);
        return v>.36 ? 0x5c695b : 0x495c54;
    }
}
