package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** Two 4x4-chunk structures; the builder owns room thresholds and traversal. */
final class RuneTempleBigMountainwood {
    private RuneTempleBigMountainwood() {}

    static RuneTempleBigBuilder plan(int meta) {
        if (meta==6) return thunder();
        if (meta==9) return thorns();
        return null;
    }

    private static RuneTempleBigBuilder thunder() {
        RuneTempleBigBuilder b=new RuneTempleBigBuilder(6,-1,41,false);
        Block stone=Blocks.STONEBRICK, pier=Blocks.COBBLESTONE, white=Blocks.QUARTZ_BLOCK;
        Block dark=LairDecor.PLAGUE_BRICK, light=LairDecor.PLAGUE_LIGHT;
        b.room(0,6,34,25,53,0,9,stone,pier,dark,light);
        b.room(1,35,33,57,54,2,13,dark,stone,white,light);
        b.room(2,36,6,57,23,4,17,stone,pier,white,light);
        b.room(3,5,6,24,25,6,21,dark,stone,white,light);

        footing(b,36,34,56,53,2,pier,dark);
        footing(b,37,7,56,22,4,pier,stone);
        footing(b,6,7,23,24,6,stone,dark);

        // Entry buttresses on stone plinths; the middle is kept clear from south to room 0.
        for (int x:new int[]{3,29}) {
            tower(b,x,50,0,14,stone,dark,light);
            b.box(x-1,0,55,x+1,1,61,pier);
            b.box(x,2,55,x,6,60,stone);
        }
        b.box(5,10,55,25,11,57,stone);
        b.box(10,12,55,20,13,56,dark);
        b.box(12,14,56,18,14,56,white);
        b.put(15,13,57,light);
        for (int x:new int[]{10,20}) b.box(x,0,57,x,9,57,x==10?pier:stone);

        // Long pitched gallery roof. Stone base and pale ribs make a distinct low silhouette.
        for (int j=0;j<6;j++) {
            int x0=34+j,x1=58-j,y=14+j;
            b.box(x0,y,32,x1,y,55,j==0?white:dark);
            for(int z:new int[]{33,38,44,50,54}) {
                b.put(x0,y,z,white);
                b.put(x1,y,z,white);
            }
        }
        b.box(45,20,33,47,20,54,stone);
        for(int z:new int[]{35,43,51}) b.put(46,21,z,light);

        // Open viewing deck and the separate northern sighting beacon.
        b.box(36,18,6,57,19,23,stone);
        for (int x=36;x<=57;x+=3) {
            b.box(x,20,6,x,21,6,white);
            b.box(x,20,23,x,21,23,white);
        }
        for (int z=8;z<=22;z+=3) b.box(57,20,z,57,21,z,white);
        b.box(49,20,10,54,22,15,dark);
        b.box(50,23,11,53,27,14,stone);
        b.ring(49,10,54,15,28,white);
        b.box(50,28,11,53,28,14,light);
        b.box(49,29,10,54,29,15,dark);

        // Geodesic silhouette: one great observatory, not repeated domes.
        for(int j=0;j<=9;j++) {
            int radius=j<3?11:j<6?10-(j-3):7-(j-6)*2;
            int y=22+j;
            for(int dx=-radius;dx<=radius;dx++) for(int dz=-radius;dz<=radius;dz++) {
                if(Math.abs(dx)+Math.abs(dz)>radius+5) continue;
                boolean rib=dx==0||dz==0||Math.abs(dx)==Math.abs(dz);
                b.put(14+dx,y,15+dz,rib?white:j>=4&&(Math.abs(dx)==1||Math.abs(dz)==1)?Blocks.STAINED_GLASS:dark);
            }
        }
        b.box(13,32,14,15,35,16,stone);
        b.ring(12,13,16,17,36,white);
        b.put(14,36,15,light);
        b.box(14,37,15,14,40,15,white);
        b.put(14,41,15,LairDecor.NECRO_CRYSTAL);

        // Zodiac meridian and illuminated frames at the four stations. All inlays are flush.
        for(int z=8;z<=23;z++) b.put(14,6,z,white);
        for(int x=7;x<=22;x++) b.put(x,6,15,white);
        b.ring(8,9,20,21,6,stone);
        for(int x:new int[]{8,20}) for(int z:new int[]{9,21})
            b.put(x,6,z,light);
        b.altar=new BlockPos(14,7,15);
        b.put(14,6,15,light);
        b.connect(0,1,stone,dark,light);
        b.connect(1,2,pier,stone,light);
        b.connect(2,3,stone,white,light);
        b.entrance(pier,stone,light);
        return b;
    }

    private static void footing(RuneTempleBigBuilder b,int x0,int z0,int x1,int z1,int f,Block wall,Block base) {
        for (int x:new int[]{x0,x1}) for (int z:new int[]{z0,z1}) {
            b.box(x-1,0,z-1,x+1,0,z+1,base);
            if(f>1) b.box(x-1,1,z-1,x+1,f-1,z+1,wall);
        }
    }

    private static void tower(RuneTempleBigBuilder b,int x,int z,int y0,int y1,Block s,Block trim,Block light) {
        b.box(x-2,y0,z-2,x+2,y0+2,z+2,s);
        b.box(x-1,y0+3,z-1,x+1,y1-2,z+1,s);
        b.ring(x-2,z-2,x+2,z+2,y1-1,trim);
        for(int dx:new int[]{-2,2}) for(int dz:new int[]{-2,2})
            b.put(x+dx,y1,z+dz,trim);
        b.put(x,y1-1,z,light);
    }

    private static RuneTempleBigBuilder thorns() {
        RuneTempleBigBuilder b=new RuneTempleBigBuilder(9,-1,28,false);
        Block moss=LairDecor.PLAGUE_MOSS, root=Blocks.LOG, bark=Blocks.LOG2;
        Block slate=Blocks.MOSSY_COBBLESTONE, board=Blocks.PLANKS, light=LairDecor.PLAGUE_LIGHT;
        IBlockState leaves=Blocks.LEAVES.getDefaultState().withProperty(BlockLeaves.DECAYABLE,false)
                .withProperty(BlockLeaves.CHECK_DECAY,false);
        b.room(0,36,36,57,54,0,8,slate,moss,root,light);
        b.room(1,37,7,58,25,3,13,board,moss,bark,light);
        b.room(2,6,6,27,25,5,17,slate,moss,root,light);
        b.room(3,5,35,27,55,1,15,moss,slate,root,light);

        footing(b,38,8,57,24,3,bark,moss);
        footing(b,7,7,26,24,5,root,moss);
        footing(b,6,36,26,54,1,bark,moss);

        // Broad natural south arch and path markers. Supports remain outside the route.
        for(int side:new int[]{-1,1}) {
            int x=46+side*5;
            b.box(x-1,0,56,x+1,5,60,root);
            b.box(x-1,5,56,x+1,8,59,bark);
            b.put(x-side,2,60,light);
            for(int length=1;length<=4;length++) {
                int xx=x+side*length;
                b.box(xx,0,59,xx,Math.max(0,4-length),61,bark);
            }
        }
        b.box(42,7,56,50,8,59,root);
        b.ring(41,55,51,60,9,bark);
        crown(b,46,10,58,3,leaves);
        b.put(46,7,60,light);

        // Roots grow OVER the passage from vestige to raised grove; upper gap stays a sky slit.
        tree(b,60,43,0,10,4,root,leaves);
        tree(b,60,19,0,14,3,bark,leaves);
        tree(b,32,11,0,17,4,root,leaves);
        tree(b,2,18,0,17,3,bark,leaves);
        tree(b,3,42,0,17,4,root,leaves);
        tree(b,29,50,0,11,4,bark,leaves);
        for(int x=59;x<=61;x++) {
            b.box(x,0,29,x,5,33,bark);
            b.box(x,6,30,x,8,32,moss);
        }
        b.box(54,9,26,57,10,35,root);
        b.box(56,11,27,59,11,33,bark);
        crown(b,56,12,30,3,leaves);

        // Two vaults under branching roof ribs, distinct high sheltered grove to the north.
        for(int z:new int[]{9,15,21}) {
            b.box(39,14,z,55,14,z,root);
            b.box(42,15,z,52,15,z,bark);
            b.box(45,16,z,49,16,z,root);
            b.put(47,15,z+1,light);
        }
        for(int x:new int[]{8,13,19,25}) {
            b.box(x,18,7,x,18,24,root);
            b.box(x,19,10,x,19,21,bark);
            b.box(x,20,13,x,20,18,root);
        }
        for(int x:new int[]{9,24}) for(int z:new int[]{10,22})
            crown(b,x,21,z,4,leaves);

        // Crown court, one huge stepped trunk whose branches throw a readable silhouette.
        b.box(14,16,43,18,22,47,bark);
        b.box(15,23,44,17,27,46,root);
        for(int d=1;d<=9;d++) {
            int y=18+d/3;
            b.box(16-d,y,44,16-d,y+1,46,bark);
            b.box(16+d,y,44,16+d,y+1,46,root);
        }
        for(int x:new int[]{8,16,24}) for(int z:new int[]{42,49})
            crown(b,x,x==16?25:23,z,4,leaves);
        for(int y=16;y<=18;y++) {
            b.ring(6,36,26,54,y,y==18?root:moss);
            for(int x:new int[]{8,23}) b.put(x,y,36,light);
        }

        // Room-scale decorative icons, sized and lit to read from the entrance and walkable.
        for(int dx=-6;dx<=6;dx++) {
            int z=45+Math.abs(dx)/2;
            b.put(16+dx,1,z,root);
            b.put(16+dx,1,90-z,bark);
        }
        b.altar=new BlockPos(16,2,45);
        b.put(16,1,45,light);
        b.connect(0,1,root,board,light);
        b.connect(1,2,moss,board,light);
        b.connect(2,3,bark,slate,light);
        b.entrance(root,slate,light);
        return b;
    }

    private static void tree(RuneTempleBigBuilder b,int x,int z,int low,int high,int radius,Block root,IBlockState leaves) {
        b.box(x,low,z,x,high,z,root);
        for(int sign:new int[]{-1,1}) {
            int zz=z+sign;
            b.box(x,low,zz,x,low+3,zz,root);
            b.box(x,high-3,z+2*sign,x,high-1,z+2*sign,root);
        }
        crown(b,x,high,z,radius,leaves);
    }

    private static void crown(RuneTempleBigBuilder b,int x,int y,int z,int radius,IBlockState leaves) {
        for(int dy=0;dy<=2;dy++) {
            int r=radius-dy;
            for(int dx=-r;dx<=r;dx++) for(int dz=-r;dz<=r;dz++) {
                int px=x+dx,pz=z+dz;
                if(px<1||px>62||pz<1||pz>62 || Math.abs(dx)+Math.abs(dz)>2*r-1) continue;
                b.put(px,y+dy,pz,leaves);
            }
        }
    }
}
