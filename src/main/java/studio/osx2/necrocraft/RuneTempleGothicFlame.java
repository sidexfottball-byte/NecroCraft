package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;

/** N19 Flame: a dark, rib-vaulted desert foundry. Nothing in the scenery is a live trap. */
final class RuneTempleGothicFlame {
    private static final Block SAND=Blocks.SANDSTONE, RED=Blocks.RED_SANDSTONE,
        CLAY=Blocks.HARDENED_CLAY, DARK=Blocks.NETHER_BRICK, EMBER=Blocks.RED_NETHER_BRICK,
        LAMP=LairDecor.LAMP;
    private static final IBlockState COAL=Blocks.LOG2.getStateFromMeta(13), // dark oak with bark on all sides
        GLASS=Blocks.STAINED_GLASS.getStateFromMeta(EnumDyeColor.RED.getMetadata());
    private RuneTempleGothicFlame() {}

    static RuneTempleBigBuilder plan() {
        RuneTempleBigBuilder b=new RuneTempleBigBuilder(8,-2,37,false);
        // Keep existing trial rectangles, floor levels and registration coordinates byte-for-byte.
        b.room(0,6,38,25,54,0,9,RED,CLAY,DARK,LAMP);
        b.room(1,6,7,25,27,2,13,RED,CLAY,DARK,LAMP);
        b.room(2,37,7,56,27,4,12,RED,CLAY,DARK,LAMP);
        b.room(3,37,38,56,54,2,16,RED,CLAY,DARK,LAMP);

        nave(b,5,37,26,55,0,9,12,SAND);
        nave(b,5,6,26,28,2,13,13,RED);
        nave(b,36,6,57,28,4,12,10,SAND);
        nave(b,36,37,57,55,2,16,17,RED);

        // Entry: paired dark ribs and recessed bays draw the eye toward the clear central avenue.
        for(int z:new int[]{40,45,50,53}) {
            pier(b,6,z,0,7,1);
            pier(b,25,z,0,7,-1);
            b.box(7,1,z,8,1,z+1,RED);
            b.box(23,1,z,24,1,z+1,RED);
            b.put(7,2,z,GateDecor.BRAZIER);
            b.put(24,2,z,GateDecor.BRAZIER);
        }

        // Furnace hall: over-wall stack towers and non-interactive sealed heat galleries.
        stack(b,8,10,11,32);
        stack(b,23,10,11,35);
        gallery(b,7,3,8,26);
        // The right gallery is interrupted at the room-side approach, not just inside
        // the corridor. End caps stop just outside the full width z=15..19.
        gallery(b,24,3,9,13);
        gallery(b,24,3,21,26);
        for(int z:new int[]{9,14,19,24}){
            b.box(9,9,z,10,10,z,DARK);
            b.box(21,9,z,22,10,z,DARK);
            b.put(10,8,z,LAMP);
            b.put(21,8,z,LAMP);
        }

        // Drawing/tempering hall: a lower, lighter sheltered aisle; timber braces never touch the floor lane.
        for (int z:new int[]{9,14,19,24}) {
            pier(b,37,z,4,10,1);
            pier(b,56,z,4,10,-1);
            for(int x=39;x<=54;x++) b.put(x,10,z,COAL);
            b.put(40,9,z,LAMP);
            b.put(53,9,z,LAMP);
            b.box(39,5,z,41,5,z+1,DARK);
            b.box(52,5,z,54,5,z+1,EMBER);
            b.put(40,6,z,GateDecor.BRAZIER);
            b.put(53,6,z,GateDecor.BRAZIER);
        }

        // Main hall: flanking pillars, rich sandstone bands, skyline pinnacles. Centre left open for altar/boss.
        for(int z:new int[]{40,44,48,52}) {
            pier(b,37,z,2,14,1);
            pier(b,56,z,2,14,-1);
            b.box(58,0,z,59,10,z+1,RED);
            b.box(58,2,z,59,4,z+1,DARK);
            b.box(58,10,z,58,16,z+1,DARK);
            b.put(58,17,z,EMBER);
            b.put(55,6,z,LAMP);
            b.put(38,6,z,LAMP);
            b.box(40,3,z,41,3,z+1,EMBER);
            b.box(52,3,z,53,3,z+1,EMBER);
        }
        for(int x:new int[]{39,54}) {
            stack(b,x,39,16,30);
        }
        southPortal(b);

        // Carve the five-wide, four-high authored corridors and south entrance last.
        b.connect(0,1,DARK,RED,LAMP);
        b.connect(1,2,DARK,RED,LAMP);
        b.connect(2,3,DARK,RED,LAMP);
        b.entrance(DARK,RED,LAMP);
        // The shared builder marks walking lines with full plague lightstones.
        // Swap only this blueprint's palette to an existing full amber fixture.
        IBlockState amber=LAMP.getDefaultState();
        for(IBlockState[][] slice:b.cells)for(IBlockState[] column:slice)
            for(int z=0;z<column.length;z++)
                if(column[z]!=null&&column[z].getBlock()==LairDecor.PLAGUE_LIGHT)column[z]=amber;
        return b;
    }

    private static int half(int h,int limit){
        // Nearly vertical spring, then a pronounced narrowing to one dark ridge.
        return Math.max(0,10-(int)Math.round(10.*h*h/(limit*limit)));
    }

    private static void nave(RuneTempleBigBuilder b,int x0,int z0,int x1,int z1,int floor,int spring,int rise,Block skin){
        int cx=(x0+x1)/2;
        // Thick side walls and pointed glazing. Windows never take the lower route or a floor cell.
        for(int z=z0+3;z<=z1-3;z+=4) {
            for(int x:new int[]{x0,x1}) {
                for(int y=floor+3;y<spring-1;y++){
                    b.put(x,y,z-1,DARK);
                    b.put(x,y,z+1,DARK);
                    b.put(x,y,z,GLASS);
                }
                b.put(x,floor+2,z,EMBER);
                b.put(x,spring-1,z,GLASS);
                b.put(x,spring,z,DARK);
                b.put(x,floor+4,z-1,RED);
                if(floor+5<spring) b.put(x,floor+5,z+1,LAMP);
            }
        }
        for(int x=x0;x<=x1;x++)for(int z:new int[]{z0,z1}) {
            if((x&1)==0)b.put(x,spring-1,z,EMBER);
            b.put(x,spring,z,DARK);
        }
        for(int z=z0;z<=z1;z++) {
            b.put(x0,spring-1,z,DARK);
            b.put(x1,spring-1,z,DARK);
            if((z&1)==0){b.put(x0,spring-2,z,EMBER);b.put(x1,spring-2,z,EMBER);}
        }

        // Explicit air releases the old flat roof. Overlapping stair courses seal the shell.
        for(int h=0;h<=rise;h++) {
            int y=spring+h, w=half(h,rise), next=h==rise?0:half(h+1,rise);
            int a=cx-w,d=cx+1+w;
            if (w>=1) b.clear(a+1,y,z0+1,d-1,y,z1-1);
            for(int z=z0;z<=z1;z++) {
                boolean gable=z==z0||z==z1;
                boolean rib=(z-z0)%4==0 || gable;
                b.box(a,y,z,cx-next,y,z,rib?DARK:skin);
                b.box(cx+1+next,y,z,d,y,z,rib?DARK:skin);
                if(gable){
                    for(int x=a+1;x<d;x++){
                        int u=Math.min(Math.abs(x-cx),Math.abs(x-cx-1));
                        b.put(x,y,z,h>=2&&h<rise-1&&u<=Math.max(0,3-h/3)?GLASS:(h%3==0?EMBER:skin).getDefaultState());
                    }
                    b.put(a,y,z,DARK);b.put(d,y,z,DARK);
                    if(h<rise-2 && h%4==1)b.put(cx,y,z,LAMP);
                }else if(rib && h>=1 && w>=2){
                    // Underhung line of dark stone picks out the inside of every rib.
                    b.put(a+1,y,z,DARK);b.put(d-1,y,z,DARK);
                    if(h%5==2) {b.put(a+2,y,z,LAMP);b.put(d-2,y,z,LAMP);}
                }
            }
        }
        for(int z=z0;z<=z1;z++) {
            b.put(cx,spring+rise,z,DARK);b.put(cx+1,spring+rise,z,DARK);
            if((z-z0)%4==0) {b.put(cx,spring+rise+1,z,EMBER);b.put(cx+1,spring+rise+1,z,DARK);}
        }
    }

    private static void pier(RuneTempleBigBuilder b,int x,int z,int f,int high,int inward){
        b.box(x,f+1,z,x,f+2,z+1,DARK);
        b.box(x,f+3,z,x,high-1,z,EMBER);
        b.box(x,high,z,x,high,z+1,DARK);
        b.put(x+inward,high,z,DARK);
        if(high>=f+6)b.put(x+inward,high-1,z,LAMP);
    }

    /** Cage has a full roof, front, rear and both end faces. Solid glass allows the heat to read without contact. */
    private static void gallery(RuneTempleBigBuilder b,int x,int y,int from,int to){
        b.box(x-1,y,from-1,x+1,y,to+1,DARK);
        for(int z=from;z<=to;z++) {
            b.put(x,y+1,z,Blocks.MAGMA);
            b.put(x-1,y+1,z,GLASS);
            b.put(x+1,y+1,z,GLASS);
            b.put(x,y+2,z,z%4==2?LAMP:DARK);
            b.put(x-1,y+2,z,DARK);
            b.put(x+1,y+2,z,DARK);
        }
        b.box(x-1,y+1,from-1,x+1,y+2,from-1,EMBER);
        b.box(x-1,y+1,to+1,x+1,y+2,to+1,EMBER);
    }
    private static void stack(RuneTempleBigBuilder b,int x,int z,int from,int cap){
        b.box(x-2,from,z-2,x+2,from+4,z+2,RED);
        for(int y=from+5;y<=cap;y++){
            b.ring(x-1,z-1,x+1,z+1,y,y%5==0?EMBER:DARK);
            b.put(x,y,z,Blocks.AIR);
        }
        b.ring(x-2,z-2,x+2,z+2,cap,RED);
        b.ring(x-2,z-2,x+2,z+2,cap+1,DARK);
        for(int dx:new int[]{-2,2})for(int dz:new int[]{-2,2})b.put(x+dx,cap+2,z+dz,EMBER);
    }
    private static void southPortal(RuneTempleBigBuilder b){
        // Architecturally wide lit threshold at y0. Its measured walkable throat is opened by entrance().
        b.box(8,0,60,12,8,63,SAND);
        b.box(19,0,60,23,8,63,SAND);
        b.box(9,1,62,10,9,63,DARK);
        b.box(21,1,62,22,9,63,DARK);
        for(int y=6;y<=14;y++){
            int step=(y-6)/2;
            b.box(11+step,y,61,12+step,y,63,y%3==0?DARK:RED);
            b.box(19-step,y,61,20-step,y,63,y%3==0?DARK:RED);
        }
        b.box(15,14,61,16,15,63,DARK);
        b.put(15,15,63,LAMP);
        b.put(16,15,63,LAMP);
        for(int x:new int[]{10,21}) {
            b.put(x,4,63,LAMP);
            b.put(x,8,63,EMBER);
        }
    }
}
