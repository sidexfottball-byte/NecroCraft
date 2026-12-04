package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockWoodSlab;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class SwampScenery {
    enum Zone { EDGE, THICKET, DEEP }
    private static final IBlockState BARK=Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT,BlockPlanks.EnumType.SPRUCE);
    private static final IBlockState WALK=Blocks.WOODEN_SLAB.getDefaultState().withProperty(BlockWoodSlab.VARIANT,BlockPlanks.EnumType.SPRUCE)
            .withProperty(BlockSlab.HALF,BlockSlab.EnumBlockHalf.TOP);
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
        return Math.abs(lane(x,shift(z,seed),36))<=1 || Math.abs(lane(z,shift(x,seed>>>8),48))<=1;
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
                world.setBlockState(top,WALK,2);
                if(Math.floorMod(p.getX()+p.getZ(),9)==0) {
                    BlockPos foot=top.down();
                    for(int i=0;i<5 && world.getBlockState(foot).getMaterial()==Material.WATER;i++,foot=foot.down())
                        world.setBlockState(foot,BARK,2);
                }
            } else if((below.getBlock()==Blocks.GRASS || below.getBlock()==Blocks.DIRT)
                    && InfectedSwamp.canReplace(world.getBlockState(top))) {
                if(!world.isAirBlock(top)) world.setBlockToAir(top);
                world.setBlockState(top.down(),random.nextInt(7)==0?Blocks.GRAVEL.getDefaultState():Blocks.GRASS_PATH.getDefaultState(),2);
            }
        }
    }

    static void scatter(World world,BlockPos start,Zone zone,Predicate<BlockPos> allowed,Random random) {
        for(int i=0;i<5;i++) {
            BlockPos p=start.add(2+random.nextInt(12),0,2+random.nextInt(12));
            if(!allowed.test(p) || path(p.getX(),p.getZ(),world.getSeed())) continue;
            BlockPos top=surface(world,p);
            IBlockState below=world.getBlockState(top.down());
            if(top.getY()<world.getSeaLevel()-1 || top.getY()>world.getSeaLevel()+6
                    || !InfectedSwamp.canReplace(world.getBlockState(top))) continue;
            if(i==0 && zone==Zone.EDGE) {
                EnumFacing dir=random.nextBoolean()?EnumFacing.EAST:EnumFacing.SOUTH;
                List<BlockPos> trunk=new ArrayList<>();
                for(int n=-1;n<=2;n++) {
                    BlockPos part=top.offset(dir,n);
                    if(!allowed.test(part) || path(part.getX(),part.getZ(),world.getSeed())
                            || !InfectedSwamp.canReplace(world.getBlockState(part))) {trunk.clear();break;}
                    trunk.add(part);
                }
                for(BlockPos part:trunk) world.setBlockState(part,BARK.withProperty(BlockLog.LOG_AXIS,
                        BlockLog.EnumAxis.fromFacingAxis(dir.getAxis())),2);
            } else if(i<2 && zone!=Zone.EDGE) {
                if(below.getMaterial()==Material.WATER || below.getBlock()==Blocks.GRASS || below.getBlock()==Blocks.DIRT)
                    world.setBlockState(top.down(),MOSS,2);
                if(random.nextBoolean()) world.setBlockState(top,Blocks.MOSSY_COBBLESTONE.getDefaultState(),2);
            } else if(below.getBlock()==Blocks.GRASS || below.getBlock()==Blocks.DIRT) {
                if(world.isAreaLoaded(top.add(-1,0,-1),top.add(1,1,1)) && Blocks.REEDS.canPlaceBlockAt(world,top)) {
                    world.setBlockState(top,Blocks.REEDS.getDefaultState(),2);
                    if(random.nextBoolean() && world.isAirBlock(top.up())) world.setBlockState(top.up(),Blocks.REEDS.getDefaultState(),2);
                } else if(random.nextInt(3)==0) world.setBlockState(top,Blocks.BROWN_MUSHROOM.getDefaultState(),2);
            } else if(below.getMaterial()==Material.WATER && random.nextBoolean()) {
                world.setBlockState(top,Blocks.WATERLILY.getDefaultState(),2);
            }
        }
    }

    static boolean heartCandidate(int chunkX,int chunkZ,long seed) {
        int span=6;
        long cell=seed ^ Math.floorDiv(chunkX,span)*341873128712L ^ Math.floorDiv(chunkZ,span)*132897987541L;
        Random choose=new Random(cell);
        return Math.floorMod(chunkX,span)==choose.nextInt(span) && Math.floorMod(chunkZ,span)==choose.nextInt(span);
    }

    static Map<BlockPos,IBlockState> heart(Function<BlockPos,IBlockState> stateAt,
            Predicate<BlockPos> allowed,BlockPos center,Random random) {
        Map<BlockPos,IBlockState> plan=new LinkedHashMap<>();
        // A partly drowned ring with broken entrances on the four axes, around the old tree.
        for(int x=-5;x<=5;x++) for(int z=-5;z<=5;z++) {
            int r=Math.max(Math.abs(x),Math.abs(z));
            if(Math.abs(x)+Math.abs(z)>8) continue;
            BlockPos floor=center.add(x,-1,z);
            IBlockState floorState=stateAt.apply(floor);
            if(floorState.getMaterial()==Material.WATER || floorState.getBlock()==Blocks.GRASS || floorState.getBlock()==Blocks.DIRT)
                plan.put(floor,r<3 && random.nextBoolean()
                        ?Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT,BlockDirt.DirtType.COARSE_DIRT):MOSS);
            for(int y=2;y<=4 && stateAt.apply(center.add(x,-y,z)).getMaterial()==Material.WATER;y++)
                plan.put(center.add(x,-y,z),Blocks.COBBLESTONE.getDefaultState());
            if(r==5 && Math.abs(x)>1 && Math.abs(z)>1) {
                int height=random.nextInt(4);
                for(int y=0;y<height;y++) plan.put(center.add(x,y,z),y%2==0?MOSS:CRACKED);
            }
        }
        for(int y=0;y<17;y++) {
            plan.put(center.up(y),BARK);
            if(y<8) plan.put(center.add(1,y,0),BARK);
            if(y<4) plan.put(center.add(0,y,-1),BARK);
        }
        int i=0;
        for(EnumFacing dir:EnumFacing.HORIZONTALS) {
            int height=7+i++*2;
            IBlockState branch=BARK.withProperty(BlockLog.LOG_AXIS,BlockLog.EnumAxis.fromFacingAxis(dir.getAxis()));
            for(int n=1;n<=4;n++) plan.put(center.up(height).offset(dir,n),branch);
            plan.put(center.up(height+1).offset(dir,4),BARK);
            plan.put(center.up(height-1).offset(dir,3),LairDecor.GALLERY_HANGER.getDefaultState());
            plan.put(center.up(height-2).offset(dir,3),LairDecor.PLAGUE_SAC.getDefaultState());
            if(i%2==0) {
                BlockPos foot=center.offset(dir,3);
                plan.put(foot,CRACKED);
                plan.put(foot.up(),LairDecor.PLAGUE_LAMP.getDefaultState());
            }
        }
        for(BlockPos p:plan.keySet()) {
            IBlockState old=stateAt.apply(p);
            if(!allowed.test(p) || !InfectedSwamp.canReplace(old)
                    && !(p.getY()==center.getY()-1 && (old.getBlock()==Blocks.GRASS || old.getBlock()==Blocks.DIRT)))
                return Collections.emptyMap();
        }
        return plan;
    }
}
