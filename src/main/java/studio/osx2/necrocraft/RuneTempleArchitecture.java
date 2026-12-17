package studio.osx2.necrocraft;

import java.util.ArrayDeque;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** Local architecture. The runtime alone owns gates, seals, encounters and the altar. */
final class RuneTempleArchitecture {
    private static final Plan[] PLANS = new Plan[16], BIG = new Plan[16];
    private RuneTempleArchitecture() {}

    static synchronized Plan get(int meta) {
        if (meta < 0 || meta >= PLANS.length) return null;
        if (PLANS[meta] == null && (meta >= 4 && meta <= 9 || meta == 12 || meta == 15))
            PLANS[meta] = new Plan(meta);
        return PLANS[meta];
    }

    static boolean supported(int meta) {
        return (meta>=4&&meta<=9)||meta==12||meta==15;
    }

    static synchronized Plan get(int meta,int layout) {
        if(layout==1)return get(meta);
        if(layout!=2||!supported(meta))return null;
        if(BIG[meta]==null) {
            RuneTempleBigBuilder b;
            if(meta==4||meta==12)b=RuneTempleBigRaces.plan(meta);
            else if(meta==5||meta==7)b=RuneTempleBigWaterice.plan(meta);
            else if(meta==6||meta==9)b=RuneTempleBigMountainwood.plan(meta);
            else b=RuneTempleBigForgearchive.plan(meta);
            BIG[meta]=b.finish();
        }
        return BIG[meta];
    }

    static final class Rect {
        final int x0,z0,x1,z1,floor,ceil;
        Rect(int x0,int z0,int x1,int z1,int floor,int ceil) {
            this.x0=x0; this.z0=z0; this.x1=x1; this.z1=z1; this.floor=floor; this.ceil=ceil;
        }
        int x() { return (x0+x1)/2; }
        int z() { return (z0+z1)/2; }
    }

    static final class Plan {
        final int meta,minY,maxY,span;
        final boolean buried;
        final BlockPos entry,altar;
        final Rect[] rooms;
        final BlockPos[][] controls=new BlockPos[4][3],spawns=new BlockPos[4][3];
        private final IBlockState[][][] voxels;
        private final Block stone,trim,panel,light;
        private final IBlockState air=Blocks.AIR.getDefaultState();

        private Plan(int meta) {
            this.meta=meta;this.span=32;
            this.buried=meta==15;
            int floor=buried?-4:0;
            minY=floor-1;
            maxY=meta==12?20:meta==6?18:meta==4?15:meta==9?14:meta==15?9:13;
            voxels=new IBlockState[maxY-minY+1][32][32];
            switch (meta) {
                case 4:
                    stone=Blocks.NETHER_BRICK; trim=Blocks.RED_NETHER_BRICK; panel=Blocks.STONEBRICK; light=LairDecor.RED_TORCH;
                    rooms=layout(floor,new int[]{5,7,6,9},0,0);
                    break;
                case 5:
                    stone=Blocks.PRISMARINE; trim=Blocks.QUARTZ_BLOCK; panel=Blocks.CLAY; light=LairDecor.PLAGUE_LIGHT;
                    rooms=layout(floor,new int[]{7,5,8,6},1,1);
                    break;
                case 6:
                    stone=Blocks.STONEBRICK; trim=Blocks.QUARTZ_BLOCK; panel=Blocks.HARDENED_CLAY; light=LairDecor.NECRO_CRYSTAL;
                    rooms=layout(floor,new int[]{5,6,7,10},2,0);
                    break;
                case 7:
                    stone=Blocks.QUARTZ_BLOCK; trim=Blocks.PACKED_ICE; panel=Blocks.SNOW; light=LairDecor.LAMP;
                    rooms=layout(floor,new int[]{6,5,5,7},0,1);
                    break;
                case 8:
                    stone=Blocks.RED_SANDSTONE; trim=Blocks.NETHER_BRICK; panel=Blocks.HARDENED_CLAY; light=LairDecor.NECRO_BRAZIER;
                    rooms=layout(floor,new int[]{5,8,6,8},2,1);
                    break;
                case 9:
                    stone=LairDecor.PLAGUE_MOSS; trim=Blocks.LOG; panel=Blocks.PLANKS; light=LairDecor.PLAGUE_LAMP;
                    rooms=layout(floor,new int[]{7,8,6,10},1,0);
                    break;
                case 12:
                    stone=Blocks.SANDSTONE; trim=Blocks.RED_SANDSTONE; panel=Blocks.YELLOW_GLAZED_TERRACOTTA; light=LairDecor.NECRO_CHANDELIER;
                    rooms=layout(floor,new int[]{5,5,5,6},0,0);
                    break;
                default:
                    stone=LairDecor.PLAGUE_BRICK; trim=Blocks.STONEBRICK; panel=Blocks.BOOKSHELF; light=LairDecor.NECRO_CHANDELIER;
                    rooms=layout(floor,new int[]{5,5,5,5},1,1);
            }

            for (int i=0;i<rooms.length;i++) shell(rooms[i],i);
            if (meta==12) pyramid();
            for (int i=0;i<rooms.length-1;i++) link(rooms[i],rooms[i+1]);
            entry=new BlockPos(rooms[0].x(),1,30);
            approach(rooms[0]);
            Rect last=rooms[3];
            altar=new BlockPos(last.x(),floor+1,last.z());
            put(altar.getX(),floor,altar.getZ(),trim);
            clear(altar.getX(),altar.getZ(),floor+1,floor+3);
        }

        Plan(RuneTempleBigBuilder b){
            meta=b.meta; minY=b.minY; maxY=b.maxY; span=RuneTempleBigBuilder.SPAN;
            buried=b.buried; rooms=b.rooms.clone(); entry=b.entry; altar=b.altar;
            stone=null; trim=null; panel=null; light=null;
            voxels=b.cells;
            for(int i=0;i<rooms.length;i++){
                if(rooms[i]==null)throw new IllegalStateException("Missing room "+meta+":"+i);
                controls[i]=b.controls[i].clone();
                spawns[i]=b.spawns[i].clone();
            }
            if(entry==null||altar==null)throw new IllegalStateException("Missing entrance or altar "+meta);
        }

        /** All useful room rectangles have no internal walls and at least ten feet of width. */
        private static Rect[] layout(int floor,int[] height,int scheme,int shape) {
            int l=shape==0?2:3,r=shape==0?29:28,n=shape==0?3:2,s=shape==0?26:25;
            int[][] positions={{l,17,13,s},{l,n,13,12},{18,n,r,12},{18,17,r,s}};
            int[][] paths={{0,1,2,3},{3,2,1,0},{0,3,2,1}};
            Rect[] result=new Rect[4];
            for (int i=0;i<4;i++) {
                int[] p=positions[paths[scheme][i]];
                result[i]=new Rect(p[0],p[1],p[2],p[3],floor,floor+height[i]);
            }
            return result;
        }

        IBlockState blockAt(int x,int y,int z) {
            return x<0||x>=span||z<0||z>=span||y<minY||y>maxY?null:voxels[y-minY][x][z];
        }
        private void state(int x,int y,int z,IBlockState block) {
            if (x<0||x>31||z<0||z>31||y<minY||y>maxY)
                throw new IllegalArgumentException("Temple "+meta+" outside bounds: "+x+","+y+","+z);
            voxels[y-minY][x][z]=block;
        }
        private void put(int x,int y,int z,Block b) { state(x,y,z,b.getDefaultState()); }
        private void clear(int x,int z,int from,int to) { for(int y=from;y<=to;y++) state(x,y,z,air); }
        private void box(int x0,int y0,int z0,int x1,int y1,int z1,Block b) {
            for(int y=y0;y<=y1;y++) for(int x=x0;x<=x1;x++) for(int z=z0;z<=z1;z++) put(x,y,z,b);
        }
        private void shell(Rect r,int i) {
            for(int x=r.x0-1;x<=r.x1+1;x++) for(int z=r.z0-1;z<=r.z1+1;z++) {
                boolean wall=x<r.x0||x>r.x1||z<r.z0||z>r.z1;
                put(x,r.floor-1,z,stone);
                put(x,r.floor,z,wall||floorPattern(r,x,z)?trim:stone);
                for(int y=r.floor+1;y<r.ceil;y++) {
                    if (wall) put(x,y,z,wallPattern(r,x,y,z)?panel:stone);
                    else state(x,y,z,air);
                }
                put(x,r.ceil,z,wall?trim:stone);
            }
            // Set flush lightstones over work areas: no obstacle, no particle dependence.
            for (int dx:new int[]{-3,2}) for(int dz:new int[]{-3,2}) {
                put(r.x()+dx,r.floor,r.z()+dz,LairDecor.PLAGUE_LIGHT);
                put(r.x()+dx,r.ceil,r.z()+dz,LairDecor.PLAGUE_LIGHT);
            }
            if (r.ceil-r.floor>=5) put(r.x(),r.ceil-1,r.z(),light);
            // Three separate stations on flush inlays: one circular, one bar and one checker.
            int[][] local={{r.x0+2,r.z0+2},{r.x1-2,r.z0+2},{r.x1-2,r.z1-2}};
            if ((i+meta)%2==0) local[2][0]=r.x0+2;
            for (int k=0;k<3;k++) {
                int x=local[k][0],z=local[k][1];
                controls[i][k]=new BlockPos(x,r.floor+1,z);
                for(int a=-1;a<=1;a++) for(int b=-1;b<=1;b++) {
                    boolean inlay=k==0?Math.abs(a)+Math.abs(b)<=1:k==1?a==0:(a+b)%2==0;
                    if(inlay) put(x+a,r.floor,z+b,k==1?trim:panel);
                }
                put(x,r.floor,z,k==0?trim:k==1?panel:LairDecor.PLAGUE_LIGHT);
                clear(x,z,r.floor+1,r.floor+3);
            }
            spawns[i][0]=new BlockPos(r.x()-2,r.floor+1,r.z()+1);
            spawns[i][1]=new BlockPos(r.x()+2,r.floor+1,r.z()+1);
            spawns[i][2]=new BlockPos(r.x(),r.floor+1,r.z()-2);
            if (meta!=12) exterior(r,i);
        }

        private boolean floorPattern(Rect r,int x,int z) {
            switch(meta) {
                case 4: return x==r.x()||z==r.z();
                case 5: return Math.abs(x-r.x())==3 || Math.abs(z-r.z())==3;
                case 6: return Math.abs(x-r.x())+Math.abs(z-r.z())==4;
                case 7: return (x+z)%5==0;
                case 8: return x==r.x()-1||x==r.x()+1;
                case 9: return Math.abs(x-r.x())==Math.abs(z-r.z());
                case 12:return Math.max(Math.abs(x-r.x()),Math.abs(z-r.z()))==3;
                default:return (z-r.z0)%3==0;
            }
        }

        private boolean wallPattern(Rect r,int x,int y,int z) {
            int dx=x-r.x(),dz=z-r.z(),h=y-r.floor;
            switch(meta) {
                case 4: return h==2 || (h>3 && (x+z)%3==0);
                case 5: return h==1 || h==3 && (dx==0||dz==0);
                case 6: return h>2 && (Math.abs(dx)<=1||Math.abs(dz)<=1);
                case 7: return h==3 || h==4;
                case 8: return h==2&&(x+z)%2==0;
                case 9: return h==2||(x-z)%5==0;
                case 12:return h==4&&(x+z)%2==0;
                default:return h<=3 && (x+z)%4!=0;
            }
        }

        private void exterior(Rect r,int i) {
            int roof=r.ceil;
            switch(meta) {
                case 4: // Four keep-towers with battlement silhouettes.
                    for(int x=r.x0-1;x<=r.x1+1;x+=2) {
                        put(x,roof+1,r.z0-1,trim); put(x,roof+1,r.z1+1,trim);
                    }
                    for(int z=r.z0+1;z<r.z1;z+=2) {
                        put(r.x0-1,roof+1,z,trim); put(r.x1+1,roof+1,z,trim);
                    }
                    for(int x:new int[]{r.x0,r.x1}) for(int z:new int[]{r.z0,r.z1})
                        box(x,roof+1,z,x,roof+3,z,stone);
                    break;
                case 5: // Open, glass-capped cistern wells and terraced sluice roofs.
                    for(int j=0;j<3;j++) {
                        int y=roof+1+j, x0=r.x0+j+1,x1=r.x1-j-1,z0=r.z0+j+1,z1=r.z1-j-1;
                        ring(x0,z0,x1,z1,y,j==2?trim:stone);
                    }
                    box(r.x()-1,roof+1,r.z()-1,r.x()+1,roof+1,r.z()+1,Blocks.GLASS);
                    break;
                case 6: // Observatory: receding octagonal dome plus sight mast to the north.
                    for(int j=0;j<5;j++) {
                        int radius=5-j;
                        for(int x=-radius;x<=radius;x++) for(int z=-radius;z<=radius;z++)
                            if(Math.abs(x)+Math.abs(z)<=radius+2) put(r.x()+x,roof+j+1,r.z()+z,j==4?Blocks.GLASS:trim);
                    }
                    box(r.x(),roof+5,r.z(),r.x(),roof+7,r.z(),stone);
                    put(r.x(),roof+8,r.z(),LairDecor.PLAGUE_LIGHT);
                    break;
                case 7: // Glacial shelter: low angular snow roof, long ridges and ice buttresses.
                    for(int x=r.x0-1;x<=r.x1+1;x++) {
                        int h=1+Math.max(0,4-Math.abs(x-r.x()));
                        box(x,roof+1,r.z0-1,x,roof+h,r.z1+1,h>=4?panel:trim);
                    }
                    for(int z=r.z0;z<=r.z1;z+=3) {
                        box(r.x0-2,r.floor,z,r.x0-2,roof-1,z,trim);
                        box(r.x1+2,r.floor,z,r.x1+2,roof-1,z,trim);
                    }
                    break;
                case 8: // Kilns with square chimney stacks; no real fire/lava.
                    for(int x:new int[]{r.x0+2,r.x1-2})
                        for(int y=roof+1;y<=roof+4;y++) ring(x-1,r.z()-1,x+1,r.z()+1,y,trim);
                    put(r.x0+2,roof+2,r.z(),LairDecor.PLAGUE_LIGHT);
                    put(r.x1-2,roof+2,r.z(),LairDecor.PLAGUE_LIGHT);
                    break;
                case 9: // Four branching trees holding irregular boughs over the temple roof.
                    for(int x:new int[]{r.x0+1,r.x1-1}) {
                        int z=i%2==0?r.z()-2:r.z()+2;
                        box(x,roof+1,z,x,roof+4,z,trim);
                        for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++)
                            if(Math.abs(dx)+Math.abs(dz)<=3)
                                put(x+dx,roof+3,z+dz,stone);
                    }
                    break;
                default: // Archive stays buried; only the southern stairhouse appears at grade.
                    break;
            }
        }

        private void ring(int x0,int z0,int x1,int z1,int y,Block b) {
            for(int x=x0;x<=x1;x++) { put(x,y,z0,b); put(x,y,z1,b); }
            for(int z=z0+1;z<z1;z++) { put(x0,y,z,b); put(x1,y,z,b); }
        }

        private void pyramid() {
            // Solid low outer skirt and distinct narrowing tiers: do not overwrite interior cells.
            box(1,0,2,1,6,27,stone);
            box(30,0,2,30,6,27,stone);
            box(2,0,2,29,6,2,stone);
            box(2,0,27,29,6,27,stone);
            for(int tier=0;tier<=12;tier++) {
                int x0=1+tier,z0=2+tier,x1=30-tier,z1=27-tier;
                box(x0,7+tier,z0,x1,7+tier,z1,tier%3==0?trim:stone);
            }
            ring(14,14,17,15,20,panel);
        }

        private void link(Rect a,Rect b) {
            if (a.z1<b.z0||b.z1<a.z0) {
                int lo=a.z1<b.z0?a.z1:b.z1, hi=a.z1<b.z0?b.z0:a.z0;
                int x=(a.x()+b.x())/2;
                for(int z=lo+1;z<hi;z++) tunnelSlice(x,z,a.floor,true,z==lo+2);
            } else {
                int lo=a.x1<b.x0?a.x1:b.x1,hi=a.x1<b.x0?b.x0:a.x0;
                int z=(a.z()+b.z())/2;
                for(int x=lo+1;x<hi;x++) tunnelSlice(x,z,a.floor,false,x==lo+2);
            }
        }

        private void approach(Rect first) {
            int x=first.x();
            for(int z=first.z1+1;z<=31;z++) {
                int f=buried?Math.max(first.floor,Math.min(0,z-30)):0;
                // Work from low to high; extra headroom above every rising riser.
                tunnelSlice(x,z,f,true,z%2==0);
                if (buried) clear(x,z,f+1,f+3);
            }
            for(int side:new int[]{-1,1}) {
                for(int y=1;y<=4;y++) put(x+side*2,y,29, y==2?LairDecor.PLAGUE_LIGHT:trim);
                put(x+side*2,0,30,trim);
                if (buried) {
                    put(x+side*3,1,29,panel); put(x+side*3,2,29,panel);
                }
            }
            for (int dx=-2;dx<=2;dx++) put(x+dx,4,29,dx==0?LairDecor.PLAGUE_LIGHT:trim);
            if (buried) for(int y=5;y<=8;y++) ring(x-(9-y),28,x+(9-y),30,y,y%2==0?trim:stone);
        }

        private void tunnelSlice(int x,int z,int f,boolean alongZ,boolean marked) {
            for(int d=-2;d<=2;d++) {
                int px=x+(alongZ?d:0), pz=z+(alongZ?0:d);
                put(px,f-1,pz,stone);
                put(px,f,pz,marked&&d==0?LairDecor.PLAGUE_LIGHT:trim);
                if(Math.abs(d)<2) clear(px,pz,f+1,f+3);
                else for(int y=f+1;y<=f+3;y++) put(px,y,pz,stone);
                put(px,f+4,pz,marked&&d==0?LairDecor.PLAGUE_LIGHT:stone);
            }
        }

        /** Standalone geometry QA: feet, head and floor; never called by the game tick. */
        void check() {
            boolean[][][] seen=new boolean[maxY-minY+1][span][span];
            ArrayDeque<BlockPos> q=new ArrayDeque<>();
            if(!clearFeet(entry)) throw new IllegalStateException("entry "+meta+" "+entry);
            q.add(entry);
            seen[entry.getY()-minY][entry.getX()][entry.getZ()]=true;
            while(!q.isEmpty()) {
                BlockPos p=q.remove();
                for(int[] axis:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) for(int rise=-1;rise<=1;rise++) {
                    BlockPos n=p.add(axis[0],rise,axis[1]);
                    if(!clearFeet(n)||seen[n.getY()-minY][n.getX()][n.getZ()]) continue;
                    if(rise==1&&!empty(p.up(2))||rise==-1&&!empty(n.up(2))) continue;
                    seen[n.getY()-minY][n.getX()][n.getZ()]=true;
                    q.add(n);
                }
            }
            for(int i=0;i<4;i++) {
                Rect r=rooms[i];
                if(r.x1-r.x0<8||r.z1-r.z0<8) throw new IllegalStateException("room size "+meta);
                int count=0, total=(r.x1-r.x0+1)*(r.z1-r.z0+1);
                for(int x=r.x0;x<=r.x1;x++)for(int z=r.z0;z<=r.z1;z++)
                    if(seen[r.floor+1-minY][x][z])count++;
                if(span==32&&count!=total||span>32&&count*100<total*60)
                    throw new IllegalStateException("room walkability "+meta+":"+i+" "+count+"/"+total);
                for(BlockPos p:controls[i]) { require(seen,p); if(!empty(p.up(2))) throw new IllegalStateException("seal headroom "+p); }
                for(BlockPos p:spawns[i]) require(seen,p);
            }
            require(seen,altar);
        }
        private void require(boolean[][][] seen,BlockPos p) {
            if(!seen[p.getY()-minY][p.getX()][p.getZ()])
                throw new IllegalStateException("unreachable "+meta+" "+p);
        }
        private boolean empty(BlockPos p) { return blockAt(p.getX(),p.getY(),p.getZ())==air; }
        private boolean clearFeet(BlockPos p) {
            IBlockState below=blockAt(p.getX(),p.getY()-1,p.getZ());
            return below!=null&&below!=air&&empty(p)&&empty(p.up(1));
        }
    }
}
