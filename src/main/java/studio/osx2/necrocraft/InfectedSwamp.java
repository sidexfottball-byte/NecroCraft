package studio.osx2.necrocraft;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeSwamp;
import net.minecraft.world.chunk.ChunkPrimer;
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
                .setTemperature(.80F).setRainfall(.92F).setWaterColor(0x629433));
        setRegistryName(NecroCraft.ID,"infected_swamp");
        decorator.treesPerChunk=-999;
        decorator.flowersPerChunk=0;
        decorator.waterlilyPerChunk=3;
        decorator.grassPerChunk=3;
        spawnableCreatureList.clear();
        spawnableWaterCreatureList.clear();
        spawnableCaveCreatureList.clear();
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
    @Override public int getFoliageColorAtPos(BlockPos pos) {return 0x475D4A;}

    @SideOnly(Side.CLIENT)
    @Override public int getSkyColorByTemp(float temperature) {return 0x414649;}

    @Override public void genTerrainBlocks(World world,Random random,ChunkPrimer primer,int x,int z,double noise) {
        super.genTerrainBlocks(world,random,primer,x,z,noise);
        if(world.provider.getDimension()==0) deepenWater(primer,x,z,world.getSeaLevel(),world.getSeed());
    }

    static void deepenWater(ChunkPrimer primer,int x,int z,int sea,long seed) {
        if(sea<12 || sea>255) return;
        // The 1.12 biome surface callback passes its X/Z coordinates in primer Z/X order.
        int localX=z&15, localZ=x&15;
        int surface=sea-1;
        if(primer.getBlockState(localX,surface,localZ).getBlock()!=Blocks.WATER) return;
        Block above=primer.getBlockState(localX,sea,localZ).getBlock();
        if(above!=Blocks.AIR && above!=Blocks.WATERLILY) return;

        int bed=surface-1;
        while(bed>=sea-8 && primer.getBlockState(localX,bed,localZ).getBlock()==Blocks.WATER) bed--;
        int depth=surface-bed;
        if(depth>=8) return;
        double phase=(seed&1023)*.07;
        double basin=(Math.sin(x*.075+z*.035+phase)+Math.cos(z*.095-x*.035-phase)+2)*.25;
        int extra=(int)Math.round(Math.max(0,basin-.30)*(depth==1?4:8));
        int target=surface-Math.min(8,depth+extra);
        IBlockState original=primer.getBlockState(localX,bed,localZ);
        int lowered=bed;
        while(lowered>target && naturalBed(primer.getBlockState(localX,lowered,localZ).getBlock())
                && naturalBed(primer.getBlockState(localX,lowered-1,localZ).getBlock())) {
            primer.setBlockState(localX,lowered,localZ,Blocks.WATER.getDefaultState());
            lowered--;
        }
        if(lowered<bed) {
            Block bottom=original.getBlock();
            IBlockState sediment=bottom==Blocks.SAND || bottom==Blocks.GRAVEL || bottom==Blocks.CLAY
                    ? original : SwampBlocks.MUD.getDefaultState();
            primer.setBlockState(localX,lowered,localZ,sediment);
        }
    }

    private static boolean naturalBed(Block block) {
        return block==Blocks.STONE || block==Blocks.DIRT || block==Blocks.GRASS
                || block==Blocks.SAND || block==Blocks.GRAVEL || block==Blocks.CLAY;
    }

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
        if(zone==SwampScenery.Zone.DEEP && SwampScenery.heartCandidate(chunk.getX()>>4,chunk.getZ()>>4,seed))
            SwampHeart.generate(world,middle,random);
        Predicate<BlockPos> clearing=SwampHeart.clearing(world,start);
        Predicate<BlockPos> scenery=p->inSwamp.test(p) && !clearing.test(p);
        SwampScenery.trails(world,start,scenery,random);
        Predicate<BlockPos> besideTrail=p->scenery.test(p) && !SwampScenery.path(p.getX(),p.getZ(),seed);
        for(int x:new int[]{4,11}) for(int z:new int[]{4,11}) {
            BlockPos center=start.add(x+random.nextInt(2),0,z+random.nextInt(2));
            double grove=Math.sin(center.getX()*.13+center.getZ()*.046)
                    +Math.cos(center.getZ()*.11-center.getX()*.052);
            if(grove<-.37 || random.nextInt(zone==SwampScenery.Zone.EDGE?3:5)==0) continue;
            if(!besideTrail.test(center)) continue;
            BlockPos base=world.getHeight(center);
            if(base.getY()<world.getSeaLevel()-2 || base.getY()>world.getSeaLevel()+9) continue;
            Map<BlockPos,IBlockState> tree=grove(world::getBlockState,besideTrail,base,random,zone);
            tree.forEach((p,state)->world.setBlockState(p,state,2));
        }
        SwampScenery.bridgeTree(world,start,besideTrail,zone);
        SwampScenery.scatter(world,start,zone,scenery,random);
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
        plan.put(base,bark);
        if(wet) for(int depth=1;depth<=12 && stateAt.apply(base.down(depth)).getMaterial()==Material.WATER;depth++)
            plan.put(base.down(depth),bark);
        for(int y=1;y<height-1;y++) plan.put(base.up(y),bark);
        extendLimb(plan,stateAt,allowed,SwampBlocks.TWIG,base.up(height-1),base.up(height));
        EnumFacing dir=EnumFacing.HORIZONTALS[random.nextInt(4)];
        BlockPos lampAnchor=null;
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
                if(arm%2==0) {
                    BlockPos reach=outside.up().offset(dir);
                    extendLimb(plan,stateAt,allowed,SwampBlocks.ROOTS,reach,reach.down(),reach.down(2));
                }
            }
            if(arm==3) continue;
            int level=Math.max(4,height-2-arm*2);
            IBlockState branch=SwampBlocks.log(dir.getAxis());
            plan.put(base.up(level).offset(dir),branch);
            plan.put(base.up(level).offset(dir,2),branch);
            if(arm==2) lampAnchor=base.up(level).offset(dir,2);
            BlockPos wrist=base.up(level+1).offset(dir,2);
            BlockPos tip=wrist.offset(dir);
            extendLimb(plan,stateAt,allowed,SwampBlocks.TWIG,wrist,tip,tip.up());
            if(arm==0 && plan.get(tip)==SwampBlocks.TWIG.getDefaultState()) {
                BlockPos fork=tip.offset(dir.rotateY());
                extendLimb(plan,stateAt,allowed,SwampBlocks.TWIG,fork,fork.up());
            }
            if(arm!=2 && (zone==SwampScenery.Zone.EDGE || random.nextBoolean()))
                crown(plan,stateAt,allowed,wrist.up(),random,zone==SwampScenery.Zone.DEEP?1:2);
            if(arm==0 && (base.hashCode()+height)%3!=0)
                drapeVine(plan,stateAt,allowed,base.up(level).offset(dir,2),dir.rotateYCCW(),2+(height&1));
            if(arm==1 && zone!=SwampScenery.Zone.EDGE && Math.floorMod(base.hashCode(),5)==0)
                SwampScenery.hangRemains(plan,stateAt,allowed,base.up(level).offset(dir,2),dir.rotateY(),2);
            if(arm==0 && random.nextInt(zone==SwampScenery.Zone.EDGE?2:5)!=0
                    || arm==1 && zone!=SwampScenery.Zone.EDGE && random.nextInt(3)==0) {
                BlockPos branchEnd=base.up(level).offset(dir,2);
                int hash=branchEnd.hashCode();
                int tier=Math.floorMod((hash^(hash>>>16))*0x45d9f3b,3);
                SwampCocoons.hang(plan,stateAt,branchEnd,base.getY()+2+tier);
                if(zone!=SwampScenery.Zone.EDGE && arm==0 && random.nextBoolean()) {
                    SwampCocoons.hang(plan,stateAt,base.up(level).offset(dir),base.getY()+(tier==0?4:2));
                }
            }
        }
        // Keep patches of dark water between the small pools of lantern light.
        int fixture=random.nextInt(3);
        boolean hung=fixture==1 && lampAnchor!=null && hangLantern(plan,stateAt,allowed,lampAnchor);
        BlockPos lampFoot=base.up().offset(dir.rotateYCCW(),2);
        BlockPos lamp=lampFoot.up();
        if(fixture!=0 && !hung && plan.get(lampFoot)==roots && !plan.containsKey(lamp)
                && allowed.test(lamp) && stateAt.apply(lamp).getMaterial()==Material.AIR) {
            plan.put(lampFoot,bark);
            plan.put(lamp,LairDecor.PLAGUE_LAMP.getDefaultState());
        }
        for(BlockPos pos:plan.keySet()) {
            if(!allowed.test(pos) || !canReplace(stateAt.apply(pos))) return java.util.Collections.emptyMap();
        }
        return plan;
    }

    private static boolean hangLantern(Map<BlockPos,IBlockState> plan, Function<BlockPos,IBlockState> stateAt,
                                       Predicate<BlockPos> allowed, BlockPos anchor) {
        BlockPos chain=anchor.down(), lamp=anchor.down(2);
        if(!openAir(plan,stateAt,allowed,chain) || !openAir(plan,stateAt,allowed,lamp)) return false;
        plan.put(chain,LairDecor.CHAIN.getDefaultState());
        plan.put(lamp,LairDecor.PLAGUE_LAMP.getDefaultState());
        return true;
    }

    static void drapeVine(Map<BlockPos,IBlockState> plan, Function<BlockPos,IBlockState> stateAt,
                          Predicate<BlockPos> allowed, BlockPos anchor, EnumFacing side, int length) {
        BlockPos top=anchor.offset(side);
        IBlockState vine=Blocks.VINE.getDefaultState().withProperty(BlockVine.getPropertyFor(side.getOpposite()),true);
        for(int i=0;i<length;i++) {
            BlockPos pos=top.down(i);
            if(!openAir(plan,stateAt,allowed,pos)) return;
            plan.put(pos,vine);
        }
    }

    private static boolean openAir(Map<BlockPos,IBlockState> plan, Function<BlockPos,IBlockState> stateAt,
                                   Predicate<BlockPos> allowed, BlockPos pos) {
        return !plan.containsKey(pos) && allowed.test(pos) && stateAt.apply(pos).getMaterial()==Material.AIR;
    }

    static void extendLimb(Map<BlockPos,IBlockState> plan, Function<BlockPos,IBlockState> stateAt,
                           Predicate<BlockPos> allowed, Block limb, BlockPos... path) {
        for(BlockPos pos:path) {
            if(plan.containsKey(pos) || !allowed.test(pos) || !canReplace(stateAt.apply(pos))) return;
        }
        for(BlockPos pos:path) plan.put(pos,limb.getDefaultState());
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
