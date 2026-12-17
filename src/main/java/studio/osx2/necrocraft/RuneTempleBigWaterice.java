package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;

/** The dry River Reservoir and the Snowbound Refuge. South is +Z in both plans. */
final class RuneTempleBigWaterice {
    private RuneTempleBigWaterice() {}

    static RuneTempleBigBuilder plan(int meta) {
        if (meta == 5) return reservoir();
        if (meta == 7) return refuge();
        throw new IllegalArgumentException("No Waterice temple for rune " + meta);
    }

    private static RuneTempleBigBuilder reservoir() {
        RuneTempleBigBuilder b = new RuneTempleBigBuilder(5, -4, 23, false);
        Block stone = Blocks.STONEBRICK, cream = Blocks.SANDSTONE, clay = Blocks.HARDENED_CLAY;
        Block teal = Blocks.CYAN_GLAZED_TERRACOTTA, lamp = LairDecor.PLAGUE_LIGHT;
        IBlockState glass = Blocks.STAINED_GLASS.getDefaultState().withProperty(BlockStainedGlass.COLOR, EnumDyeColor.LIGHT_BLUE);

        // Start at the south arcade, then ascend the filter hall, cistern and crown basin.
        b.room(0,24,42,47,58,0,8,cream,stone,teal,lamp);
        b.room(1,2,36,18,55,2,11,cream,clay,teal,lamp);
        b.room(2,5,11,24,31,4,14,stone,clay,teal,lamp);
        b.room(3,30,8,58,29,5,16,cream,stone,teal,lamp);
        waterRoof(b,24,42,47,58,8,cream,teal,lamp,glass);
        waterRoof(b,2,36,18,55,11,cream,teal,lamp,glass);
        waterRoof(b,5,11,24,31,14,cream,teal,lamp,glass);
        waterRoof(b,30,8,58,29,16,cream,teal,lamp,glass);

        // Sealed raised flumes: clear glass over patterned stone, never flowing water.
        for (int z=8; z<=56; z++) {
            int y = z<22?12:z<37?10:8;
            b.put(60,y,z,teal);
            b.put(61,y,z,teal);
            b.put(59,y+1,z,cream);
            b.put(62,y+1,z,cream);
            b.put(60,y+1,z,glass);
            b.put(61,y+1,z,glass);
            if ((z-8)%7==0) {
                b.box(59,-2,z,59,y,z,stone);
                b.box(62,-2,z,62,y,z,stone);
                b.put(59,y+2,z,lamp);
                b.put(62,y+2,z,lamp);
            }
            if (z==22 || z==37) {
                b.box(60,y+2,z,61,y+2,z,teal);
                b.put(60,y+3,z,glass);
                b.put(61,y+3,z,glass);
            }
        }
        for (int z=39; z<=56; z+=6) {
            b.box(21,-2,z,21,6,z,stone);
            b.put(21,7,z,cream);
        }

        // Arcade and a pair of buttressed piers framing the southern gate.
        for (int side : new int[]{-1,1}) {
            int x=35+side*6;
            b.box(x-1,-3,59,x+1,7,62,stone);
            b.box(x-1,7,59,x+1,8,62,cream);
            b.put(x,5,62,lamp);
            b.put(x,9,61,teal);
        }
        arch(b,35,61,6,cream);
        for(int z=59;z<=62;z++) b.put(35,9,z,teal);

        b.connect(0,1,stone,cream,lamp);
        b.connect(1,2,clay,cream,lamp);
        b.connect(2,3,stone,cream,lamp);
        b.entrance(stone,cream,lamp);
        return b;
    }

    private static void waterRoof(RuneTempleBigBuilder b,int x0,int z0,int x1,int z1,int y,
                                  Block rim,Block blue,Block lamp,IBlockState glass) {
        b.ring(x0,z0,x1,z1,y+1,rim);
        b.ring(x0+2,z0+2,x1-2,z1-2,y+2,rim);
        b.ring(x0+4,z0+4,x1-4,z1-4,y+3,blue);
        for (int z=z0+5;z<=z1-5;z++) for(int x=x0+5;x<=x1-5;x++) {
            b.put(x,y+2,z,blue);
            if(((x+z)&3)!=0) b.put(x,y+3,z,glass);
        }
        for (int x : new int[]{x0+3,x1-3}) for(int z : new int[]{z0+3,z1-3}) {
            b.put(x,y+2,z,rim);
            b.put(x,y+3,z,lamp);
        }
    }

    private static void arch(RuneTempleBigBuilder b,int x,int z,int y,Block cream) {
        for (int offset=-6; offset<=6; offset++) {
            int level=y+(6-Math.abs(offset))/2;
            b.put(x+offset,level,z,cream);
            b.put(x+offset,level+1,z,cream);
        }
    }

    private static RuneTempleBigBuilder refuge() {
        RuneTempleBigBuilder b = new RuneTempleBigBuilder(7,-4,25,false);
        Block dark=Blocks.STONEBRICK, gray=Blocks.COBBLESTONE, snow=Blocks.SNOW;
        Block blue=Blocks.BLUE_GLAZED_TERRACOTTA, lamp=LairDecor.LAMP;
        IBlockState glacial=Blocks.STAINED_GLASS.getDefaultState().withProperty(BlockStainedGlass.COLOR,EnumDyeColor.BLUE);
        b.room(0,17,44,46,60,0,9,gray,dark,snow,lamp);
        b.room(1,12,23,33,39,3,14,dark,gray,snow,lamp);
        b.room(2,40,23,58,39,1,10,gray,dark,blue,lamp);
        b.room(3,20,2,55,18,4,15,dark,gray,snow,lamp);
        gable(b,17,44,46,60,9,7,false,snow,dark,blue,lamp,glacial);
        gable(b,12,23,33,39,14,7,false,snow,dark,blue,lamp,glacial);
        gable(b,40,23,58,39,10,6,false,snow,dark,blue,lamp,glacial);
        gable(b,20,2,55,18,15,8,true,snow,dark,blue,lamp,glacial);

        // Snow-capped north/south ribs on the great roof, and side buttresses away from portals.
        ribs(b,16,47,59,7,dark,snow);
        ribs(b,47,47,59,7,dark,snow);
        ribs(b,11,26,38,11,dark,snow);
        ribs(b,59,26,38,9,dark,snow);
        ribs(b,19,4,16,13,dark,snow);
        ribs(b,56,4,16,13,dark,snow);
        for (int side : new int[]{-1,1}) {
            int x=31+side*5;
            b.box(x-1,-3,62,x+1,7,63,dark);
            b.put(x,8,63,snow);
            b.put(x,5,63,lamp);
        }
        arch(b,31,63,7,blue);

        b.connect(0,1,dark,gray,lamp);
        b.connect(1,2,dark,gray,lamp);
        b.connect(2,3,dark,gray,lamp);
        b.entrance(dark,gray,lamp);
        return b;
    }

    /** Roof silhouette rises on both sides; front and back have colored, non-luminous gable infill. */
    private static void gable(RuneTempleBigBuilder b,int x0,int z0,int x1,int z1,int y,int lift,
                              boolean alongX,Block snow,Block slate,Block blue,Block lamp,IBlockState glass) {
        int a0=alongX?x0:z0, a1=alongX?x1:z1, u0=alongX?z0:x0, u1=alongX?z1:x1;
        int mid=(u1-u0)/2;
        for(int u=u0;u<=u1;u++) {
            int yRoof=y+1+(lift*Math.min(u-u0,u1-u))/mid;
            for(int a=a0;a<=a1;a++) {
                int x=alongX?a:u,z=alongX?u:a;
                boolean rib=(a-a0)%6==0;
                if(a==a0 || a==a1) for(int iy=y+1;iy<yRoof;iy++) {
                    boolean window=Math.abs(u-(u0+u1)/2)<=2 && iy>y+1;
                    if(window) b.put(x,iy,z,glass); else b.put(x,iy,z,blue);
                }
                if(rib && yRoof>y+1 && a!=a0 && a!=a1) b.put(x,yRoof-1,z,slate);
                b.put(x,yRoof,z,snow);
                if(rib && u==u0+mid) b.put(x,yRoof+1,z,lamp);
            }
        }
    }

    private static void ribs(RuneTempleBigBuilder b,int x,int fromZ,int toZ,int height,Block stone,Block snow) {
        for(int z=fromZ;z<=toZ;z+=4) {
            b.box(x,-2,z,x,height,z+1,stone);
            b.put(x,height+1,z,snow);
            b.put(x,height+1,z+1,snow);
        }
    }
}
