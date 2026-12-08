package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class SwampScenery {
    enum Zone { EDGE, THICKET, DEEP }
    private static final IBlockState BARK=SwampBlocks.LOG.getDefaultState();
    private static final IBlockState WALK=SwampBlocks.PLANKS.getDefaultState();
    private static final IBlockState MOSS=Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT,BlockStoneBrick.EnumType.MOSSY);
    private static final IBlockState CRACKED=Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT,BlockStoneBrick.EnumType.CRACKED);

    private SwampScenery() {}

    static Zone zone(BlockPos center,Predicate<BlockPos> isSwamp) {
        boolean deep=true;
        for(EnumFacing dir:EnumFacing.HORIZONTALS) {
            if(!isSwamp.test(center.offset(dir,24))) return Zone.EDGE;
            if(!isSwamp.test(center.offset(dir,52))) deep=false;
        }
        return deep?Zone.DEEP:Zone.THICKET;
    }

    // World-space paths line up across chunk boundaries, including negative coordinates.
    private static int shift(int n,long seed) {
        return (int)Math.round(5*Math.sin(n/26.0 + (seed & 255)*.09)+3*Math.sin(n/52.0));
    }

    private static int lane(int n,int shift,int spacing) {return Math.floorMod(n-shift+spacing/2,spacing)-spacing/2;}

    static boolean path(int x,int z,long seed) {
        return onDeck(lane(x,shift(z,seed),36)) || onDeck(lane(z,shift(x,seed>>>8),48));
    }

    private static boolean onDeck(int lane) {
        return lane>=-1 && lane<=2;
    }

    private static boolean outerEdge(int lane) {
        return lane==-1 || lane==2;
    }

    private static int pathDistance(int x,int z,long seed) {
        return Math.min(Math.abs(lane(x,shift(z,seed),36)),Math.abs(lane(z,shift(x,seed>>>8),48)));
    }

    static int railPosition(int x,int z,long seed) {
        int northSouth=lane(x,shift(z,seed),36);
        int eastWest=lane(z,shift(x,seed>>>8),48);
        if(outerEdge(northSouth) && Math.abs(eastWest)>3
                && shift(z-1,seed)==shift(z+1,seed)) return Math.floorMod(z,16);
        if(outerEdge(eastWest) && Math.abs(northSouth)>3
                && shift(x-1,seed>>>8)==shift(x+1,seed>>>8)) return Math.floorMod(x,16);
        return -1;
    }

    private static BlockPos surface(World world,BlockPos position) {
        BlockPos top=world.getHeight(position);
        while(top.getY()>world.getSeaLevel()-4) {
            Material mat=world.getBlockState(top.down()).getMaterial();
            if(mat!=Material.PLANTS && mat!=Material.VINE && mat!=Material.SNOW) break;
            top=top.down();
        }
        return top;
    }

    static void trails(World world,BlockPos start,Predicate<BlockPos> allowed,Random random) {
        long seed=world.getSeed();
        for(int x=0;x<16;x++) for(int z=0;z<16;z++) {
            BlockPos p=start.add(x,0,z);
            if(!path(p.getX(),p.getZ(),seed) || !allowed.test(p)) continue;
            BlockPos top=surface(world,p);
            if(top.getY()<world.getSeaLevel()-2 || top.getY()>world.getSeaLevel()+7) continue;
            IBlockState below=world.getBlockState(top.down());
            if(below.getMaterial()==Material.WATER && InfectedSwamp.canReplace(world.getBlockState(top))) {
                int ns=lane(p.getX(),shift(p.getZ(),seed),36);
                int ew=lane(p.getZ(),shift(p.getX(),seed>>>8),48);
                boolean northSouth=onDeck(ns);
                int run=northSouth?p.getZ():p.getX();
                int across=northSouth?ns:ew;
                int laneId=northSouth?(p.getX()-ns-shift(p.getZ(),seed))/36:
                        (p.getZ()-ew-shift(p.getX(),seed>>>8))/48;
                EnumFacing forward=northSouth?EnumFacing.SOUTH:EnumFacing.EAST;
                int phase=Math.floorMod(run+(int)(seed&31),32);
                int age=Math.floorMod((int)(seed^(laneId*31L+Math.floorDiv(run+(int)(seed&31),32)*53L)),7);
                boolean junction=Math.abs(northSouth?ew:ns)<=4;
                int rise=bridgeRise(p,northSouth,seed);
                int next=bridgeRise(p.offset(forward),northSouth,seed);
                int previous=bridgeRise(p.offset(forward.getOpposite()),northSouth,seed);
                BlockPos deck=top.up(rise);
                if(!InfectedSwamp.canReplace(world.getBlockState(deck))) continue;
                if(!junction && age==2 && (phase==21 || phase==22)) {
                    if(across==-1) {
                        world.setBlockState(top,SwampBlocks.log(forward.getAxis()),2);
                        pile(world,top.down(),BARK);
                    } else if(phase==21 && across==2) {
                        world.setBlockState(top.down(),SwampBlocks.log(forward.rotateY().getAxis()),2);
                    }
                    continue;
                }
                // Put the stair in the first high deck cell so each half-step is walkable.
                IBlockState deckState=previous<rise || next<rise
                        ? Blocks.DARK_OAK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING,
                                previous<rise?forward:forward.getOpposite())
                        : WALK;
                world.setBlockState(deck,deckState,2);
                int rail=railPosition(p.getX(),p.getZ(),seed);
                BlockPos rim=deck.up();
                boolean webbed=!junction && age==4 && phase>=9 && phase<=15;
                boolean beam=webbed && phase==12 && shift(run-1,northSouth?seed:seed>>>8)
                        ==shift(run+1,northSouth?seed:seed>>>8);
                if(beam && world.isAirBlock(rim) && world.isAirBlock(rim.up()) && world.isAirBlock(rim.up(2))) {
                    if(outerEdge(across)) {
                        world.setBlockState(rim,BARK,2);
                        world.setBlockState(rim.up(),BARK,2);
                        pile(world,deck.down(),BARK);
                    }
                    world.setBlockState(rim.up(2),SwampBlocks.log(forward.rotateY().getAxis()),2);
                } else if(rail>=0 && rail<11 && world.isAirBlock(rim)) {
                    if(rail==0 && world.isAirBlock(rim.up())) {
                        world.setBlockState(rim,BARK,2);
                        world.setBlockState(rim.up(),LairDecor.PLAGUE_LAMP.getDefaultState(),2);
                    } else if(webbed) {
                        world.setBlockState(rim,phase%3==0?LairDecor.GREY_TETHER.getDefaultState():Blocks.WEB.getDefaultState(),2);
                    } else if(!junction && age==2 && phase==20) {
                        world.setBlockState(rim,LairDecor.BONES.getDefaultState(),2);
                    } else {
                        world.setBlockState(rim,Blocks.DARK_OAK_FENCE.getDefaultState(),2);
                    }
                }
                if(Math.floorMod(p.getX()+p.getZ(),9)==0 || rise>0 && outerEdge(across) && phase%4==0)
                    pile(world,deck.down(),BARK);
            } else if(pathDistance(p.getX(),p.getZ(),seed)<=1 && SwampBlocks.soil(below.getBlock())
                    && InfectedSwamp.canReplace(world.getBlockState(top))) {
                if(!world.isAirBlock(top)) world.setBlockToAir(top);
                world.setBlockState(top.down(),random.nextInt(4)==0?SwampBlocks.MUD.getDefaultState():Blocks.GRASS_PATH.getDefaultState(),2);
            }
        }
    }

    private static int bridgeRise(int phase) {
        if(phase>=8 && phase<=15) return 2;
        if(phase>=5 && phase<=18) return 1;
        return 0;
    }

    private static int bridgeRise(BlockPos pos,boolean northSouth,long seed) {
        int run=northSouth?pos.getZ():pos.getX();
        int cross=northSouth?lane(pos.getZ(),shift(pos.getX(),seed>>>8),48):lane(pos.getX(),shift(pos.getZ(),seed),36);
        return Math.min(bridgeRise(Math.floorMod(run+(int)(seed&31),32)),Math.max(0,Math.abs(cross)-4));
    }

    private static void pile(World world,BlockPos foot,IBlockState material) {
        for(BlockPos at=foot;at.getY()>=Math.max(1,world.getSeaLevel()-12);at=at.down()) {
            Material old=world.getBlockState(at).getMaterial();
            if(old!=Material.WATER && old!=Material.AIR && old!=Material.PLANTS) return;
            world.setBlockState(at,material,2);
        }
    }

    static void hangRemains(Map<BlockPos,IBlockState> plan,Function<BlockPos,IBlockState> stateAt,
                            Predicate<BlockPos> allowed,BlockPos anchor,EnumFacing facing,int length) {
        for(int i=1;i<=length+2;i++) {
            BlockPos p=anchor.down(i);
            if(!allowed.test(p) || plan.containsKey(p) || stateAt.apply(p).getMaterial()!=Material.AIR) return;
        }
        for(int i=1;i<=length;i++) plan.put(anchor.down(i),LairDecor.GREY_TETHER.getDefaultState());
        plan.put(anchor.down(length+2),LairDecor.onWall(LairDecor.CHAINED_SKELETON,facing));
    }

    static void bridgeTree(World world,BlockPos start,Predicate<BlockPos> besideTrail,Zone zone) {
        long seed=world.getSeed();
        Random points=new Random(seed ^ start.toLong());
        if(points.nextInt(3)==0) return;
        for(int attempt=0;attempt<14;attempt++) {
            BlockPos center=start.add(3+points.nextInt(10),0,3+points.nextInt(10));
            int distance=pathDistance(center.getX(),center.getZ(),seed);
            if(distance<5 || distance>7 || !besideTrail.test(center)) continue;
            BlockPos base=world.getHeight(center);
            if(base.getY()<world.getSeaLevel()-1 || base.getY()>world.getSeaLevel()+5) continue;
            if(!hasBridge(world,start,center,seed)) continue;
            Map<BlockPos,IBlockState> tree=InfectedSwamp.grove(world::getBlockState,besideTrail,base,points,zone);
            if(tree.isEmpty()) continue;
            tree.forEach((p,state)->world.setBlockState(p,state,2));
            return;
        }
    }

    private static boolean hasBridge(World world,BlockPos start,BlockPos center,long seed) {
        int sea=world.getSeaLevel();
        for(EnumFacing face:EnumFacing.HORIZONTALS) for(int step=3;step<=6;step++) {
            BlockPos p=center.offset(face,step);
            if(p.getX()<start.getX() || p.getX()>=start.getX()+16 || p.getZ()<start.getZ()
                    || p.getZ()>=start.getZ()+16 || !path(p.getX(),p.getZ(),seed)) continue;
            for(int y=sea-1;y<=sea+3;y++) {
                net.minecraft.block.Block block=world.getBlockState(new BlockPos(p.getX(),y,p.getZ())).getBlock();
                if(block==SwampBlocks.PLANKS || block==Blocks.DARK_OAK_STAIRS) return true;
            }
        }
        return false;
    }

    static void scatter(World world,BlockPos start,Zone zone,Predicate<BlockPos> allowed,Random random) {
        for(int i=0;i<5;i++) {
            BlockPos p=start.add(2+random.nextInt(12),0,2+random.nextInt(12));
            if(!allowed.test(p) || path(p.getX(),p.getZ(),world.getSeed())) continue;
            BlockPos top=surface(world,p);
            IBlockState below=world.getBlockState(top.down());
            if(top.getY()<world.getSeaLevel()-1 || top.getY()>world.getSeaLevel()+6
                    || !InfectedSwamp.canReplace(world.getBlockState(top))) continue;
            if(i==0 && zone!=Zone.EDGE && below.getMaterial()==Material.WATER && random.nextInt(5)==0
                    && remainsPost(world,top,allowed)) continue;
            if(i==0 && zone==Zone.EDGE) {
                EnumFacing dir=random.nextBoolean()?EnumFacing.EAST:EnumFacing.SOUTH;
                List<BlockPos> trunk=new ArrayList<>();
                for(int n=-1;n<=2;n++) {
                    BlockPos part=top.offset(dir,n);
                    if(!allowed.test(part) || path(part.getX(),part.getZ(),world.getSeed())
                            || !InfectedSwamp.canReplace(world.getBlockState(part))) {trunk.clear();break;}
                    trunk.add(part);
                }
                for(BlockPos part:trunk) world.setBlockState(part,SwampBlocks.log(dir.getAxis()),2);
            } else if(i<2 && zone!=Zone.EDGE) {
                if(below.getMaterial()==Material.WATER || SwampBlocks.soil(below.getBlock()))
                    world.setBlockState(top.down(),MOSS,2);
                if(random.nextBoolean()) world.setBlockState(top,Blocks.MOSSY_COBBLESTONE.getDefaultState(),2);
            } else if(SwampBlocks.soil(below.getBlock())) {
                if(random.nextInt(3)==0) world.setBlockState(top.down(),SwampBlocks.MUD.getDefaultState(),2);
                if(world.isAreaLoaded(top.add(-1,0,-1),top.add(1,1,1)) && Blocks.REEDS.canPlaceBlockAt(world,top)) {
                    world.setBlockState(top,Blocks.REEDS.getDefaultState(),2);
                    if(random.nextBoolean() && world.isAirBlock(top.up())) world.setBlockState(top.up(),Blocks.REEDS.getDefaultState(),2);
                } else if(random.nextInt(3)==0) world.setBlockState(top,Blocks.BROWN_MUSHROOM.getDefaultState(),2);
            } else if(below.getMaterial()==Material.WATER && random.nextBoolean()) {
                world.setBlockState(top,Blocks.WATERLILY.getDefaultState(),2);
            }
        }
    }

    private static boolean remainsPost(World world,BlockPos base,Predicate<BlockPos> allowed) {
        EnumFacing side=EnumFacing.EAST;
        BlockPos head=base.up(4), anchor=head.offset(side);
        for(int y=0;y<=4;y++) if(!allowed.test(base.up(y)) || !world.isAirBlock(base.up(y))) return false;
        if(!allowed.test(anchor) || path(anchor.getX(),anchor.getZ(),world.getSeed()) || !world.isAirBlock(anchor)) return false;
        Map<BlockPos,IBlockState> remains=new LinkedHashMap<>();
        hangRemains(remains,world::getBlockState,allowed,anchor,side,1);
        if(remains.isEmpty()) return false;
        pile(world,base.down(),BARK);
        for(int y=0;y<4;y++) world.setBlockState(base.up(y),BARK,2);
        world.setBlockState(head,SwampBlocks.log(side.getAxis()),2);
        world.setBlockState(anchor,SwampBlocks.log(side.getAxis()),2);
        remains.forEach((p,state)->world.setBlockState(p,state,2));
        return true;
    }

    static boolean heartCandidate(int chunkX,int chunkZ,long seed) {
        int span=6;
        BlockPos center=heartCenter(Math.floorDiv(chunkX,span),Math.floorDiv(chunkZ,span),seed);
        return center.getX()==chunkX*16+16 && center.getZ()==chunkZ*16+16;
    }

    static BlockPos heartCenter(int cellX,int cellZ,long seed) {
        Random choose=new Random(seed ^ cellX*341873128712L ^ cellZ*132897987541L);
        return new BlockPos((cellX*6+choose.nextInt(6))*16+16,0,(cellZ*6+choose.nextInt(6))*16+16);
    }

    static Map<BlockPos,IBlockState> heart(Function<BlockPos,IBlockState> stateAt,
            Predicate<BlockPos> allowed,BlockPos center,Random random) {
        Map<BlockPos,IBlockState> plan=new LinkedHashMap<>();
        // A partly drowned ring with broken entrances on the four axes, around the old tree.
        for(int x=-10;x<=10;x++) for(int z=-10;z<=10;z++) {
            int r=Math.max(Math.abs(x),Math.abs(z));
            boolean island=Math.abs(x)+Math.abs(z)<=7;
            boolean ruin=r>=7 && Math.abs(x)+Math.abs(z)<=15 && Math.abs(x)>1 && Math.abs(z)>1;
            if(!island && !ruin) continue;
            if(ruin && Math.floorMod(x*3+z*7,11)<4) continue;
            BlockPos floor=center.add(x,-1,z);
            IBlockState floorState=stateAt.apply(floor);
            if(floorState.getMaterial()==Material.WATER || SwampBlocks.soil(floorState.getBlock()))
                plan.put(floor,r<3 && random.nextBoolean()?SwampBlocks.MUD.getDefaultState():MOSS);
            for(int y=2;y<=(island?10:4) && stateAt.apply(center.add(x,-y,z)).getMaterial()==Material.WATER;y++)
                plan.put(center.add(x,-y,z),Blocks.COBBLESTONE.getDefaultState());
            if(ruin) {
                int height=random.nextInt(4);
                for(int y=0;y<height;y++) plan.put(center.add(x,y,z),y%2==0?MOSS:CRACKED);
            }
        }
        for(int y=0;y<25;y++) {
            plan.put(center.up(y),y<20?BARK:SwampBlocks.TWIG.getDefaultState());
            if(y<14) plan.put(center.add(1,y,0),BARK);
            if(y<8) plan.put(center.add(0,y,-1),BARK);
            if(y<5) {
                plan.put(center.add(-1,y,0),BARK);
                plan.put(center.add(0,y,1),BARK);
            }
        }
        int i=0;
        for(EnumFacing dir:EnumFacing.HORIZONTALS) {
            int height=11+i++*3;
            IBlockState branch=SwampBlocks.log(dir.getAxis());
            for(int n=1;n<=6;n++) plan.put(center.up(height).offset(dir,n),branch);
            BlockPos tip=center.up(height).offset(dir,7);
            InfectedSwamp.extendLimb(plan,stateAt,allowed,SwampBlocks.TWIG,tip,tip.up(),tip.up(2),tip.up(2).offset(dir));
            if(plan.containsKey(tip)) {
                BlockPos fork=tip.offset(dir.rotateYCCW());
                InfectedSwamp.extendLimb(plan,stateAt,allowed,SwampBlocks.TWIG,fork,fork.up(),fork.up().offset(dir));
            }
            if(i%2==1) InfectedSwamp.crown(plan,stateAt,allowed,center.up(height+2).offset(dir,6),random,2);
            if(i%2==1) InfectedSwamp.drapeVine(plan,stateAt,allowed,center.up(height).offset(dir,5),dir.rotateY(),6);
            for(int n=2;n<=(i%2==1?10:7);n++) {
                BlockPos root=center.offset(dir,n).up(n<=3?1:0);
                plan.put(root,branch);
                if(n==3) plan.put(root.down(),branch);
                if(n==6 || n==10) for(int d=1;d<=10 && stateAt.apply(root.down(d)).getMaterial()==Material.WATER;d++)
                    plan.put(root.down(d),SwampBlocks.MUDDY_ROOTS.getDefaultState());
            }
            int tier=(i-1)*2%3;
            SwampCocoons.hang(plan,stateAt,center.up(height).offset(dir,5),center.getY()+2+tier);
            if(i%2==1) hangRemains(plan,stateAt,allowed,center.up(height).offset(dir,6),dir,5+i);
            if(i%2==0) {
                BlockPos foot=center.offset(dir,5).offset(dir.rotateY(),2);
                plan.put(foot.down(),MOSS);
                plan.put(foot,CRACKED);
                plan.put(foot.up(),LairDecor.PLAGUE_LAMP.getDefaultState());
            } else {
                BlockPos lantern=center.up(height-4).offset(dir,3);
                for(int n=1;n<=3;n++) plan.put(lantern.up(n),LairDecor.CHAIN.getDefaultState());
                plan.put(lantern,LairDecor.PLAGUE_LAMP.getDefaultState());
            }
        }
        for(BlockPos p:plan.keySet()) {
            IBlockState old=stateAt.apply(p);
            if(!allowed.test(p) || !InfectedSwamp.canReplace(old)
                    && !(p.getY()==center.getY()-1 && SwampBlocks.soil(old.getBlock())))
                return Collections.emptyMap();
        }
        return plan;
    }
}
