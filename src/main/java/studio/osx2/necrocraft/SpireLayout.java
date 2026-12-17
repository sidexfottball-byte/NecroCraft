package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** Shared spire layout; the newer vestibule replaces only the loop floor for new v7 routes. */
final class SpireLayout {
    static final int VERSION = 6, BOSS = 6, RANGE = 21, ENTRY_OFFSET = 23;
    static final int[] HEIGHT = {0, 10, 20, 30, 40, 50, 62};
    static final int[] WIDTH = {19, 16, 16, 16, 16, 17, 20};
    static final int ARCHIVE=0, LENSES=1, LOOP=2, BRIDGE=3, ECHO=4, WAVES=5;
    static final int[][] RINGS={{-4,5},{0,5},{4,5}};
    static final int[][] RELIEFS={{-10,-9},{0,-12},{10,-9}};
    static final int[] ARCHIVE_BUTTON={0,7}, LOOP_MARK={-2,0}, BRIDGE_CONFIRM={0,-7};
    static final int[][] PRISMS={{-6,-9},{-6,-2},{2,-2},{10,-5},{6,-5},{6,2}};
    static final int[][] SOURCES={{-12,-9},{10,-11}};
    static final int[][] RECEIVERS={{2,7},{11,2}};
    static final int[][] WINCHES={{-4,8},{4,8}};
    static final IBlockState AIR=Blocks.AIR.getDefaultState(), DARK=SpireMasonryBlock.state(0),
            SLATE=SpireMasonryBlock.state(1), BRONZE=SpireMasonryBlock.state(2),
            RIVET=SpireMasonryBlock.state(3),
            SOUL=NecromancerStep.anchored(), BARS=Blocks.IRON_BARS.getDefaultState();
    static final IBlockState CHISEL = RIVET;

    private SpireLayout() {}

    static int floor(double y) {
        for(int i=HEIGHT.length-1;i>=0;i--) if(y>=HEIGHT[i]-.42) return i;
        return -1;
    }

    static BlockPos center(NecromancerTower.Tower t,int f) {return t.pos(0,HEIGHT[f],0);}
    static BlockPos p(NecromancerTower.Tower t,int f,int x,int y,int z){return t.pos(x,HEIGHT[f]+y,z);}
    static BlockPos p(NecromancerTower.Tower t,int f,int[] pos,int h){return p(t,f,pos[0],h,pos[1]);}

    static boolean clipped(int x,int z,int r){return Math.max(Math.abs(x),Math.abs(z))>r || Math.abs(x)+Math.abs(z)>r*2-4;}
    static boolean pit(int x,int z){return Math.abs(x)<=12 && z>=-5 && z<=3;}

    @Nullable static IBlockState block(NecromancerTower.Tower t,int x,int h,int z) {
        int f=Math.max(0,floor(h+1));
        int r=WIDTH[f], dx=Math.abs(x),dz=Math.abs(z);
        if(h < -1) return clipped(x,z,19) ? null : h==-2 && (dx==19||dz==19) ? BRONZE:SLATE;
        int local=h-HEIGHT[f];
        if(clipped(x,z,r)){
            // A setback has a continuous cornice above the preceding floor.
            // The socket is structural; no sky can leak into the side of a tall room.
            if(f>0&&local==-1&&WIDTH[f-1]>r&&!clipped(x,z,WIDTH[f-1]))
                return dx==WIDTH[f-1]||dz==WIDTH[f-1]?BRONZE:SLATE;
            return null;
        }
        if(f==BOSS){
            int rel=h-HEIGHT[BOSS];
            if(rel==NecromancerCrownPlan.ROOF)
                return NecromancerCrownPlan.hatch(x,z) ? NecromancerCrown.roofPanel(x,z) : (dx%5==0||dz%5==0?BRONZE:DARK);
            if(rel>NecromancerCrownPlan.ROOF && rel<NecromancerCrownPlan.TOP-1 && dx<r-1 && dz<r-1 && dx+dz<r*2-5)return AIR;
            if(rel>=NecromancerCrownPlan.TOP-1 && (dx<r-1 && dz<r-1 || ((x+z)&3)==0))return AIR;
        }
        if(local==-1){
            if(f==BRIDGE&&pit(x,z))return AIR;
            if(Math.abs(x)+Math.abs(z)==8|| Math.abs(x)+Math.abs(z)==9&&((dx+dz)&1)==0)return f==BOSS?SOUL:RIVET;
            if(f==BOSS&&((dx==9&&dz<=9)||(dz==9&&dx<=9)))return SOUL;
            return (dx==0||dz==0||dx==r-2||dz==r-2)?BRONZE:material(x,h,z);
        }
        boolean shell=dx==r||dz==r||dx+dz==r*2-4;
        if(!shell){
            if(f==BRIDGE && h==HEIGHT[BRIDGE] && pit(x,z))return AIR;
            return AIR;
        }
        if(f==ARCHIVE&&z==-r&&dx<=2&&local<=3)return AIR;
        if(local==1 || local==HEIGHT[Math.min(f+1,BOSS)]-HEIGHT[f]-2&&f<BOSS)return BRONZE;
        if((dx==r&&z%6==0||dz==r&&x%6==0)&&local%6>0)return RIVET;
        if(local>=4&&local<=7&&((dx==r && Math.abs(z%8)<=1)||(dz==r&&Math.abs(x%8)<=1)))return BARS;
        if(f==BOSS&&local>17&&((x+z)&1)==0&&local>21)return AIR;
        return material(x,h,z);
    }

    private static IBlockState material(int x,int h,int z){
        int n=(x*2353+h*1109+z*7877) ^ (x*37 + z*71);
        switch(n&15){case 0:return SLATE;case 1:case 2:return CHISEL;case 3:return RIVET;default:return DARK;}
    }

    static void set(WorldServer w,BlockPos a,IBlockState s){
        if(!w.getBlockState(a).equals(s))w.setBlockState(a,s,2);
    }
    static void put(WorldServer w,NecromancerTower.Tower t,int f,int x,int y,int z,IBlockState s){set(w,p(t,f,x,y,z),s);}
    static void prop(WorldServer w,BlockPos loc,int n){set(w,loc,SpirePropBlock.state(n));}

    static void inscription(WorldServer w,NecromancerTower.Tower t,int f,int x,int y,int z,String... keys){
        BlockPos at=p(t,f,x,y,z);
        set(w,at, Blocks.STANDING_SIGN.getDefaultState().withProperty(net.minecraft.block.BlockStandingSign.ROTATION,8));
        if(w.getTileEntity(at) instanceof TileEntitySign){
            TileEntitySign sign=(TileEntitySign) w.getTileEntity(at);
            for(int i=0;i<keys.length&&i<4;i++) sign.signText[i]=new TextComponentTranslation("necrocraft.spire.sign."+keys[i]);
            sign.markDirty();
            w.notifyBlockUpdate(at,w.getBlockState(at),w.getBlockState(at),3);
        }
    }

    static void finishLevel(WorldServer w,NecromancerTower.Tower t,int f) {
        int r=WIDTH[f], from=HEIGHT[f];
        // Thick ribs and low fixtures: the prop models provide light without spawning vanilla particles.
        for(int side:new int[]{-1,1}) for(int az:new int[]{-10,-3,7,10}) {
            if(f==LOOP||f==BRIDGE && az==7||f==BOSS && az==7)continue;
            int x=side*(r-5);
            if(Math.abs(x)>=12&&az>=1)continue;
            for(int y=0;y<4;y++)put(w,t,f,x,y,az,y==0?CHISEL:y==2?BRONZE:DARK);
            prop(w,p(t,f,x,4,az),13);
        }
        // Light inlays are integral to the floor, avoiding light in the player collision plane.
        for(int x=-r+3;x<=r-3;x++)for(int z=-r+3;z<=r-3;z++){
            if(f==BRIDGE&&pit(x,z)||f==LOOP&&Math.abs(x)>11)continue;
            if((x==4||x==-4||z==6||z==-10)&&(x+z)%4==0)put(w,t,f,x,-1,z,SOUL);
        }
        for(int s:new int[]{-1,1})for(int z:new int[]{-10,9}){
            if(f==LOOP)continue;
            put(w,t,f,s*(r-3),2,z,BRONZE);
            put(w,t,f,s*(r-3),3,z,BRONZE);
            prop(w,p(t,f,s*(r-4),2,z),13);
        }
        if(f<BOSS) stair(w,t,f);
        if(f==ARCHIVE){
            for(int x=-2;x<=2;x++)for(int z=-23;z<-r;z++)
                put(w,t,f,x,-1,z,Math.abs(x)==2?BRONZE:DARK);
            for(int side:new int[]{-1,1}){
                for(int y=0;y<=5;y++)put(w,t,f,side*3,y,-r-1,y%3==0?BRONZE:SLATE);
                prop(w,p(t,f,3*side,2,-r-2),13);
            }
            for(int x=-3;x<=3;x++)put(w,t,f,x,5,-r-1,BRONZE);
            inscription(w,t,f,4,0,-12,"tower","archive");
            prop(w,p(t,f,ARCHIVE_BUTTON,0),12);
            for(int[] ring:RINGS) {put(w,t,f,ring[0],0,ring[1],CHISEL);prop(w,p(t,f,ring,1),0);}
            for(int i=0;i<RELIEFS.length;i++){
                int x=RELIEFS[i][0],z=RELIEFS[i][1];
                for(int a=-1;a<=1;a++)for(int y=0;y<3;y++)put(w,t,f,x+a,y,z+1,y==2?BRONZE:SLATE);
                prop(w,p(t,f,x,1,z),i);
                inscription(w,t,f,x+1,0,z-1,"relief"+(i+1));
            }
        } else if(f==LENSES) {
            inscription(w,t,f,0,0,10,"lenses","shapes");
            for(int i=0;i<PRISMS.length;i++){
                int[] q=PRISMS[i];put(w,t,f,q[0],0,q[1],CHISEL);
                prop(w,p(t,f,q,1),4);
            }
            for(int i=0;i<SOURCES.length;i++) {
                int[] source=SOURCES[i], receive=RECEIVERS[i];
                prop(w,p(t,f,source,1),i==0?0:1);
                prop(w,p(t,f,receive,1),i==0?0:1);
                put(w,t,f,source[0],0,source[1],BRONZE);
                put(w,t,f,receive[0],0,receive[1],CHISEL);
            }
        } else if(f==LOOP) {
            if(t.vestibule())SpireVestibule.build(w,t);else loop(w,t);
        } else if(f==BRIDGE){
            for(int[] q:WINCHES){
                prop(w,p(t,f,q,0),8);
                put(w,t,f,q[0],0,q[1]+1,BRONZE);
                for(int h=1;h<=4;h++)put(w,t,f,q[0],h,q[1]+1,h==4?RIVET:SLATE);
            }
            for(int side:new int[]{-1,1})for(int z=-5;z<=3;z++)for(int h=0;h<4;h++)put(w,t,f,side*13,h,z,h==3?BRONZE:SLATE);
            // Real eight-block-long pit with solid landing and two open south exits, never a teleport.
            for(int x=-12;x<=12;x++)for(int z=-5;z<=3;z++){
                put(w,t,f,x,-3,z,Math.abs(x)==11?SOUL:DARK);
                put(w,t,f,x,-2,z,AIR);put(w,t,f,x,-1,z,AIR);
            }
            for(int x:new int[]{-11,-10,10,11}){
                put(w,t,f,x,-2,3,Blocks.STONE_BRICK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,t.facing));
                put(w,t,f,x,-1,4,Blocks.STONE_BRICK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,t.facing));
            }
            inscription(w,t,f,0,0,11,"bridge","weights");
            prop(w,p(t,f,BRIDGE_CONFIRM,0),13);
            rescueGate(w,t,false);
        } else if(f==ECHO){
            BlockPos center=center(t,f);
            prop(w,center.add(0,0,9),9);
            prop(w,center.add(-8,0,-6),10);prop(w,center.add(8,0,-6),10);
            for(int z=-2;z>=-6;z--)set(w,center.add(-8,-1,z),SOUL);
            set(w,center.add(-8,-1,-2),BRONZE);
            inscription(w,t,f,1,0,10,"echo","echo_start");
        } else if(f==WAVES){
            BlockPos center=center(t,f);
            prop(w,center.add(0,0,9),13);
            inscription(w,t,f,1,0,10,"wards","signal");
        } else {
            // Alternating bronze ribs frame the safe path to the breakaway roof.
            for(int s:new int[]{-1,1}) for(int z:new int[]{-13,-5,6,13}) {
                int x=s*15;
                for(int y=0;y<=14;y++)put(w,t,f,x,y,z,y%4==0?BRONZE:DARK);
                prop(w,p(t,f,x-s,4,z),13);
                prop(w,p(t,f,x-s,10,z),13);
            }
            for(int x=-14;x<=14;x++)for(int z:new int[]{-13,13})put(w,t,f,x,15,z,BRONZE);
            inscription(w,t,f,-1,0,-14,"crown","breakaway");
        }
    }

    static int stairX(int from){return (from%2==0?1:-1)*14;}
    private static void stair(WorldServer w,NecromancerTower.Tower t,int f){
        int x=stairX(f), gap=HEIGHT[f+1]-HEIGHT[f], end=13-gap;
        for(int z=end;z<=13;z++){
            int i=13-z;
            // Each tread climbs inward toward local -Z; three-block width admits side-by-side players.
            for(int dx=-1;dx<=1;dx++){
                for(int h=0;h<Math.max(0,i-1);h++)put(w,t,f,x+dx,h,z,DARK);
                if(i>0)put(w,t,f,x+dx,i-1,z,Blocks.STONE_BRICK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,t.facing.getOpposite()));
                for(int h=i;h<=i+2;h++)put(w,t,f,x+dx,h,z,AIR);
                if(i+3<gap)put(w,t,f,x+dx,i+3,z,BRONZE);
            }
            for(int dx:new int[]{-2,2})for(int h=0;h<i+3;h++)put(w,t,f,x+dx,h,z,h==i+2?BRONZE:DARK);
        }
        for(int dx=-2;dx<=2;dx++)for(int h=0;h<gap;h++)put(w,t,f,x+dx,h,end-1,DARK);
        // Keep the summit separate from the lower chute, even when the upper room is wider.
        for(int d=-2;d<=2;d++)put(w,t,f,x+d,gap-1,end-1,BRONZE);
        setStairGate(w,t,f,false);
    }

    static void setStairGate(WorldServer w,NecromancerTower.Tower t,int f,boolean open){
        int x=stairX(f);
        for(int dx=-1;dx<=1;dx++)for(int h=0;h<3;h++)put(w,t,f,x+dx,h,13,open?AIR:BARS);
        for(int dx=-2;dx<=2;dx++)put(w,t,f,x+dx,3,13,BRONZE);
    }

    private static void loop(WorldServer w,NecromancerTower.Tower t){
        int f=LOOP;
        for(int x=-12;x<=12;x++)for(int z=-12;z<=5;z++){
            boolean outer=(Math.abs(x)==12||z==-12||z==5&&Math.abs(x)>=7);
            boolean inner=(Math.abs(x)==7&&z>=-6 || z==-6&&Math.abs(x)<=7 || z==5&&Math.abs(x)<=7);
            if(!outer&&!inner)continue;
            boolean doorway=(x==7&&z>=1&&z<=3)||(x==-7&&z>=-3&&z<=-1)||(z==5&&Math.abs(x)<=2);
            for(int h=0;h<9;h++)if(!doorway||h>=3)put(w,t,f,x,h,z,h==3||h==8?BRONZE:(h==1&&(x+z)%4==0?SOUL:material(x,h,z)));
        }
        for(int x:new int[]{-9,9})for(int z=-10;z<=3;z++)put(w,t,f,x,-1,z,(z%3==0)?SOUL:RIVET);
        for(int x=-9;x<=9;x++)put(w,t,f,x,-1,-9,x%3==0?SOUL:RIVET);
        for(int[] q:new int[][]{{0,3},{9,-3},{9,-10},{-9,-10},{-9,0},{0,-3}}) {
            put(w,t,f,q[0],4,q[1],BRONZE);
            prop(w,p(t,f,q[0],3,q[1]),13);
        }
        prop(w,p(t,f,LOOP_MARK,0),12);
        inscription(w,t,f,-1,0,2,"loop","mark");
        inscription(w,t,f,5,0,1,"follow");
        inscription(w,t,f,-6,0,-2,"return");
        loopGate(w,t,false);
    }

    static void loopGate(WorldServer w,NecromancerTower.Tower t,boolean open){
        if(t.vestibule()){SpireVestibule.gate(w,t,open);return;}
        for(int z:new int[]{-6,-12})for(int x=-1;x<=1;x++)for(int h=0;h<3;h++)put(w,t,LOOP,x,h,z,open?AIR:BARS);
    }

    static void rescueGate(WorldServer w,NecromancerTower.Tower t,boolean open){
        for(int x=-1;x<=1;x++)for(int h=0;h<3;h++)put(w,t,BRIDGE,x,h,-6,open?AIR:BARS);
        for(int x=-4;x<=4;x++)if(Math.abs(x)>1)for(int h=0;h<4;h++)put(w,t,BRIDGE,x,h,-6,h==3?BRONZE:DARK);
    }
}
