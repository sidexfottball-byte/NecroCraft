package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** Shapes for layout 2 only. Coordinates are integral voxels; every entrance is reachable from the south. */
final class RuneTempleBigBuilder {
    static final int SPAN=64;
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();
    final int meta,minY,maxY;
    final boolean buried;
    final RuneTempleArchitecture.Rect[] rooms=new RuneTempleArchitecture.Rect[4];
    final BlockPos[][] controls=new BlockPos[4][3],spawns=new BlockPos[4][3];
    final IBlockState[][][] cells;
    BlockPos entry,altar;

    RuneTempleBigBuilder(int meta,int minY,int maxY,boolean buried){
        if(minY> -1||minY< -27||maxY>46||maxY<8)throw new IllegalArgumentException("Height bounds "+meta);
        this.meta=meta;this.minY=minY;this.maxY=maxY;this.buried=buried;
        cells=new IBlockState[maxY-minY+1][SPAN][SPAN];
    }
    void put(int x,int y,int z,Block block){put(x,y,z,block.getDefaultState());}
    void put(int x,int y,int z,IBlockState state){
        if(x<0||x>=SPAN||z<0||z>=SPAN||y<minY||y>maxY)
            throw new IllegalArgumentException("Temple "+meta+" outside 64-block bounds at "+x+","+y+","+z);
        cells[y-minY][x][z]=state;
    }
    void box(int x0,int y0,int z0,int x1,int y1,int z1,Block block){
        IBlockState state=block.getDefaultState();
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int y=y0;y<=y1;y++)put(x,y,z,state);
    }
    void clear(int x0,int y0,int z0,int x1,int y1,int z1){box(x0,y0,z0,x1,y1,z1,Blocks.AIR);}
    void ring(int x0,int z0,int x1,int z1,int y,Block block){
        for(int x=x0;x<=x1;x++){put(x,y,z0,block);put(x,y,z1,block);}
        for(int z=z0+1;z<z1;z++){put(x0,y,z,block);put(x1,y,z,block);}
    }

    void room(int i,int x0,int z0,int x1,int z1,int f,int c,Block ground,Block wall,Block trim,Block lamp){
        if(i<0||i>3||rooms[i]!=null||x1-x0<14||z1-z0<12||c-f<7)
            throw new IllegalArgumentException("Small/duplicate room "+meta+":"+i);
        RuneTempleArchitecture.Rect r=rooms[i]=new RuneTempleArchitecture.Rect(x0,z0,x1,z1,f,c);
        box(x0-1,f-1,z0-1,x1+1,f-1,z1+1,wall);
        box(x0-1,f,z0-1,x1+1,f,z1+1,ground);
        box(x0-1,c,z0-1,x1+1,c,z1+1,wall);
        ring(x0-1,z0-1,x1+1,z1+1,f,trim);
        for(int y=f+1;y<c;y++)ring(x0-1,z0-1,x1+1,z1+1,y,y==f+2||y==c-1?trim:wall);
        clear(x0,f+1,z0,x1,c-1,z1);
        for(int x=x0+2;x<=x1-2;x+=5)for(int z=z0+2;z<=z1-2;z+=5){
            // Guiding lights are always NecroCraft blocks, not flammable torches or glowing vanilla blocks.
            put(x,f,z,LairDecor.PLAGUE_LIGHT);put(x,c,z,LairDecor.PLAGUE_LIGHT);
        }
        for(int x:new int[]{r.x()-4,r.x()+4})for(int z:new int[]{r.z()-3,r.z()+3})put(x,c-1,z,lamp);
        if(c-f>=11){
            // High rooms have a luminous cornice to avoid a dark roof and its deep corners.
            for(int x=x0+1;x<=x1-1;x+=5){
                put(x,f+5,z0-1,LairDecor.PLAGUE_LIGHT);put(x,f+5,z1+1,LairDecor.PLAGUE_LIGHT);
            }
            for(int z=z0+1;z<=z1-1;z+=5){
                put(x0-1,f+5,z,LairDecor.PLAGUE_LIGHT);put(x1+1,f+5,z,LairDecor.PLAGUE_LIGHT);
            }
        }
        controls[i][0]=new BlockPos(r.x()-4,f+1,r.z()-3);
        controls[i][1]=new BlockPos(r.x()+3,f+1,r.z()-3);
        controls[i][2]=new BlockPos(r.x()+3,f+1,r.z()+3);
        for(BlockPos q:controls[i])put(q.getX(),f,q.getZ(),trim);
        spawns[i][0]=new BlockPos(r.x()-2,f+1,r.z()+2);
        spawns[i][1]=new BlockPos(r.x()+2,f+1,r.z()+1);
        spawns[i][2]=new BlockPos(r.x()+1,f+1,r.z()-2);
        if(i==3)altar=new BlockPos(r.x(),f+1,r.z());
    }
    private static int midpoint(int a,int b,int c,int d){
        int lo=Math.max(a,c),hi=Math.min(b,d);
        if(hi-lo<5)throw new IllegalArgumentException("Room connections require an unobstructed seven-block common axis");
        return (lo+hi)/2;
    }
    void connect(int i,int j,Block shell,Block floor,Block lamp){
        RuneTempleArchitecture.Rect a=rooms[i],b=rooms[j];
        if(a==null||b==null)throw new IllegalArgumentException("Rooms must exist first");
        if(a.z1<b.z0||b.z1<a.z0){
            RuneTempleArchitecture.Rect north=a.z1<b.z0?a:b,south=a.z1<b.z0?b:a;
            int x=midpoint(north.x0,north.x1,south.x0,south.x1);
            link(x,north.z1,south.z0,north.floor,south.floor,true,shell,floor,lamp);
        }else if(a.x1<b.x0||b.x1<a.x0){
            RuneTempleArchitecture.Rect west=a.x1<b.x0?a:b,east=a.x1<b.x0?b:a;
            int z=midpoint(west.z0,west.z1,east.z0,east.z1);
            link(z,west.x1,east.x0,west.floor,east.floor,false,shell,floor,lamp);
        }else throw new IllegalArgumentException("Intersecting rooms "+meta+":"+i+"-"+j);
    }
    private void link(int axis,int lo,int hi,int flo,int fhi,boolean alongZ,Block shell,Block floor,Block lamp){
        if(hi-lo<=2||Math.abs(fhi-flo)>hi-lo-2)
            throw new IllegalArgumentException("No walkable corridor grade in temple "+meta+": "+lo+".."+hi);
        for(int t=lo+1;t<hi;t++){
            int f=flo+(int)Math.round((fhi-flo)*(double)(t-lo)/(hi-lo));
            slice(axis,t,f,alongZ,shell,floor,lamp,(t-lo)%4==1);
        }
    }
    private void slice(int axis,int t,int floor,boolean alongZ,Block shell,Block paving,Block lamp,boolean marked){
        for(int d=-3;d<=3;d++){
            int x=alongZ?axis+d:t,z=alongZ?t:axis+d;
            put(x,floor-1,z,shell);
            put(x,floor,z,marked&&d==0?LairDecor.PLAGUE_LIGHT:paving);
            for(int dy=1;dy<=4;dy++){
                if(Math.abs(d)<=2)put(x,floor+dy,z,AIR);
                else put(x,floor+dy,z,marked&&dy==3?lamp:shell);
            }
            put(x,floor+5,z,marked&&d==0?LairDecor.PLAGUE_LIGHT:shell);
        }
    }
    void entrance(Block shell,Block paving,Block lamp){
        RuneTempleArchitecture.Rect first=rooms[0];
        if(first==null)throw new IllegalArgumentException("No first room "+meta);
        int x=first.x(),len=SPAN-2-first.z1;
        if(len<0||Math.abs(first.floor)>len)throw new IllegalArgumentException("No safe approach grade "+meta);
        for(int z=first.z1+1;z<SPAN;z++){
            // Return to outside floor at least two cells before meeting untouched terrain.
            double part=len==0?1:Math.min(1,(z-first.z1)/(double)len);
            int y=(int)Math.round(first.floor*(1-part));
            slice(x,z,y,true,shell,paving,lamp,z%3==1);
        }
        entry=new BlockPos(x,1,SPAN-1);
    }
    RuneTempleArchitecture.Plan finish(){return new RuneTempleArchitecture.Plan(this);}
}
