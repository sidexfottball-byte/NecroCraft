package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeSwamp;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class InfectedSwamp extends BiomeSwamp {
    private static InfectedSwamp biome;

    InfectedSwamp() {
        super(new BiomeProperties("Infected Swamp").setBaseHeight(-.24F).setHeightVariation(.07F)
                .setTemperature(.80F).setRainfall(.92F).setWaterColor(0x507D52));
        setRegistryName(NecroCraft.ID,"infected_swamp");
        decorator.treesPerChunk=-999;
        decorator.flowersPerChunk=0;
        decorator.waterlilyPerChunk=3;
        decorator.grassPerChunk=3;
    }

    @SubscribeEvent public static void register(RegistryEvent.Register<Biome> event) {
        biome=new InfectedSwamp();
        event.getRegistry().register(biome);
    }

    static void enableGeneration() {
        BiomeDictionary.addTypes(biome,BiomeDictionary.Type.SWAMP,BiomeDictionary.Type.WET,
                BiomeDictionary.Type.LUSH);
        BiomeManager.addBiome(BiomeManager.BiomeType.WARM,new BiomeManager.BiomeEntry(biome,12));
        BiomeManager.addBiome(BiomeManager.BiomeType.COOL,new BiomeManager.BiomeEntry(biome,10));
    }

    static Biome biome() {return biome;}

    @SideOnly(Side.CLIENT)
    @Override public int getGrassColorAtPos(BlockPos pos) {return 0x686D42;}

    @SideOnly(Side.CLIENT)
    @Override public int getFoliageColorAtPos(BlockPos pos) {return 0x4C6046;}

    @Override public void decorate(World world,Random random,BlockPos chunk) {
        super.decorate(world,random,chunk);
        if(world.provider.getDimension()!=0) return;
        // Vanilla populates the 16x16 square offset by eight, with all four chunks ready.
        BlockPos start=new BlockPos(chunk.getX()+8,0,chunk.getZ()+8);
        Predicate<BlockPos> inSwamp=p->p.getX()>=start.getX() && p.getX()<start.getX()+16
                && p.getZ()>=start.getZ() && p.getZ()<start.getZ()+16 && world.getBiome(p)==this;
        BlockPos middle=start.add(8,0,8);
        SwampScenery.Zone zone=SwampScenery.zone(middle,p->world.getBiomeProvider().getBiome(p)==this);
        long seed=world.getSeed();
        if(zone==SwampScenery.Zone.DEEP && SwampScenery.heartCandidate(chunk.getX()>>4,chunk.getZ()>>4,seed)) {
            BlockPos center=world.getHeight(middle);
            if(center.getY()>=world.getSeaLevel()-1 && center.getY()<=world.getSeaLevel()+1)
                SwampScenery.heart(world::getBlockState,inSwamp,center,random)
                        .forEach((p,state)->world.setBlockState(p,state,2));
        }
        SwampScenery.trails(world,start,inSwamp,random);
        Predicate<BlockPos> besideTrail=p->inSwamp.test(p) && !SwampScenery.path(p.getX(),p.getZ(),seed);
        for(int x:new int[]{4,11}) for(int z:new int[]{4,11}) {
            if(random.nextInt(zone==SwampScenery.Zone.EDGE?3:6)==0) continue;
            BlockPos center=start.add(x+random.nextInt(2),0,z+random.nextInt(2));
            if(!besideTrail.test(center)) continue;
            BlockPos base=world.getHeight(center);
            if(base.getY()<world.getSeaLevel()-2 || base.getY()>world.getSeaLevel()+9) continue;
            Map<BlockPos,IBlockState> tree=grove(world::getBlockState,besideTrail,base,random,zone);
            tree.forEach((p,state)->world.setBlockState(p,state,2));
        }
        SwampScenery.scatter(world,start,zone,inSwamp,random);
    }

    /** Plan a mangrove without partial placement, crossing biome edges, or replacing solids. */
    static Map<BlockPos,IBlockState> grove(Function<BlockPos,IBlockState> stateAt,
            Predicate<BlockPos> allowed,BlockPos base,Random random) {
        return grove(stateAt,allowed,base,random,SwampScenery.Zone.THICKET);
    }

    static Map<BlockPos,IBlockState> grove(Function<BlockPos,IBlockState> stateAt,
            Predicate<BlockPos> allowed,BlockPos base,Random random,SwampScenery.Zone zone) {
        Map<BlockPos,IBlockState> plan=new LinkedHashMap<>();
        IBlockState footing=stateAt.apply(base.down());
        boolean wet=footing.getMaterial()==Material.WATER;
        if(!wet && !SwampBlocks.soil(footing.getBlock())) return plan;
        IBlockState bark=SwampBlocks.LOG.getDefaultState();
        IBlockState roots=SwampBlocks.ROOTS.getDefaultState();
        if(wet) {
            for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) {
                int distance=Math.abs(x)+Math.abs(z);
                if(distance>2 || (distance==2 && random.nextBoolean())) continue;
                BlockPos rim=base.add(x,-1,z);
                if(stateAt.apply(rim).getMaterial()!=Material.WATER) continue;
                for(int depth=1;depth<=4 && stateAt.apply(base.add(x,-depth,z)).getMaterial()==Material.WATER;depth++)
                    plan.put(base.add(x,-depth,z),SwampBlocks.MUD.getDefaultState());
            }
        }
        int height=7+random.nextInt(5);
        plan.put(base,roots);
        for(int y=1;y<height;y++) plan.put(base.up(y),bark);
        EnumFacing dir=EnumFacing.HORIZONTALS[random.nextInt(4)];
        for(int arm=0;arm<4;arm++,dir=dir.rotateY()) {
            // Stilt roots stride out from the trunk, then descend into the silt.
            plan.put(base.up(2).offset(dir),roots);
            plan.put(base.up().offset(dir),roots);
            plan.put(base.up().offset(dir,2),roots);
            BlockPos outside=base.offset(dir,2);
            if(canReplace(stateAt.apply(outside))) {
                plan.put(outside,roots);
                for(int depth=1;depth<=4 && stateAt.apply(outside.down(depth)).getMaterial()==Material.WATER;depth++)
                    plan.put(outside.down(depth),SwampBlocks.MUDDY_ROOTS.getDefaultState());
            }
            if(arm==3) continue;
            int level=Math.max(4,height-2-arm*2);
            IBlockState branch=SwampBlocks.log(dir.getAxis());
            plan.put(base.up(level).offset(dir),branch);
            plan.put(base.up(level).offset(dir,2),branch);
            plan.put(base.up(level+1).offset(dir,2),bark);
            if(arm!=2) plan.put(base.up(level+1).offset(dir,3),branch);
            if(arm!=2 && (zone==SwampScenery.Zone.EDGE || random.nextInt(4)!=0))
                crown(plan,stateAt,allowed,base.up(level+2).offset(dir,2),random,2);
            if(arm==0 && random.nextInt(zone==SwampScenery.Zone.EDGE?2:5)!=0
                    || arm==1 && zone!=SwampScenery.Zone.EDGE && random.nextInt(3)==0) {
                BlockPos hanger=base.up(level-1).offset(dir,2);
                plan.put(hanger,LairDecor.GALLERY_HANGER.getDefaultState());
                plan.put(hanger.down(),LairDecor.PLAGUE_SAC.getDefaultState());
                if(zone!=SwampScenery.Zone.EDGE && arm==0 && random.nextBoolean()) {
                    BlockPos cluster=base.up(level-1).offset(dir);
                    plan.put(cluster,LairDecor.GALLERY_HANGER.getDefaultState());
                    plan.put(cluster.down(),LairDecor.PLAGUE_SAC.getDefaultState());
                }
            }
        }
        // Keep patches of dark water between the small pools of lantern light.
        if(random.nextInt(3)!=0) plan.put(base.up(2).offset(dir.rotateYCCW(),2),LairDecor.PLAGUE_LAMP.getDefaultState());
        for(BlockPos pos:plan.keySet()) {
            if(!allowed.test(pos) || !canReplace(stateAt.apply(pos))) return java.util.Collections.emptyMap();
        }
        return plan;
    }

    static void crown(Map<BlockPos,IBlockState> plan,Function<BlockPos,IBlockState> stateAt,
            Predicate<BlockPos> allowed,BlockPos center,Random random,int radius) {
        for(int x=-radius;x<=radius;x++) for(int z=-radius;z<=radius;z++) for(int y=0;y<=1;y++) {
            int distance=Math.abs(x)+Math.abs(z)+y;
            if(distance>radius+1 || distance==radius+1 && random.nextBoolean()) continue;
            BlockPos p=center.add(x,y,z);
            if(allowed.test(p) && canReplace(stateAt.apply(p))) plan.putIfAbsent(p,SwampBlocks.LEAVES.getDefaultState());
        }
    }

    static boolean canReplace(IBlockState state) {
        Material mat=state.getMaterial();
        Block block=state.getBlock();
        return mat==Material.AIR || mat==Material.WATER || mat==Material.PLANTS || mat==Material.VINE
                || block==Blocks.SNOW_LAYER;
    }
}
