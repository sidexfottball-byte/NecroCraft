package studio.osx2.necrocraft;

import java.util.Arrays;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import static studio.osx2.necrocraft.SpireLayout.*;

/** One room, one recognizable threshold. Heights are half-blocks measured above the existing deck. */
final class SpireVestibule {
    static final int VERSION=7, HEIGHT_HALF=6, MARK_Y=3;
    static final int[] MARK={-2,0};
    static final int[] LATCHES={-2,0,4}; // the cracked crown is the middle latch
    static final int[] SIGN_AT={9,-5};
    private static final int SIDE=15, EMPTY=-1;
    private static final int[][] PLANE=new int[SIDE*2+1][SIDE*2+1];
    static {
        for(int[] row:PLANE)Arrays.fill(row,EMPTY);
        // Main room, single north door, connected vestibule. No alternate copies or exits there.
        paint(-6,6,-3,5,HEIGHT_HALF);
        paint(-1,1,-4,-4,HEIGHT_HALF);
        paint(-3,3,-7,-5,HEIGHT_HALF);

        // A broad six-step descent. The tall raised room keeps all construction off the lower floor.
        for(int x=4;x<=9;x++)paint(x,x,-7,-5,9-x);
        paint(10,12,-14,-5,0);
        // Long return; six separate half-block rises, with flat sections and low ribs between.
        int[] rise={7,3,-1,-4,-7,-10};
        for(int x=-12;x<=9;x++){
            int h=0;
            for(int riser:rise)if(x<=riser)h++;
            paint(x,x,-14,-12,h);
        }
        paint(-12,-10,-11,-6,HEIGHT_HALF);
        paint(-9,-4,-7,-6,HEIGHT_HALF);

        // South approach is always open for backtracking. The only route forward is the gated east passage.
        paint(-1,1,6,6,HEIGHT_HALF);
        for(int z=7;z<=12;z++)paint(-1,1,z,z,12-z);
        paint(7,10,1,3,HEIGHT_HALF);
        for(int z=4;z<=9;z++)paint(8,10,z,z,9-z);
        paint(8,10,10,11,0);
    }

    private SpireVestibule(){}
    private static void paint(int x0,int x1,int z0,int z1,int h){
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)PLANE[x+SIDE][z+SIDE]=h;
    }
    private static int height(int x,int z){
        return Math.abs(x)>SIDE||Math.abs(z)>SIDE?EMPTY:PLANE[x+SIDE][z+SIDE];
    }
    private static boolean border(int x,int z){
        if(z>=13||z>=12&&x>=8&&x<=10)return false;
        return height(x+1,z)!=EMPTY||height(x-1,z)!=EMPTY||height(x,z+1)!=EMPTY||height(x,z-1)!=EMPTY;
    }

    static void build(WorldServer w,NecromancerTower.Tower t){
        for(int x=-14;x<=14;x++)for(int z=-15;z<=13;z++){
            int h=height(x,z);
            if(h==EMPTY){
                if(!border(x,z))continue;
                for(int y=0;y<9;y++)put(w,t,LOOP,x,y,z,y==7?BRONZE:
                    (x+2*z)%7==0?RIVET:((x^z^y)&3)==0?SLATE:DARK);
            } else {
                int whole=h/2;
                boolean main=Math.abs(x)<=6&&z>=-3&&z<=5;
                for(int y=0;y<whole;y++)put(w,t,LOOP,x,y,z,y==whole-1&&main
                    ? (x==0||z==0||Math.abs(x)==5&&Math.abs(z)<=3?BRONZE:SLATE) : DARK);
                for(int y=whole;y<9;y++)put(w,t,LOOP,x,y,z,AIR);
                if((h&1)==1)put(w,t,LOOP,x,whole,z,SpireVestibuleBlock.state(SpireVestibuleBlock.HALF));
                if(h==0&&(z==-6&&x>=4||x==11||z==-13&&Math.floorMod(x,3)==0))
                    put(w,t,LOOP,x,-1,z,RIVET);
            }
        }

        // A specific lintel and two bright dry lanterns identify one shared door from either side.
        for(int x=-2;x<=2;x++)put(w,t,LOOP,x,6,-4,x==0?RIVET:BRONZE);
        for(int x:new int[]{-2,2}){
            for(int y=3;y<=5;y++)put(w,t,LOOP,x,y,-4,y==4?SOUL:RIVET);
            lantern(w,t,x,6,-3);
            lantern(w,t,x,6,-5);
        }
        // Break the outbound line of sight toward the return branch without obstructing its three-block opening.
        for(int y=3;y<=6;y++)put(w,t,LOOP,-2,y,-6,y==5?BRONZE:DARK);
        lantern(w,t,2,6,-6);
        for(int z:new int[]{-2,4})for(int x:new int[]{-5,5})lantern(w,t,x,6,z);

        // Bright station under the wayfinding plaque; its back is a separate engraved, readable face.
        for(int x=8;x<=12;x++)put(w,t,LOOP,x,4,-6,BRONZE);
        for(int x:new int[]{8,10,12})lantern(w,t,x,3,-6);
        put(w,t,LOOP,SIGN_AT[0],0,SIGN_AT[1],RIVET);
        put(w,t,LOOP,SIGN_AT[0],1,SIGN_AT[1],SpireVestibuleBlock.facing(
            SpireVestibuleBlock.SIGN,t.right().getOpposite()));
        // The apparent shaft of light is fenced into the wall, not another exit.
        for(int z=-7;z<=-5;z++){
            put(w,t,LOOP,13,0,z,BRONZE);
            put(w,t,LOOP,13,1,z,SOUL);
            put(w,t,LOOP,13,2,z,SOUL);
            put(w,t,LOOP,12,2,z,BARS);
            put(w,t,LOOP,13,3,z,BRONZE);
        }

        for(int x:new int[]{8,4,0,-3,-6,-9,-12}){
            int h=(height(x,-13)+1)/2+3;
            for(int z=-14;z<=-12;z++)put(w,t,LOOP,x,h,z,BRONZE);
            lantern(w,t,x,h-1,-14);
        }
        lantern(w,t,11,3,-10);
        lantern(w,t,-11,6,-9);
        lantern(w,t,-6,6,-7);
        // Low table gives the player's own emblem a persistent physical location beside the door.
        prop(w,p(t,LOOP,MARK,MARK_Y),12);
        inscription(w,t,LOOP,-3,3,1,"vestibule_mark");
        for(int i=0;i<LATCHES.length;i++){
            int z=LATCHES[i];
            put(w,t,LOOP,6,4,z,SpireVestibuleBlock.facing(SpireVestibuleBlock.LATCH,t.right().getOpposite()));
            if(i==1)put(w,t,LOOP,6,5,z,SpireVestibuleBlock.facing(SpireVestibuleBlock.CROWN,t.right().getOpposite()));
            else prop(w,p(t,LOOP,6,5,z),i==0?0:1);
        }
        for(int z=1;z<=3;z++)put(w,t,LOOP,7,6,z,RIVET);
        gate(w,t,false);
    }

    private static void lantern(WorldServer w,NecromancerTower.Tower t,int x,int y,int z){
        put(w,t,LOOP,x,y,z,SpireVestibuleBlock.state(SpireVestibuleBlock.LAMP));
    }

    static void gate(WorldServer w,NecromancerTower.Tower t,boolean open){
        for(int z=1;z<=3;z++)for(int y=3;y<=5;y++)put(w,t,LOOP,7,y,z,open?AIR:BARS);
    }
}
