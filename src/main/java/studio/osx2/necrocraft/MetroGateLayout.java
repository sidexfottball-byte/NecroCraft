package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

/** Dedicated site layout only: callers must never send a legacy gate address here. */
final class MetroGateLayout {
    static int[][] rooms(){return new int[][] {{0,16,10},{18,56,17},{58,108,19}};}

    // Side, inner rail, first z, last z. The light pass uses the same roof positions as the builder.
    private static final int[][] CARS={
        {-1,8,24,36}, {-1,8,41,52}, {1,8,28,43},
        {-1,10,62,77}, {-1,10,88,102}, {1,10,71,87}
    };
    private MetroGateLayout(){}
    private static final class Paint {
        final World w;
        final int base;
        final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        Paint(World w,int id){this.w=w;base=id*GateRules.SPACING;}
        void at(int x,int y,int z,Block b){
            pos.setPos(base+x,y,z);
            w.setBlockState(pos,b.getDefaultState(),2);
        }
        void box(int a,int b,int c,int d,int e,int f,Block block){
            for(int x=a;x<=d;x++)for(int z=c;z<=f;z++)for(int y=b;y<=e;y++)at(x,y,z,block);
        }
        void mirror(int x,int y,int z,Block b){at(x,y,z,b);at(-x,y,z,b);}
        // Never set air or overwrite a chest, grille, rail or any non-original block on retrofit.
        void inset(int x,int y,int z,Block expected,Block lamp){
            pos.setPos(base+x,y,z);
            if(w.getBlockState(pos).getBlock()==expected && w.getTileEntity(pos)==null)
                at(x,y,z,lamp);
        }
        void pair(int x,int y,int z,Block expected,Block lamp){
            inset(x,y,z,expected,lamp);
            inset(-x,y,z,expected,lamp);
        }
    }

    static void build(World world,int id,int[][] rooms){build(world,id,rooms,false);}

    static void build(World world,int id,int[][] rooms,boolean works){
        Paint p=new Paint(world,id);
        for(int i=0;i<rooms.length;i++) shell(p,rooms[i],i);
        lobby(p);
        platform(p,18,56,17,7);
        platform(p,58,108,19,9);
        // The axles sit above the rails, not on the raised passenger platforms.
        for(int[] car:CARS){
            if(works && car[0]==1 && car[2]==28) passengerCar(p);
            else train(p,car[0],car[1],car[2],car[3]);
        }
        if(works) services(p);
        for(int i=0;i<rooms.length-1;i++){
            int z=rooms[i][1]+1;
            p.box(-3,65,z,3,70,z,Blocks.IRON_BARS);
            p.box(-4,71,z,4,71,z,MetroBlocks.RIB);
            p.box(-2,72,z,2,72,z,MetroBlocks.SIGN);
            p.mirror(4,69,z-1,MetroBlocks.AMBER);
        }
        illuminate(p);
    }

    /** Also runs for players who saved inside the old station and never crossed the portal again. */
    static void relightActive(WorldServer world,GateData data,GateData.Gate gate){
        if(!gate.built || !gate.metro || gate.metroLit || gate.rank!=0 || gate.private_()) return;
        illuminate(new Paint(world,gate.id));
        gate.metroLit=true;
        data.markDirty();
    }

    private static void illuminate(Paint p){
        // Forge 1.12 declines block-light propagation when any chunk within 16 blocks is missing.
        // Borrow the station and its one-chunk border for one pass, never force-load an instance.
        World w=p.w;
        List<Chunk> borrowed=new ArrayList<>();
        try {
            for(int cx=(p.base-20-16)>>4;cx<=(p.base+20+16)>>4;cx++){
                for(int cz=(-1-16)>>4;cz<=((109+16)>>4);cz++){
                    if(!w.isBlockLoaded(p.pos.setPos(cx<<4,64,cz<<4)))
                        borrowed.add(w.getChunkFromChunkCoords(cx,cz));
                }
            }

            // Amber threshold lights and blue wall lamps carry the light around both ticket booths.
            for(int z:new int[]{2,15}){
                p.inset(0,64,z,MetroBlocks.PLATFORM,MetroBlocks.AMBER);
                p.pair(6,64,z,MetroBlocks.PLATFORM,MetroBlocks.AMBER);
            }
            p.inset(0,65,9,MetroBlocks.PLATFORM,MetroBlocks.BLUE);
            for(int z:new int[]{3,9,14})p.pair(11,66,z,MetroBlocks.TILE,MetroBlocks.BLUE);
            aisle(p,18,56,17,7);
            aisle(p,58,108,19,9);
            // Shared interior/roof lights fit between the raised ribs of each carriage.
            for(int[] car:CARS)
                for(int z=car[2]+2;z<car[3];z+=3)
                    p.inset(car[0]*(car[1]+1),68,z,MetroBlocks.VENT,MetroBlocks.AMBER);

            // The Asp carries players above head height. Keep the upper walls and the vault readable too.
            for(int[] r:rooms()){
                for(int z=r[0]+2;z<=r[1];z+=8)p.pair(r[2],75,z,MetroBlocks.RIB,MetroBlocks.BLUE);
            }
            for(int z:new int[]{-1,17,57,109}){
                p.inset(0,76,z,MetroBlocks.CONCRETE,MetroBlocks.AMBER);
                for(int x=6;x<=(z==-1?10:z==17?17:19);x+=6)
                    p.pair(x,76,z,MetroBlocks.CONCRETE,MetroBlocks.BLUE);
            }

            // Sources may have a cached value but unlit neighbours in previously saved chunks.
            for(int y:new int[]{64,65,66,67,68,69,75,76,81})
                for(int x=p.base-20;x<=p.base+20;x++)for(int z=-1;z<=109;z++){
                    Block b=w.getBlockState(p.pos.setPos(x,y,z)).getBlock();
                    if(b!=MetroBlocks.AMBER && b!=MetroBlocks.BLUE)continue;
                    w.checkLightFor(EnumSkyBlock.BLOCK,p.pos);
                    for(EnumFacing side:EnumFacing.VALUES){
                        BlockPos next=p.pos.offset(side);
                        if(w.isAirBlock(next) && w.getLightFor(EnumSkyBlock.BLOCK,next)<14)
                            w.checkLightFor(EnumSkyBlock.BLOCK,next);
                    }
                }
            // Old chunks can contain isolated zero-light pockets behind the rafters, even when
            // the lamps and their direct neighbours are already correct. Recheck only those holes.
            for(int[] r:rooms())for(int x=p.base-r[2];x<=p.base+r[2];x++)
                for(int z=r[0];z<=r[1];z++)for(int y=65;y<=83;y++){
                    p.pos.setPos(x,y,z);
                    if(w.isAirBlock(p.pos) && w.getLightFor(EnumSkyBlock.BLOCK,p.pos)==0)
                        w.checkLightFor(EnumSkyBlock.BLOCK,p.pos);
                }
        } finally {
            if(w instanceof WorldServer){
                WorldServer server=(WorldServer)w;
                for(Chunk c:borrowed)if(!server.getPlayerChunkMap().contains(c.x,c.z))
                    server.getChunkProvider().queueUnload(c);
            }
        }
    }

    private static void aisle(Paint p,int start,int end,int half,int track){
        // Two recessed guide rows, lit transverse crossings at both ends, cool light behind the train.
        for(int z=start+2;z<=end-2;z+=7)p.pair(2,64,z,MetroBlocks.PLATFORM,MetroBlocks.AMBER);
        for(int z:new int[]{start,end}){
            p.inset(0,64,z,MetroBlocks.PLATFORM,MetroBlocks.BLUE);
            for(int x:new int[]{track-2,track+3,half-1})
                p.pair(x,64,z,MetroBlocks.PLATFORM,MetroBlocks.AMBER);
        }
        for(int z=start+3;z<=end-2;z+=6)p.pair(half+1,67,z,MetroBlocks.TILE,MetroBlocks.BLUE);
    }

    private static void shell(Paint p,int[] room,int phase){
        int start=room[0],end=room[1],half=room[2],wall=half+1;
        p.box(-wall,64,start-1,wall,64,end+1,MetroBlocks.PLATFORM);
        p.box(-wall,84,start-1,wall,84,end+1,MetroBlocks.CONCRETE);
        p.box(-wall,65,start,-wall,83,end,MetroBlocks.CONCRETE);
        p.box(wall,65,start,wall,83,end,MetroBlocks.CONCRETE);
        p.box(-wall,65,start-1,wall,83,start-1,MetroBlocks.CONCRETE);
        p.box(-wall,65,end+1,wall,83,end+1,MetroBlocks.CONCRETE);
        for(int z=start;z<=end;z++){
            for(int y=65;y<=69;y++) p.mirror(wall,y,z,y==69?MetroBlocks.RIB:MetroBlocks.TILE);
            p.mirror(wall-1,80,z,MetroBlocks.RIB);
            p.mirror(wall-2,82,z,MetroBlocks.RIB);
            if((z-start)%8!=2)continue;
            for(int y=70;y<=81;y++) p.mirror(wall-1,y,z,MetroBlocks.RIB);
            p.box(-half+1,82,z,half-1,83,z,MetroBlocks.RIB);
            for(int x=-half+2;x<=half-2;x+=4) p.at(x,81,z,phase==0?MetroBlocks.AMBER:MetroBlocks.BLUE);
            p.mirror(wall,67,z,MetroBlocks.WAY);
        }
    }

    private static void lobby(Paint p){
        // A broad, walkable footbridge steps back down onto the platform approach.
        p.box(-3,65,6,3,65,6,MetroBlocks.STEP);
        p.box(-3,65,7,3,65,11,MetroBlocks.PLATFORM);
        p.box(-3,65,12,3,65,12,MetroBlocks.STEP);
        p.mirror(3,65,7,MetroBlocks.AMBER);
        p.mirror(3,65,11,MetroBlocks.AMBER);
        // Raised ticket booths and shallow stepped access, off the navigation corridor.
        for(int sign:new int[]{-1,1}){
            for(int z=3;z<=5;z++) for(int x=5;x<=8;x++)
                p.at(sign*x,64,z,MetroBlocks.TILE);
            for(int z=7;z<=13;z++) for(int x=6;x<=9;x++){
                p.at(sign*x,65,z,MetroBlocks.PLATFORM);
                if(z>=8&&z<=12)p.at(sign*x,66,z,MetroBlocks.PLATFORM);
            }
            p.at(sign*8,67,9,MetroBlocks.CAB);p.at(sign*8,67,10,MetroBlocks.WINDOW);
            p.at(sign*8,67,11,MetroBlocks.CAB);
            p.at(sign*8,68,9,MetroBlocks.RIB);p.at(sign*8,68,10,MetroBlocks.AMBER);
            p.at(sign*8,68,11,MetroBlocks.RIB);
            p.at(sign*6,67,11,MetroBlocks.SIGN);
            p.at(sign*5,64,7,MetroBlocks.EDGE);
            p.at(sign*5,64,13,MetroBlocks.EDGE);
        }
        p.box(-3,74,14,3,74,14,MetroBlocks.RIB);
        p.box(-2,73,14,2,73,14,MetroBlocks.SIGN);
        p.mirror(4,67,14,MetroBlocks.AMBER);
    }

    private static void platform(Paint p,int start,int end,int half,int track){
        int side=track+3;
        for(int z=start+2;z<=end-2;z++) {
            boolean crossing=(z==start+4||z==start+5||z==end-5||z==end-4||z==(start+end)/2);
            p.mirror(track-1,64,z,MetroBlocks.EDGE);
            p.mirror(side+1,64,z,MetroBlocks.EDGE);
            for(int x=track;x<=side;x++){
                p.mirror(x,64,z,crossing ? MetroBlocks.PLATFORM :
                        (x==track+1||x==track+2 ? MetroBlocks.TRACK : MetroBlocks.BALLAST));
            }
            for(int x=side+2;x<=half;x++)p.mirror(x,65,z,
                x==side+2?MetroBlocks.EDGE:MetroBlocks.PLATFORM);
            if(z%4<=1||crossing) p.mirror(side+1,65,z,MetroBlocks.STEP);
            if(z%6==0) {
                for(int y=65;y<=68;y++) p.mirror(half,y,z,MetroBlocks.VENT);
                p.mirror(half,69,z,MetroBlocks.AMBER);
            }
            // Floor-inset lights keep combat readable without obstacles or glowing stone.
            if(z%5==1) {
                p.mirror(track-2,64,z,MetroBlocks.BLUE);
                p.mirror(side+2,65,z,MetroBlocks.AMBER);
            }
        }
        for(int z:new int[]{start+12,end-12}) {
            p.mirror(side+1,65,z,MetroBlocks.RIB);
            p.mirror(side+1,66,z,MetroBlocks.VENT);
            p.mirror(side+1,67,z,MetroBlocks.AMBER);
        }
        for(int z:new int[]{start+9,end-9}){
            p.mirror(half,66,z,MetroBlocks.RIB);
            p.mirror(half,67,z,MetroBlocks.SIGN);
            p.mirror(half,68,z,MetroBlocks.BLUE);
        }
    }

    private static void services(Paint p){
        // Two separate 2-wide lanes under the signal gantry; the off-bridge paths also stay walkable.
        p.box(-1,66,10,1,67,10,MetroBlocks.CAB);
        p.box(-3,68,10,3,68,10,MetroBlocks.RIB);
        p.at(0,68,10,MetroBlocks.AMBER); // keep the top of the new gantry lit, without adding collision
        p.at(-3,68,9,MetroProps.SIGNAL);
        p.at(3,68,9,MetroProps.SIGNAL);
        p.at(0,68,9,MetroBlocks.SIGN);
        p.at(-4,64,10,MetroBlocks.AMBER);
        p.at(4,64,10,MetroBlocks.AMBER);

        // A service cage off the main route: west/back sides fixed, front briefly closed by the latch.
        p.box(-9,65,2,-6,66,2,MetroBlocks.CAB);
        p.box(-9,65,3,-9,66,5,MetroBlocks.CAB);
        p.box(-6,65,3,-6,66,5,MetroBlocks.CAB);
        p.box(-9,67,2,-6,67,5,MetroBlocks.RIB);
        p.at(-8,67,4,MetroBlocks.AMBER);
        p.at(-6,64,0,MetroBlocks.AMBER); // flush floor light behind the service cage
        p.at(-5,64,5,MetroBlocks.EDGE);
        p.at(-5,64,6,MetroBlocks.EDGE);
        p.at(-5,65,5,MetroProps.BELL);
        p.at(-5,65,6,MetroProps.LATCH);
        p.at(-5,67,5,MetroBlocks.SIGN);
    }

    private static void passengerCar(Paint p){
        // y66 matches the passenger deck. The east doors stay open for the entire station encounter.
        for(int z=28;z<=43;z++){
            p.box(8,65,z,12,65,z,MetroBlocks.SHELL);
            // The N17 platform's pillars/lamps can occupy the wider N18 passenger aisle.
            p.box(9,66,z,11,67,z,Blocks.AIR);
            boolean end=z==28||z==43, doors=(z>=30&&z<=31)||(z>=39&&z<=40);
            for(int x=8;x<=12;x++){
                p.at(x,68,z,x==8||x==12?MetroBlocks.RIB:MetroBlocks.VENT);
                if(end||x==8||x==12&&!doors){
                    p.at(x,66,z,end?MetroBlocks.CAB:MetroBlocks.SHELL);
                    p.at(x,67,z,end?MetroBlocks.RIB:MetroBlocks.WINDOW);
                } else if(x==12) {
                    p.at(x,66,z,Blocks.AIR);
                    p.at(x,67,z,Blocks.AIR);
                }
            }
            if(z==31||z==35||z==39) p.at(10,68,z,MetroBlocks.AMBER);
            if(z==29||z==34||z==38||z==42) p.at(12,68,z,MetroBlocks.BLUE);
            if(z==32||z==33||z==36||z==37) p.at(11,66,z,MetroProps.SEAT);
            if(z==34||z==38) p.at(9,66,z,MetroProps.POLE);
            if(z==33||z==37) p.at(9,67,z,MetroProps.PANEL);
            if(z==28||z==35||z==43) p.at(10,69,z,MetroBlocks.RIB);
        }
        // Preserve the raised light/vent behind the line, but leave its second floor bracket reachable.
        p.at(17,66,36,Blocks.AIR);
        p.at(10,65,27,MetroBlocks.RIB);
        p.at(10,65,44,MetroBlocks.RIB);
    }

    private static void train(Paint p,int sign,int near,int first,int last){
        int nearX=sign*near,farX=sign*(near+2);
        int middle=nearX+sign, low=Math.min(nearX,farX),high=Math.max(nearX,farX);
        for(int z=first;z<=last;z++){
            for(int x=low;x<=high;x++)p.at(x,65,z,MetroBlocks.SHELL);
            boolean end=z==first||z==last;
            int local=z-first;
            boolean door=!end&&(local%7==3||local%7==4);
            for(int x:new int[]{nearX,farX}){
                p.at(x,66,z,end?MetroBlocks.RIB:door?MetroBlocks.DOOR:MetroBlocks.SHELL);
                p.at(x,67,z,end?MetroBlocks.CAB:door?MetroBlocks.DOOR:MetroBlocks.WINDOW);
                p.at(x,68,z,MetroBlocks.RIB);
            }
            if(end){p.at(middle,66,z,MetroBlocks.CAB);p.at(middle,67,z,MetroBlocks.WINDOW);}
            p.at(middle,68,z,MetroBlocks.VENT);
            if(local%6==0)p.at(middle,69,z,MetroBlocks.RIB);
        }
        p.at(middle,65,first-1,MetroBlocks.RIB);p.at(middle,65,last+1,MetroBlocks.RIB);
        p.at(nearX,66,first,MetroBlocks.AMBER);p.at(farX,66,first,MetroBlocks.AMBER);
    }
}
