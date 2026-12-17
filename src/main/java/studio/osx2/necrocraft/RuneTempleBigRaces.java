package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** Distinct silhouettes; the Blood and Phoenix challenges keep a direct, NPC-traversable center aisle. */
final class RuneTempleBigRaces {
    private static final int AXIS=31;
    private static final int[] BACK={47,32,17,2}, FRONT={60,44,29,14};
    private static final int[] FLOOR={0,1,2,3};
    private RuneTempleBigRaces(){}

    static RuneTempleBigBuilder plan(int meta){
        if(meta==4)return blood();
        if(meta==12)return phoenix();
        throw new IllegalArgumentException("Not a race temple: "+meta);
    }
    private static void course(RuneTempleBigBuilder b,int[] width,int[] roof,Block floor,Block wall,Block trim,Block lamp){
        for(int r=0;r<4;r++){
            int f=FLOOR[r],z=(BACK[r]+FRONT[r])/2,x0=AXIS-width[r],x1=AXIS+width[r];
            b.room(r,x0,BACK[r],x1,FRONT[r],f,roof[r],floor,wall,trim,lamp);
            // First in the X/Z/Y ordering used by both server and QA: down the direct NPC lane.
            b.controls[r][0]=new BlockPos(AXIS,f+1,z);
            b.controls[r][1]=new BlockPos(AXIS+5,f+1,z);
            b.controls[r][2]=new BlockPos(AXIS+9,f+1,z);
            b.spawns[r][0]=new BlockPos(AXIS-2,f+1,z+3);
            b.spawns[r][1]=new BlockPos(AXIS+2,f+1,z+3);
            b.spawns[r][2]=new BlockPos(AXIS+3,f+1,z-3);
            for(int a=-2;a<=2;a++)for(int k=BACK[r]+1;k<FRONT[r];k++){
                if(a==0||Math.abs(a)==2&&k%4==0)b.put(AXIS+a,f,k,a==0?trim:lamp);
            }
            for(BlockPos p:b.controls[r]){
                int x=p.getX(),y=p.getY(),k=p.getZ();
                b.put(x,y-1,k,lamp);
                b.clear(x,y,k,x,y+2,k);
            }
            for(BlockPos p:b.spawns[r]){
                int x=p.getX(),y=p.getY(),k=p.getZ();
                b.clear(x,y,k,x,y+2,k);
            }
        }
        for(int r=0;r<3;r++)b.connect(r,r+1,wall,trim,lamp);
        b.entrance(wall,trim,lamp);
        b.altar=new BlockPos(AXIS,FLOOR[3]+1,BACK[3]+3);
        b.clear(AXIS,FLOOR[3]+1,BACK[3]+3,AXIS,FLOOR[3]+3,BACK[3]+3);
    }

    private static RuneTempleBigBuilder blood(){
        Block dark=Blocks.NETHER_BRICK, red=Blocks.RED_NETHER_BRICK, basal=Blocks.STONEBRICK;
        Block lamp=LairDecor.RED_TORCH, inlay=LairDecor.PLAGUE_LIGHT;
        RuneTempleBigBuilder b=new RuneTempleBigBuilder(4,-1,34,false);
        // Curtain walls and eight projected stone buttresses: leave the axial entrances clear.
        for(int y=0;y<=9;y++){
            b.ring(7,1,55,61,y,y==0||y==7?basal:dark);
            if(y>=1&&y<=6)b.clear(AXIS-4,y,61,AXIS+4,y,61);
        }
        for(int i=8;i<55;i+=4){
            if(Math.abs(i-AXIS)>5)b.box(i,10,61,i+1,11,61,red);
            b.box(i,10,1,i+1,11,1,red);
        }
        for(int z=4;z<=58;z+=4)for(int x:new int[]{7,55})b.box(x,10,z,x,11,z+1,red);
        for(int x:new int[]{9,53})for(int z:new int[]{5,25,42,57})bastion(b,x,z,13+(z==5?6:z==57?3:0),dark,red,basal,inlay);
        course(b,new int[]{15,21,17,21},new int[]{10,11,13,18},basal,dark,red,inlay);
        // Open parade yard with independent flanking arcades, not intrusive into the race aisle.
        b.clear(12,11,33,50,11,43);
        for(int x:new int[]{13,49})for(int k:new int[]{34,38,42}){
            b.box(x-1,2,k-1,x+1,2,k+1,red);
            b.box(x,3,k,x,7,k,basal);
            b.put(x,7,k,lamp);
        }
        for(int x:new int[]{13,49})b.box(x,8,33,x,8,43,red);
        // Bastion slits and wing alcoves give the rooms Fort-specific silhouettes.
        for(int r:new int[]{0,2,3}){
            int z=(BACK[r]+FRONT[r])/2,f=FLOOR[r];
            int offset=r==0?11:r==2?13:16;
            for(int sign:new int[]{-1,1}){
                int x=AXIS+sign*offset;
                b.box(x-1,f+1,z-3,x+1,f+1,z+3,basal);
                for(int dz:new int[]{-3,3}){
                    b.box(x,f+2,z+dz,x,f+6,z+dz,dark);
                    b.put(x,f+5,z+dz,inlay);
                }
                b.box(x,f+6,z-3,x,f+6,z+3,red);
                b.put(x,f+2,z,lamp);
            }
        }
        // Heavy gate and rune lintel.
        for(int x:new int[]{AXIS-5,AXIS+5}){
            b.box(x-1,0,60,x+1,9,62,basal);
            b.box(x,2,63,x,7,63,red);
            b.put(x,5,63,inlay);
        }
        b.box(AXIS-6,7,60,AXIS+6,8,62,red);
        b.box(AXIS-4,6,61,AXIS+4,6,61,dark);
        for(int x=AXIS-3;x<=AXIS+3;x++)b.put(x,7,63,Math.abs(x-AXIS)<=1?inlay:red);
        // Tall north keep, tiered crown and central seal visible from the courtyard.
        b.box(18,18,4,44,21,14,dark);
        b.box(21,22,5,41,24,13,red);
        b.box(25,25,6,37,27,12,dark);
        b.box(28,28,7,34,30,11,red);
        b.put(31,31,9,inlay);
        for(int dx=-5;dx<=5;dx++){
            int y=23-Math.abs(dx)/2;
            b.put(AXIS+dx,y,14,Math.abs(dx)<4?inlay:red);
        }
        return b;
    }

    private static void bastion(RuneTempleBigBuilder b,int x,int z,int h,Block dark,Block red,Block base,Block lamp){
        b.box(x-4,0,z-4,x+4,2,z+4,base);
        b.box(x-3,3,z-3,x+3,h,z+3,dark);
        b.box(x-4,h,z-4,x+4,h+1,z+4,red);
        for(int dz=-4;dz<=4;dz+=4)for(int dx=-4;dx<=4;dx+=4)
            if(dx!=0||dz!=0)b.box(x+dx,h+2,z+dz,x+dx,h+3,z+dz,dark);
        for(int face:new int[]{-1,1}){
            b.put(x,h-4,z+face*4,lamp);
            b.put(x+face*4,h-4,z,lamp);
        }
    }

    private static RuneTempleBigBuilder phoenix(){
        Block sand=Blocks.SANDSTONE, copper=Blocks.RED_SANDSTONE, sun=Blocks.YELLOW_GLAZED_TERRACOTTA;
        Block lamp=LairDecor.PLAGUE_LIGHT;
        RuneTempleBigBuilder b=new RuneTempleBigBuilder(12,-1,35,false);
        // The closed sandstone envelope is laid first so rooms and the 5-wide connections excavate it.
        // Each tier has a broad, walkable setback and an ochre edge; full cuboids make the silhouette coherent.
        b.box(3,0,1,59,0,62,copper);
        for(int t=0;t<9;t++){
            int inset=3*t,lo=1+inset,hi=62-inset,x0=4+inset,x1=58-inset,y=1+3*t;
            b.box(x0,y,lo,x1,y+2,hi,sand);
            b.ring(x0,lo,x1,hi,y+2,copper);
        }
        b.box(29,28,28,33,29,36,copper);
        b.box(30,30,30,32,31,34,sun);
        b.put(31,32,32,lamp);
        course(b,new int[]{14,19,16,15},new int[]{8,11,13,12},sand,sand,copper,lamp);
        // Interior sandstone ribs and canted sun tiles stay well off all controls and the running line.
        for(int r=0;r<4;r++){
            int z=(BACK[r]+FRONT[r])/2,f=FLOOR[r],offset=r==1?15:r==0?11:12;
            for(int sign:new int[]{-1,1}){
                int x=AXIS+sign*offset;
                for(int dz:new int[]{-4,4}){
                    b.box(x-1,f+1,z+dz-1,x+1,f+1,z+dz+1,copper);
                    b.box(x,f+2,z+dz,x,f+4,z+dz,sand);
                    b.put(x,f+5,z+dz,lamp);
                    b.put(x-sign,f+4,z+dz,sun);
                }
                b.box(x,f+6,z-4,x,f+6,z+4,copper);
                b.put(x,f+6,z,lamp);
            }
        }
        // One broad sunken portal. Clear only the five-wide lane; no interference with the rooms.
        b.clear(AXIS-2,1,61,AXIS+2,5,63);
        for(int dx:new int[]{-7,-4,4,7}){
            b.box(AXIS+dx-1,0,60,AXIS+dx+1,1,63,copper);
            b.box(AXIS+dx,2,62,AXIS+dx,5,62,sand);
            b.put(AXIS+dx,5,63,lamp);
        }
        b.box(AXIS-6,6,59,AXIS+6,6,62,copper);
        b.box(AXIS-3,7,58,AXIS+3,7,60,sun);
        // Phoenix relief tiles at the front edges of the diagonal terraces, not floating in air.
        for(int t=2;t<=7;t++){
            int z=62-3*t,y=3+3*t;
            for(int sign:new int[]{-1,1}){
                int span=Math.min(20-2*t,3+t);
                for(int i=1;i<=span;i++){
                    int x=AXIS+i*sign;
                    b.put(x,y,z,(i==span||i==1)?lamp:sun);
                    if(i>2&&i%2==0)b.put(x,y-1,z,copper);
                }
            }
        }
        for(int t=0;t<=3;t++){
            int z=61-3*t,y=3+3*t;
            for(int sign:new int[]{-1,1})b.put(AXIS+sign*(16-t*2),y,z,lamp);
        }
        return b;
    }
}
