package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.MapGenStructureData;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraftforge.common.util.Constants;

final class NestSites {
    private static final IBlockState MOSS=Blocks.MOSSY_COBBLESTONE.getDefaultState();
    private static final IBlockState STONE=Blocks.COBBLESTONE.getDefaultState();
    private static final IBlockState AIR=Blocks.AIR.getDefaultState();

    final BlockPos floor;
    final EnumFacing entrance;
    final Map<BlockPos,IBlockState> blocks=new LinkedHashMap<>();
    final String mine;

    private NestSites(BlockPos floor,EnumFacing entrance,String mine) {
        this.floor=floor;
        this.entrance=entrance;
        this.mine=mine;
    }

    static NestSites swamp(WorldServer world,BlockPos column,Random random) {
        int sea=world.getSeaLevel();
        if(!world.isAreaLoaded(column.add(-6,0,-6),column.add(6,0,6),false)) return null;
        BlockPos ground=world.getTopSolidOrLiquidBlock(column).down();
        if(ground.getY()>sea+5 || ground.getY()<sea-12) return null;
        BlockPos floor=new BlockPos(column.getX(),Math.max(sea,ground.getY()),column.getZ());
        if(!world.isAreaLoaded(floor.add(-6,-12,-6),floor.add(6,5,6),false)) return null;
        EnumFacing entrance=EnumFacing.HORIZONTALS[random.nextInt(4)];
        int nearest=7;
        for(EnumFacing side:EnumFacing.HORIZONTALS) for(int n=4;n<nearest;n++) {
            BlockPos approach=floor.offset(side,n);
            if(SwampScenery.path(approach.getX(),approach.getZ(),world.getSeed())
                    || world.getBlockState(approach).getBlock()==SwampBlocks.PLANKS) {
                nearest=n;
                entrance=side;
            }
        }
        NestSites site=new NestSites(floor,entrance,"");
        for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
            if(x*x+z*z>20) continue;
            BlockPos p=floor.add(x,0,z);
            if(world.getBiome(p)!=InfectedSwamp.biome() || !floorMaterial(world.getBlockState(p))) return null;
            for(int y=1;y<=4;y++) {
                IBlockState old=world.getBlockState(p.up(y));
                if(!InfectedSwamp.canReplace(old) || old.getMaterial()==Material.WATER) return null;
                if(old.getMaterial()!=Material.AIR) site.blocks.put(p.up(y),AIR);
            }
            site.blocks.put(p,(x+z)%3==0?STONE:MOSS);
            boolean pier=x%2==0 && z%2==0;
            BlockPos support=p.down();
            if(pier) for(int depth=0;depth<12 && InfectedSwamp.canReplace(world.getBlockState(support));depth++,support=support.down())
                site.blocks.put(support,(depth&1)==0?STONE:MOSS);
            if(pier && !world.getBlockState(support).getMaterial().isSolid()) return null;
        }
        BlockPos approach=floor.offset(entrance,4);
        for(int n=1;n<=2;n++) {
            BlockPos board=approach.offset(entrance,n);
            if(world.getBiome(board)!=InfectedSwamp.biome() || !InfectedSwamp.canReplace(world.getBlockState(board))
                    || !world.isAirBlock(board.up())) break;
            site.blocks.put(board,SwampBlocks.PLANKS.getDefaultState());
            for(BlockPos support=board.down();support.getY()>=sea-12
                    && InfectedSwamp.canReplace(world.getBlockState(support));support=support.down())
                site.blocks.put(support,SwampBlocks.LOG.getDefaultState());
        }
        BlockPos lamp=floor.offset(entrance,3).offset(entrance.rotateY(),2).up();
        site.blocks.put(lamp,SwampBlocks.LOG.getDefaultState());
        site.blocks.put(lamp.up(),LairDecor.PLAGUE_LAMP.getDefaultState());
        return site;
    }

    static NestSites mine(WorldServer world,BlockPos origin,boolean automatic,SpiderNests data) {
        return mine(world,origin,automatic,data::mineOccupied);
    }

    /** A chamber beside a mineshaft corridor near {@code origin}, in a mineshaft the predicate does not call occupied. */
    static NestSites mine(WorldServer world,BlockPos origin,boolean automatic,java.util.function.Predicate<String> occupied) {
        MapGenStructureData save=(MapGenStructureData)world.getPerWorldStorage()
                .getOrLoadData(MapGenStructureData.class,"Mineshaft");
        if(save==null) return null;
        NBTTagCompound starts=save.getTagCompound();
        for(String key:starts.getKeySet()) {
            if(occupied.test(key)) continue;
            NBTTagCompound start=starts.getCompoundTag(key);
            int[] bounds=start.getIntArray("BB");
            if(bounds.length!=6) continue;
            StructureBoundingBox box=new StructureBoundingBox(bounds);
            if(!box.intersectsWith(origin.getX()-28,origin.getZ()-28,origin.getX()+28,origin.getZ()+28)) continue;
            NBTTagList pieces=start.getTagList("Children",Constants.NBT.TAG_COMPOUND);
            for(int i=0;i<pieces.tagCount();i++) {
                NBTTagCompound piece=pieces.getCompoundTagAt(i);
                int[] bb=piece.getIntArray("BB");
                if(bb.length!=6 || !"MSCorridor".equals(piece.getString("id"))) continue;
                boolean runsEast=bb[3]-bb[0]>bb[5]-bb[2];
                int length=runsEast?bb[3]-bb[0]:bb[5]-bb[2];
                for(int offset=2;offset<length;offset+=5) {
                    BlockPos passage=new BlockPos(runsEast?bb[0]+offset:(bb[0]+bb[3])/2,bb[1],
                            runsEast?(bb[2]+bb[5])/2:bb[2]+offset);
                    if(automatic ? ((passage.getX()>>4)!=(origin.getX()>>4) || (passage.getZ()>>4)!=(origin.getZ()>>4))
                            : passage.distanceSq(origin)>26*26 || Math.abs(passage.getY()-origin.getY())>10) continue;
                    EnumFacing side=runsEast?EnumFacing.NORTH:EnumFacing.WEST;
                    NestSites site=mineChamber(world,passage,side,key,!automatic);
                    if(site==null) site=mineChamber(world,passage,side.getOpposite(),key,!automatic);
                    if(site!=null) return site;
                }
            }
        }
        return null;
    }

    /** For the operator command when the mineshaft data finds nothing: a chamber carved from where the player stands. */
    static NestSites mineHere(WorldServer world,BlockPos here,EnumFacing look) {
        EnumFacing[] order={look,look.rotateY(),look.rotateYCCW(),look.getOpposite()};
        for(EnumFacing side:order) {
            NestSites site=mineChamber(world,here,side,"manual@"+here.getX()+","+here.getY()+","+here.getZ(),true);
            if(site!=null) return site;
        }
        return null;
    }

    /** A chamber hidden in solid rock, away from any mineshaft; {@code null} when the spot is not clean rock. */
    static NestSites buried(WorldServer world,BlockPos floor,EnumFacing entrance) {
        if(floor.getY()<8 || !world.isAreaLoaded(floor.add(-5,-1,-5),floor.add(5,5,5),false)) return null;
        NestSites site=new NestSites(floor,entrance,"buried@"+floor.getX()+","+floor.getY()+","+floor.getZ());
        for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
            if(x*x+z*z>20) continue;
            BlockPos p=floor.add(x,0,z);
            if(!rock(world,p,false) || !rock(world,p.down(),false) || !rock(world,p.up(5),false)) return null;
            site.blocks.put(p,(x+z)%3==0?MOSS:STONE);
            for(int y=1;y<=4;y++) {
                if(!rock(world,p.up(y),false)) return null;
                site.blocks.put(p.up(y),AIR);
            }
        }
        return site;
    }

    private static NestSites mineChamber(WorldServer world,BlockPos passage,EnumFacing side,String key,boolean lenient) {
        BlockPos floor=passage.offset(side,7).down();
        if(floor.getY()<8 || !world.isAreaLoaded(floor.add(-5,-1,-5),floor.add(5,5,5),false)
                || !world.isBlockLoaded(passage,false) || !world.isAirBlock(passage.up())
                || world.getBlockState(passage.down()).getMaterial().isLiquid()
                || !world.getBlockState(passage.down()).getMaterial().isSolid()) return null;
        NestSites site=new NestSites(floor,side.getOpposite(),key);
        for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
            if(x*x+z*z>20) continue;
            BlockPos p=floor.add(x,0,z);
            if(!rock(world,p,lenient) || !rock(world,p.down(),lenient)) return null;
            site.blocks.put(p,(x+z)%3==0?MOSS:STONE);
            for(int y=1;y<=4;y++) {
                BlockPos inside=p.up(y);
                if(!rock(world,inside,lenient)) return null;
                site.blocks.put(inside,AIR);
            }
            if(!rock(world,p.up(5),lenient)) return null;
        }
        for(int distance=2;distance<=4;distance++) {
            BlockPos throat=passage.offset(side,distance);
            for(int y=0;y<3;y++) {
                BlockPos p=throat.up(y);
                if(!rock(world,p,lenient) && !world.isAirBlock(p)) return null;
                site.blocks.put(p,AIR);
            }
            if(!rock(world,throat.down(),lenient)) return null;
            site.blocks.put(throat.down(),MOSS);
        }
        return site;
    }

    /** Strict: ordinary rock only. Lenient (the operator command): anything that is not liquid or bedrock may be carved. */
    private static boolean rock(WorldServer world,BlockPos pos,boolean lenient) {
        IBlockState state=world.getBlockState(pos);
        return lenient ? state.getBlock()!=Blocks.BEDROCK && !state.getMaterial().isLiquid() : mineRock(state.getBlock());
    }

    private static boolean floorMaterial(IBlockState state) {
        return InfectedSwamp.canReplace(state) || SwampBlocks.soil(state.getBlock()) || mineRock(state.getBlock());
    }

    private static boolean mineRock(Block block) {
        return block==Blocks.STONE || block==Blocks.DIRT || block==Blocks.HARDENED_CLAY || block==Blocks.STAINED_HARDENED_CLAY
                || block==Blocks.COAL_ORE || block==Blocks.IRON_ORE || block==Blocks.GOLD_ORE
                || block==Blocks.REDSTONE_ORE || block==Blocks.LAPIS_ORE || block==Blocks.DIAMOND_ORE
                || block==Blocks.EMERALD_ORE;
    }
}
