package studio.osx2.necrocraft;

import java.lang.reflect.*;
import java.io.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraftforge.common.crafting.JsonContext;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.ShapedOreRecipe;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;

/** Offline plan test: runs the actual builder without changing a save. */
public final class PlagueVaultCheck {
    private static void checkGreyDecor() throws IOException {
        BlockPos origin=new BlockPos(0,0,0);
        SpiderLairLayout plan=SpiderLairLayout.VAULT;
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            SpiderLairCommand.Layout base=new SpiderLairCommand.Layout(origin,facing);
            SpiderLairCommand.Layout next=new SpiderLairCommand.Layout(origin,facing);
            base.build(false); next.build();
            for (java.util.Map.Entry<BlockPos,IBlockState> e:base.blocks.entrySet())
                require(next.blocks.get(e.getKey())==e.getValue());
            BlockPos center=next.at(0,plan.arena.roof-4,plan.bossDepth);
            for (int i=0;i<9;i++) {
                IBlockState tile=next.blocks.get(center.add((i%3-1)*3,0,(i/3-1)*3));
                require(tile!=null && tile.getBlock()==LairDecor.GREY_CROWN && tile.getValue(LairDecor.CROWN_TILE)==i);
                require(tile.getBlock().getStateFromMeta(i)==tile && tile.getCollisionBoundingBox(null,center)==null);
            }
            int husk=0,large=0,sail=0,tether=0,cocoons=0,spikes=0,cages=0;
            for (java.util.Map.Entry<BlockPos,IBlockState> e:next.blocks.entrySet()) {
                if (base.blocks.containsKey(e.getKey())) continue;
                Block block=e.getValue().getBlock();
                require(e.getValue().getCollisionBoundingBox(null,e.getKey())==null);
                if (block==LairDecor.GREY_HUSK) husk++;
                else if (block==LairDecor.GREY_LARGE_HUSK) large++;
                else if (block==LairDecor.GREY_SAIL) sail++;
                else if (block==LairDecor.GREY_TETHER) tether++;
                else if (block==LairDecor.GREY_COCOON || block==LairDecor.GREY_DRIPSTONE || block==LairDecor.GREY_CAGE) {
                    int dx=(e.getKey().getX()-origin.getX())*facing.rotateY().getFrontOffsetX()
                            +(e.getKey().getZ()-origin.getZ())*facing.rotateY().getFrontOffsetZ();
                    require(Math.abs(dx)>=13);
                    if (block==LairDecor.GREY_COCOON) cocoons++;
                    if (block==LairDecor.GREY_DRIPSTONE) spikes++;
                    if (block==LairDecor.GREY_CAGE) cages++;
                }
                else require(block==LairDecor.GREY_CROWN);
            }
            require(husk==0 && large==0 && sail==1 && tether>=12);
            require(cocoons==3 && spikes==2 && cages==1);
            if (facing!=EnumFacing.SOUTH) continue;
            try(PrintWriter out=new PrintWriter("build/grey-lair-layout.csv","UTF-8")) {
                for (java.util.Map.Entry<BlockPos,IBlockState> e:next.blocks.entrySet()) {
                    BlockPos p=e.getKey(); IBlockState s=e.getValue();
                    String name=s.getBlock().getRegistryName().getResourcePath();
                    if (!name.startsWith("grey_") && !(Math.abs(p.getZ()-38)<=8 || Math.abs(p.getZ()-118)<=8 || Math.abs(p.getZ()-(plan.rooms[2].start+9))<=8
                            || Math.abs(p.getZ()-plan.bossDepth)<=11)) continue;
                    String variant=s.getPropertyKeys().contains(BlockHorizontal.FACING)?s.getValue(BlockHorizontal.FACING).getName():
                            s.getBlock()==LairDecor.GREY_CROWN?Integer.toString(s.getValue(LairDecor.CROWN_TILE)):"normal";
                    out.printf("%d,%d,%d,%s,%s,%d%n",p.getX(),p.getY(),p.getZ(),name,variant,s.getBlock().getMetaFromState(s));
                }
            }
        }
        NBTTagCompound old = new NBTTagCompound();
        old.setLong("Entrance", new BlockPos(0,64,0).toLong());
        old.setBoolean("VaultLayout", true);
        old.setInteger("RetiredFixturesPending",0);
        LairEntranceData lair = new LairEntranceData("test");
        lair.readFromNBT(old);
        require(lair.retiredFixturesPending == (LairEntranceData.FIRST_HUSK | LairEntranceData.FOURTH_HUSK)
                && lair.checkRetiredFixtures);
        lair.retiredFixturesPending = 0;
        lair.readFromNBT(lair.writeToNBT(new NBTTagCompound()));
        require(lair.retiredFixturesPending == 0 && !lair.checkRetiredFixtures);
        System.out.println("Grey fixtures: four rotations verified, existing geometry unchanged, render plan exported");
    }

    private static void checkSquadControl() {
        ByteBuf buffer=Unpooled.buffer();
        try {
            for (int action=0;action<=2;action++) {
                BestiaryProgressNetwork.SquadControl sent=new BestiaryProgressNetwork.SquadControl();
                sent.action=action;
                sent.toBytes(buffer.clear());
                BestiaryProgressNetwork.SquadControl received=new BestiaryProgressNetwork.SquadControl();
                received.fromBytes(buffer);
                require(received.action==action && !buffer.isReadable());
            }
            BestiaryProgressNetwork.SquadControl invalid=new BestiaryProgressNetwork.SquadControl();
            invalid.fromBytes(buffer.clear().writeShort(0));
            require(invalid.action==-1);
            for (boolean protect : new boolean[]{false,true}) {
                BestiaryProgressNetwork.SquadSnapshot sent=new BestiaryProgressNetwork.SquadSnapshot();
                sent.dimension=-1;
                sent.protection=protect;
                sent.entries=new SquadStatus.Entry[]{new SquadStatus.Entry(new java.util.UUID(3,7),1,0,1,5,8,10)};
                sent.toBytes(buffer.clear());
                BestiaryProgressNetwork.SquadSnapshot received=new BestiaryProgressNetwork.SquadSnapshot();
                received.fromBytes(buffer);
                require(received.dimension==-1 && received.protection==protect && received.entries.length==1
                        && received.entries[0].id.equals(sent.entries[0].id) && !buffer.isReadable());
            }
        } finally { buffer.release(); }
        System.out.println("Squad control packet and protection snapshots verified");
    }

    private static void checkHarpoonRecipes() throws Exception {
        String[] variants={"","_spruce","_birch","_jungle","_acacia","_dark_oak"};
        PlagueHarpoon harpoon=new PlagueHarpoon();
        harpoon.setRegistryName("necrocraft","plague_harpoon");
        ForgeRegistries.ITEMS.register(harpoon);
        InventoryCrafting grid=new InventoryCrafting(new Container() {
            @Override public boolean canInteractWith(EntityPlayer player) { return true; }
        },3,3);
        grid.setInventorySlotContents(2,new ItemStack(Items.IRON_INGOT));
        grid.setInventorySlotContents(5,new ItemStack(Items.IRON_INGOT));
        grid.setInventorySlotContents(6,new ItemStack(Items.STRING));
        for (int i=0;i<variants.length;i++) {
            String path="/assets/necrocraft/recipes/plague_harpoon"+variants[i]+".json";
            try (Reader in=new InputStreamReader(PlagueVaultCheck.class.getResourceAsStream(path),"UTF-8")) {
                ShapedOreRecipe recipe=ShapedOreRecipe.factory(new JsonContext("necrocraft"),new JsonParser().parse(in).getAsJsonObject());
                for (int a=0;a<variants.length;a++) for (int b=0;b<variants.length;b++) {
                    grid.setInventorySlotContents(4,new ItemStack(Blocks.PLANKS,1,a));
                    grid.setInventorySlotContents(7,new ItemStack(Blocks.PLANKS,1,b));
                    require(recipe.matches(grid,null)==(a==i && b==i));
                }
                ItemStack result=recipe.getCraftingResult(grid);
                require(result.getItem()==harpoon && PlagueHarpoon.wood(result)==i);
                result.setItemDamage(17);
                require(PlagueHarpoon.wood(new ItemStack(result.serializeNBT()))==i);
            }
        }
        System.out.println("Harpoon recipes: six woods, mixed planks rejected, variant survives a damaged stack round trip");
    }

    private static void checkHarpoonMotion() {
        Vec3d start=new Vec3d(0,64,0), goal=start.addVector(12,2,-4);
        double distance=start.distanceTo(goal);
        int duration=PlagueHarpoon.pullDuration(distance,false);
        require(duration<PlagueHarpoon.TICKS);
        require(PlagueHarpoon.pullDuration(1,false)==5 && PlagueHarpoon.pullDuration(50,false)>duration);
        require(PlagueHarpoon.pullPoint(start,goal,false,0,duration).equals(start));
        Vec3d previous=start;
        double previousSpeed=4;
        for (int tick=1;tick<=duration;tick++) {
            Vec3d point=PlagueHarpoon.pullPoint(start,goal,false,tick,duration);
            double speed=point.distanceTo(previous);
            require(speed>0 && speed<previousSpeed);
            previous=point;
            previousSpeed=speed;
        }
        require(previous.equals(goal));
        ByteBuf buffer=Unpooled.buffer();
        try {
            BestiaryProgressNetwork.HarpoonVisual launch=new BestiaryProgressNetwork.HarpoonVisual();
            launch.hand=1; launch.contact=goal; launch.flight=1; launch.duration=duration;
            launch.start=start; launch.goal=goal; launch.climb=true;
            launch.toBytes(buffer);
            BestiaryProgressNetwork.HarpoonVisual received=new BestiaryProgressNetwork.HarpoonVisual();
            received.fromBytes(buffer);
            require(received.contact.equals(goal) && received.start.equals(start) && received.goal.equals(goal)
                    && received.climb && received.duration==duration && received.flight==1 && !buffer.isReadable());
        } finally { buffer.release(); }
        System.out.println("Harpoon motion: rapid start, continuous deceleration, exact endpoint and synchronized path packet verified");
    }

    private static void checkInfectedSwamp() {
        InfectedSwamp biome=new InfectedSwamp();
        require("necrocraft:infected_swamp".equals(biome.getRegistryName().toString()));
        require(biome.getBaseHeight()<0 && biome.getWaterColorMultiplier()==0x629433);
        require(SwampBlocks.LOG.getDefaultState()==SwampBlocks.log(EnumFacing.Axis.Y));
        for(EnumFacing.Axis axis:EnumFacing.Axis.values()) {
            IBlockState state=SwampBlocks.log(axis);
            require(SwampBlocks.LOG.getStateFromMeta(SwampBlocks.LOG.getMetaFromState(state))==state);
            require(SwampBlocks.LOG.damageDropped(state)==0);
        }
        BlockPos base=new BlockPos(-32,63,48);
        net.minecraft.world.chunk.storage.ExtendedBlockStorage[] sections =
                new net.minecraft.world.chunk.storage.ExtendedBlockStorage[16];
        sections[3]=new net.minecraft.world.chunk.storage.ExtendedBlockStorage(48,true);
        sections[4]=new net.minecraft.world.chunk.storage.ExtendedBlockStorage(64,true);
        IBlockState sideways=SwampBlocks.log(EnumFacing.Axis.X);
        sections[3].set(4,14,4,SwampBlocks.ROOTS.getDefaultState());
        for(int y=63;y<=69;y++) sections[y>>4].set(4,y&15,4,sideways);
        sections[4].set(5,3,4,sideways);
        sections[4].set(6,3,4,sideways);
        byte[] biomes=new byte[256];
        java.util.Arrays.fill(biomes,(byte)47);
        require(SwampBlocks.repairTrunks(sections,biomes,(byte)47,63));
        require(sections[3].get(4,15,4)==SwampBlocks.LOG.getDefaultState());
        require(sections[4].get(4,5,4)==SwampBlocks.LOG.getDefaultState());
        require(sections[4].get(5,3,4)==sideways && sections[4].get(6,3,4)==sideways);
        require(!SwampBlocks.repairTrunks(sections,biomes,(byte)47,63));
        java.util.function.Function<BlockPos,IBlockState> pool=p->p.getY()>=63?Blocks.AIR.getDefaultState():
                p.getY()>=60?Blocks.WATER.getDefaultState():Blocks.DIRT.getDefaultState();
        int lootCocoons=0, broodCocoons=0, lamps=0, hangingLamps=0, vines=0;
        java.util.Set<Integer> cocoonLevels=new java.util.HashSet<>();
        boolean staggeredPair=false;
        for(int seed=0;seed<64;seed++) {
            java.util.Map<BlockPos,IBlockState> plan=InfectedSwamp.grove(pool,p->true,base,new java.util.Random(seed));
            require(plan.equals(InfectedSwamp.grove(pool,p->true,base,new java.util.Random(seed))));
            require(plan.get(base).getBlock()==SwampBlocks.LOG && plan.get(base.down()).getBlock()==SwampBlocks.LOG);
            require(SwampBlocks.ROOTS.getItemDropped(SwampBlocks.ROOTS.getDefaultState(),new java.util.Random(seed),0)
                    ==net.minecraft.init.Items.STICK);
            require(plan.get(base.up()).getBlock()==SwampBlocks.LOG);
            for(EnumFacing dir:EnumFacing.HORIZONTALS)
                require(plan.get(base.down().offset(dir,2)).getBlock()==SwampBlocks.MUDDY_ROOTS);
            require(!plan.containsKey(base.down(4)) && !plan.containsKey(base.add(5,-1,0)));
            java.util.Set<Integer> levelsOnTree=new java.util.HashSet<>();
            for(java.util.Map.Entry<BlockPos,IBlockState> entry:plan.entrySet()) {
                Block block=entry.getValue().getBlock();
                if(SwampCocoons.isCocoon(block)) {
                    levelsOnTree.add(entry.getKey().getY()-base.getY());
                    BlockPos anchor=entry.getKey().up();
                    require(plan.get(anchor).getBlock()==SwampCocoons.SILK);
                    while(plan.containsKey(anchor) && plan.get(anchor).getBlock()==SwampCocoons.SILK)
                        anchor=anchor.up();
                    require(plan.get(anchor).getBlock()==SwampBlocks.LOG);
                    require(!block.getTickRandomly());
                    if(block==SwampCocoons.LOOT) lootCocoons++;
                    else broodCocoons++;
                }
                if(block==LairDecor.PLAGUE_LAMP) {
                    IBlockState above=plan.get(entry.getKey().up());
                    if(above!=null && above.getBlock()==LairDecor.CHAIN) {
                        require(plan.get(entry.getKey().up(2)).getBlock()==SwampBlocks.LOG);
                        hangingLamps++;
                    } else {
                        require(plan.get(entry.getKey().down()).getBlock()==SwampBlocks.LOG);
                    }
                    require(entry.getValue().getLightValue()>0);
                    lamps++;
                }
                if(block==Blocks.VINE) vines++;
            }
            cocoonLevels.addAll(levelsOnTree);
            staggeredPair|=levelsOnTree.size()>1;
        }
        require(lootCocoons+broodCocoons>32 && lootCocoons>0 && broodCocoons>0 && lamps>16 && lamps<64);
        require(hangingLamps>0 && lamps>hangingLamps && vines>0);
        require(cocoonLevels.containsAll(java.util.Arrays.asList(2,3,4)) && staggeredPair);
        require(InfectedSwamp.grove(pool,p->p.getX()<=base.getX(),base,new java.util.Random(1)).isEmpty());
        require(InfectedSwamp.grove(p->p.equals(base.up())?Blocks.STONE.getDefaultState():pool.apply(p),
                p->true,base,new java.util.Random(1)).isEmpty());
        System.out.println("Swamp: 64 grove seeds, waterline islets, hanging cocoons, light and boundary checks verified.");
        require(SwampScenery.zone(base,p->true)==SwampScenery.Zone.DEEP);
        require(SwampScenery.zone(base,p->Math.abs(p.getX()-base.getX())<40)==SwampScenery.Zone.THICKET);
        require(SwampScenery.zone(base,p->p.getX()<=base.getX())==SwampScenery.Zone.EDGE);
        java.util.Map<BlockPos,IBlockState> heart=SwampScenery.heart(pool,p->true,base,new java.util.Random(17));
        require(heart.get(base.up(24)).getBlock()==SwampBlocks.TWIG);
        require(heart.get(base.up().offset(EnumFacing.EAST,2)).getBlock()==SwampBlocks.LOG);
        require(heart.values().stream().anyMatch(s->s.getBlock()==SwampBlocks.LEAVES));
        require(heart.get(base.down(3)).getBlock()==Blocks.COBBLESTONE);
        require(heart.values().stream().filter(s->SwampCocoons.isCocoon(s.getBlock())).count()==4);
        require(heart.entrySet().stream().filter(e->SwampCocoons.isCocoon(e.getValue().getBlock()))
                .map(e->e.getKey().getY()).distinct().count()==3);
        require(heart.values().stream().filter(s->s.getBlock()==LairDecor.PLAGUE_LAMP).count()==4);
        require(heart.values().stream().anyMatch(s->s.getBlock()==Blocks.STONEBRICK));
        require(heart.values().stream().anyMatch(s->s.getBlock()==LairDecor.CHAINED_SKELETON));
        require(SwampScenery.heart(pool,p->p.getZ()<=base.getZ(),base,new java.util.Random(17)).isEmpty());
        for(int z=-96;z<96;z++) {
            int lane=0;
            for(int x=-18;x<18;x++) if(SwampScenery.path(x,z,41L)) lane++;
            require(lane>=4);
        }
        for(int cx=-2;cx<=2;cx++) for(int cz=-2;cz<=2;cz++) {
            int candidates=0;
            for(int x=0;x<6;x++) for(int z=0;z<6;z++)
                if(SwampScenery.heartCandidate(6*cx+x,6*cz+z,41L)) candidates++;
            require(candidates==1);
        }
        InfectedSwamp.register(new net.minecraftforge.event.RegistryEvent.Register<>(
                new net.minecraft.util.ResourceLocation("minecraft","biomes"), ForgeRegistries.BIOMES));
        int id=net.minecraft.world.biome.Biome.getIdForBiome(InfectedSwamp.biome());
        require(id>0);
        net.minecraftforge.common.BiomeManager.BiomeEntry oldRate=new net.minecraftforge.common.BiomeManager.BiomeEntry(InfectedSwamp.biome(),5);
        net.minecraftforge.common.BiomeManager.addBiome(net.minecraftforge.common.BiomeManager.BiomeType.WARM,oldRate);
        int[] before=swampMapSize(id);
        net.minecraftforge.common.BiomeManager.removeBiome(net.minecraftforge.common.BiomeManager.BiomeType.WARM,oldRate);
        InfectedSwamp.enableGeneration();
        int[] after=swampMapSize(id);
        require(after[0]>before[0] && after[1]>before[1]);
        System.out.println("Swamp: map coverage "+before[0]+" -> "+after[0]+", interior "+before[1]+" -> "+after[1]
                +"; paths, zones and Heart layout verified.");
    }

    private static int[] swampMapSize(int id) {
        net.minecraft.world.gen.layer.IntCache.resetIntCache();
        int[] area=net.minecraft.world.gen.layer.GenLayer.initializeAllBiomeGenerators(
                58276331L,net.minecraft.world.WorldType.DEFAULT,null)[0].getInts(-384,-384,768,768);
        int swamp=0, interior=0;
        for(int z=12;z<756;z++) for(int x=12;x<756;x++) if(area[z*768+x]==id) {
            swamp++;
            if(area[z*768+x-12]==id && area[z*768+x+12]==id
                    && area[(z-12)*768+x]==id && area[(z+12)*768+x]==id) interior++;
        }
        return new int[]{swamp,interior};
    }

    public static void main(String[] args) throws Exception {
        require(PlagueLightTint.color(15 << 20) == 0xFFFFFF);
        for (int level = 3; level <= 15; level++) {
            int color = PlagueLightTint.color(level << 4);
            require(color < PlagueLightTint.color((level - 1) << 4));
            require((color & 0xFF00) == 0xFF00 && color == PlagueLightTint.color((15 << 20) | (level << 4)));
        }
        Bootstrap.register();
        LairDecor.registerTile();
        checkInfectedSwamp();
        checkGreyDecor();
        checkTamedQueenUnlock();
        checkStoneQueenApproach();
        checkAbyssRosterSave();
        checkAbyssPowerAndPads();
        checkSquadControl();
        checkHarpoonRecipes();
        checkHarpoonMotion();
        checkValveMotion();
        checkNests();
        checkFieldGuide();
        checkNecromancerModel();
        checkTower();
        checkSystem();
        checkBuried();
        require(!EntityShieldbearerSpider.shieldsOpen(EntityShieldbearerSpider.GUARD,8));
        require(!EntityShieldbearerSpider.shieldsOpen(EntityShieldbearerSpider.CLAW,5));
        require(EntityShieldbearerSpider.shieldsOpen(EntityShieldbearerSpider.CLAW,6));
        require(EntityShieldbearerSpider.shieldsOpen(EntityShieldbearerSpider.SHOVE,18));
        require(!EntityShieldbearerSpider.shieldsOpen(EntityShieldbearerSpider.SHOVE,20));
        require(EntityShieldbearerSpider.strikeCovers(1.37,2,0,1,3.1,.15,false));
        require(!EntityShieldbearerSpider.strikeCovers(1.37,2,0,1,2.45,.15,true));
        require(!EntityShieldbearerSpider.strikeCovers(0,4,0,1,3.1,.2,false));
        require(EntityBoulderSpider.inStrikeLane(.5,1.8,0,1,.4,.3));
        require(!EntityBoulderSpider.inStrikeLane(1.3,1.4,0,1,.4,.3));
        require(EntityBoulderSpider.inSlam(1.4,2.1,0,1,.3));
        require(!EntityBoulderSpider.inSlam(0,-1,0,1,.3));
        require(EntityHookSpider.validShotRange(36,2) && !EntityHookSpider.validShotRange(4,0));
        require(EntityHookSpider.validShotRange(25,0) && !EntityHookSpider.validShotRange(24.99,0));
        require(HookSpiderShot.isEscapeInput(HookSpiderShot.ESCAPE_INPUT | 1)
                && !HookSpiderShot.isEscapeInput(1) && !HookSpiderShot.isEscapeInput(-1));
        require(!EntityHookSpider.validShotRange(145,0) && !EntityHookSpider.validShotRange(36,5));
        require(EntityHookSpider.biteLane(.6,2,0,1,.2) && !EntityHookSpider.biteLane(.6,-2,0,1,.2));
        net.minecraft.util.math.Vec3d hammer=EntityHammerSpider.hammerContact(net.minecraft.util.math.Vec3d.ZERO,new net.minecraft.util.math.Vec3d(-1,0,0));
        require(Math.abs(hammer.x+19.0/16)<.00001 && Math.abs(hammer.z-7.65/16)<.00001);
        require(EntityHammerSpider.insideWave(1.7,.2,0,1.75,.2));
        require(!EntityHammerSpider.insideWave(2.0,.2,0,1.75,.2));
        require(!EntityHammerSpider.insideWave(0,1.2,0,1.75,.2));
        require(EntityDrillSpider.burrowRange(49,0) && !EntityDrillSpider.burrowRange(49,2));
        require(EntityDrillSpider.insideEruption(1.7,.1,0,.2) && !EntityDrillSpider.insideEruption(0,1.2,0,.2));
        require(EntityDrillSpider.frontal(0,3,0,1) && !EntityDrillSpider.frontal(2,0,0,1));
        require(EntityDrillSpider.pinchLane(.6,2,0,1,.2) && !EntityDrillSpider.pinchLane(.6,-2,0,1,.2));
        checkPipeConnections();
        require(LairDecor.PLAGUE_PIPE.getCollisionBoundingBox(LairDecor.PLAGUE_PIPE.getDefaultState(),null,BlockPos.ORIGIN)==Block.FULL_BLOCK_AABB);
        Class<QueenDungeonBuilder> type = QueenDungeonBuilder.class;
        Constructor<?> ctor = type.getDeclaredConstructor(BlockPos.class, EnumFacing.class, int.class, int.class, int.class, int.class);
        ctor.setAccessible(true);
        Method layout = type.getDeclaredMethod("plague"); layout.setAccessible(true);
        Field cellField = type.getDeclaredField("cells"); cellField.setAccessible(true);
        for (EnumFacing direction : EnumFacing.HORIZONTALS) for (int mirror=0; mirror<3; mirror++) {
            Object builder = ctor.newInstance(new BlockPos(20+16*mirror, 144, 20), direction, 30, 22, 66, -152);
            QueenDungeonBuilder.Plan plan = (QueenDungeonBuilder.Plan) layout.invoke(builder);
            IBlockState[] cells = (IBlockState[]) cellField.get(builder);
            require(plan.rooms.length == 4 && plan.entry.getY() == 145 && plan.home.getY() == 148);
            for (int x=-2;x<=1;x++) for (int y=1;y<=SpiderGate.HEIGHT;y++) require(get(cells,x,y,-129)==SpiderGate.BLOCK);
            require(plan.arena.maxY - plan.arena.minY == 23 && plan.arena.maxX - plan.arena.minX == (direction.getAxis() == EnumFacing.Axis.X ? 67 : 61));
            for (int z = -152; z <= 66; z++) {
                require(get(cells, 0, 0, z) != null);
                for (int y=1; y<=2 && z<66; y++) require(get(cells, 0, y, z) == null || get(cells,0,y,z) == SpiderGate.BLOCK
                        || get(cells,0,y,z) == LairDecor.PLAGUE_MOAT && y == 1 && z >= -117 && z <= -114
                        || get(cells,0,y,z) == LairDecor.OVERFLOW_CHANNEL && y == 1 && PlagueOverflow.channel(z+50)>=0
                        || z>0 && y<=PlagueArena.FLOOR && PlagueArena.deck(0,z-PlagueArena.CENTER)
                        || z>0 && y==1 && get(cells,0,y,z)==LairDecor.PLAGUE_PIT
                        || get(cells,0,y,z) == LairDecor.GALLERY_COCOON && y == 2 && (z == -96 || z == -90 || z == -84));
            }
            for (int i=0; i<plan.rooms.length; i++) {
                for (BlockPos spawn : plan.rooms[i].spawns) {
                    BlockPos d = spawn.subtract(new BlockPos(20+16*mirror, 144, 20));
                    EnumFacing right = direction.rotateY();
                    int x = d.getX()*right.getFrontOffsetX()+d.getZ()*right.getFrontOffsetZ();
                    int z = d.getX()*direction.getFrontOffsetX()+d.getZ()*direction.getFrontOffsetZ()-152;
                    require(get(cells,x,0,z) != null && get(cells,x,1,z) == null && get(cells,x,2,z) == null);
                }
            }
            int acid=0, lamps=0, sacs=0, moss=0;
            for (int z = -152; z <= 66; z++) for (int y = 0; y <= 22; y++) for (int x = -30; x <= 30; x++) {
                Block b=get(cells,x,y,z);
                require(b!=Blocks.WOOL && b!=Blocks.WATER && b!=Blocks.FLOWING_WATER && b!=Blocks.GLOWSTONE);
                if (b==LairDecor.PLAGUE_ACID) {
                    acid++;
                    require(y==1 && Math.abs(x)>=8 && get(cells,x,0,z)==LairDecor.PLAGUE_MOSS);
                    for (int[] step:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) require(get(cells,x+step[0],1,z+step[1]) != null);
                }
                if (b==LairDecor.PLAGUE_LAMP) { lamps++; require(get(cells,x,y+1,z)==LairDecor.CHAIN); }
                if (b==LairDecor.PLAGUE_SAC) sacs++;
                if (b==LairDecor.PLAGUE_MOSS) moss++;
            }
            if (!(acid>150 && lamps>65 && sacs>20 && moss>1000))
                throw new AssertionError("Old vault decor counts: acid="+acid+", lamps="+lamps+", sacs="+sacs+", moss="+moss);
            checkPipeLayout(cells);
            checkPump(plan, cells);
            checkIntegratedWaves(plan,cells);
            checkGallery(plan, cells);
            checkOssuary(plan,cells);
            checkOverflow(plan,cells);
            checkAcidTrajectory();
            checkScorpionAttacks();
            checkRespite(plan,cells,direction);
            checkRing(plan,cells);
            checkStory(cells,direction);
            checkHarpoon(plan,cells);
            System.out.printf("%s: %d acid cells, %d lamps, %d cocoons sections, %d mossy cobblestone blocks%n",direction,acid,lamps,sacs,moss);
            if (direction == EnumFacing.SOUTH && mirror == 0) {
                try (PrintWriter out = new PrintWriter("build/plague-puzzle-geometry.txt")) {
                    for (int z=0; z<=25; z++) {
                        for (int x=-15; x<=15; x++) {
                            Block b = get(cells,x,2,-128+z);
                            out.print(b == LairDecor.PLAGUE_PIPE ? 'p' : b == LairDecor.PLAGUE_VALVE ? 'v'
                                    : b == LairDecor.PLAGUE_OUTLET ? 'o' : b == SpiderGate.BLOCK ? 'g'
                                    : get(cells,x,1,-128+z) == LairDecor.PLAGUE_MOAT ? '~' : b == null ? '.' : '#');
                        }
                        out.println();
                    }
                }
                Block[] palette = {null, LairDecor.PLAGUE_BRICK, LairDecor.PLAGUE_MOSS, Blocks.OBSIDIAN, LairDecor.PLAGUE_LIGHT,
                        LairDecor.PLAGUE_LAMP, LairDecor.CHAIN, LairDecor.PLAGUE_ACID, LairDecor.PLAGUE_SAC, Blocks.WEB,
                        LairDecor.BONE_HEAP, LairDecor.CHAINED_SKELETON, LairDecor.BONES, LairDecor.PLAGUE_HUSK,
                        Blocks.BONE_BLOCK, Blocks.STONE, LairDecor.PLAGUE_PIT, Blocks.STONE_BRICK_STAIRS,
                        LairDecor.CAPTIVE_SLUMP, LairDecor.CAPTIVE_HANG, LairDecor.SEATED_REMAINS, LairDecor.DRIPSTONE,
                        LairDecor.DRIPSTONE_ROOT,LairDecor.HARPOON_ANCHOR};
                try (OutputStream out = new BufferedOutputStream(new FileOutputStream("build/plague-layout.bin"))) {
                    for (IBlockState state : cells) {
                        int index = java.util.Arrays.asList(palette).indexOf(state == null ? null : state.getBlock());
                        int story=java.util.Arrays.asList(LairDecor.STORY).indexOf(state == null ? null : state.getBlock());
                        out.write(index>=0 ? index : story>=0 ? 24+story : 1);
                    }
                }
            }
        }
    }

    private static void checkTamedQueenUnlock() throws Exception {
        Constructor<BestiaryProgress> constructor = BestiaryProgress.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        Class<?> storageClass = Class.forName(BestiaryProgress.class.getName() + "$Storage");
        Constructor<?> storageConstructor = storageClass.getDeclaredConstructor();
        storageConstructor.setAccessible(true);
        Object storage = storageConstructor.newInstance();
        Class<?> capability = net.minecraftforge.common.capabilities.Capability.class;
        Method write = storageClass.getDeclaredMethod("writeNBT", capability, BestiaryProgress.class, EnumFacing.class);
        Method read = storageClass.getDeclaredMethod("readNBT", capability, BestiaryProgress.class, EnumFacing.class, net.minecraft.nbt.NBTBase.class);
        write.setAccessible(true);
        read.setAccessible(true);
        for (ServantType type : ServantType.values()) {
            if (!type.isQueen()) continue;
            BestiaryProgress progress = constructor.newInstance();
            require(!progress.hasUnlocked(type.id) && !progress.hasTamedQueen(type.queenVariant));
            progress.queenTameAttempt(type.queenVariant, true);
            require(progress.hasUnlocked(type.id) && progress.hasTamedQueen(type.queenVariant));
            require(progress.queenTameChance(type.queenVariant) == 0 && !progress.snapshot().containsKey(type.id));
            require(progress.gainSoulExperience(type.id, 30));
            NBTTagCompound saved = (NBTTagCompound)write.invoke(storage, null, progress, null);
            BestiaryProgress restored = constructor.newInstance();
            read.invoke(storage, null, restored, null, saved);
            require(restored.hasUnlocked(type.id) && restored.hasTamedQueen(type.queenVariant));
            require(!restored.snapshot().containsKey(type.id) && restored.soul(type.id).experience() == 30);
            for (QueenVariant other : QueenVariant.values()) {
                if (other != type.queenVariant) require(!restored.hasUnlocked(other.soulId));
            }
        }
        System.out.println("Tamed Queens: zero-kill unlock, summon eligibility and soul progress verified after save/load for all four");
    }

    private static void checkStoneQueenApproach() {
        require(StoneQueenCombat.DORMANT_TOP < .6);
        for (int direction : new int[]{-1, 1}) {
            require(StoneQueenCombat.onDormantBack(direction * 2.40, 0, 0, true));
            require(StoneQueenCombat.onDormantBack(0, 0, direction * 2.40, true));
            require(!StoneQueenCombat.onDormantBack(direction * 2.75, 0, 0, true));
            require(!StoneQueenCombat.onDormantBack(0, .70, direction * 2.40, false));
        }
        require(!StoneQueenCombat.onDormantBack(0, 7, 0, true));
        require(!StoneQueenCombat.onDormantBack(2, 0, 2, true));
        StoneQueenCombat.WakeHold hold = new StoneQueenCombat.WakeHold();
        java.util.UUID rider = new java.util.UUID(1, 1);
        java.util.Set<java.util.UUID> standing = java.util.Collections.singleton(rider);
        for (int tick = 0; tick < 30; tick++) require(hold.update(standing, tick) == null);
        require(hold.update(java.util.Collections.emptySet(), 30) == null);
        for (int tick = 31; tick < 81; tick++) require(hold.update(standing, tick) == null);
        require(rider.equals(hold.update(standing, 81)));
        require(hold.update(standing, 140) == null);
        System.out.println("Stone Queen: 50 continuous ticks on the back required; leaving or unloading resets the hold");
    }

    private static void checkAbyssRosterSave() {
        NBTTagCompound bounds = new NBTTagCompound();
        bounds.setDouble("X1", 32);
        bounds.setDouble("Y1", 12);
        bounds.setDouble("Z1", 32);
        for (int arrived = 0; arrived <= 3; arrived++) {
            NBTTagList rooms = new NBTTagList();
            java.util.UUID active = new java.util.UUID(10, 20);
            for (int index = 0; index < 4; index++) {
                NBTTagCompound room = new NBTTagCompound();
                room.setLong("Gate", new BlockPos(0, 1, index + 10).toLong());
                room.setTag("Bounds", bounds.copy());
                NBTTagList pads = new NBTTagList();
                if (index < 3) pads.appendTag(new NBTTagLong(new BlockPos(2, 1, 2).toLong()));
                room.setTag("Pads", pads);
                if (index == 0) {
                    room.setBoolean("Started", true);
                    if (arrived > 0) room.setInteger("AbyssSpawned", arrived);
                    if (arrived == 2) {
                        NBTTagList enemies = new NBTTagList();
                        NBTTagCompound enemy = new NBTTagCompound();
                        enemy.setUniqueId("Id", active);
                        enemy.setLong("LastPosition", new BlockPos(2, 1, 2).toLong());
                        enemies.appendTag(enemy);
                        room.setTag("Enemies", enemies);
                    }
                }
                rooms.appendTag(room);
            }
            NBTTagCompound site = new NBTTagCompound();
            site.setString("Variant", "abyss");
            site.setLong("Home", new BlockPos(0, 0, 24).toLong());
            site.setTag("Bounds", bounds.copy());
            site.setTag("Arena", bounds.copy());
            site.setTag("Rooms", rooms);
            site.setInteger("AbyssLight", 0);
            NBTTagList sites = new NBTTagList();
            sites.appendTag(site);
            NBTTagCompound input = new NBTTagCompound();
            input.setTag("Sites", sites);
            QueenDungeons dungeon = new QueenDungeons("roster-test");
            dungeon.readFromNBT(input);
            NBTTagCompound restored = dungeon.writeToNBT(new NBTTagCompound()).getTagList("Sites", 10).getCompoundTagAt(0);
            NBTTagList restoredRooms = restored.getTagList("Rooms", 10);
            require(restoredRooms.tagCount() == 4 && restored.hasKey("AbyssLight"));
            NBTTagCompound firstRoom = restoredRooms.getCompoundTagAt(0);
            require(firstRoom.getInteger("AbyssSpawned") == arrived && firstRoom.getBoolean("Cleared") == (arrived == 3));
            NBTTagList enemies = firstRoom.getTagList("Enemies", 10);
            require(enemies.tagCount() == (arrived == 2 ? 1 : 0));
            if (arrived == 2) require(active.equals(enemies.getCompoundTagAt(0).getUniqueId("Id")));
            if (arrived == 2) {
                NBTTagCompound foyer = firstRoom.copy();
                foyer.setLong("Gate", new BlockPos(-2, 1, 3).toLong());
                NBTTagList pair = foyer.getTagList("Enemies", 10);
                NBTTagCompound partner = pair.getCompoundTagAt(0).copy();
                partner.setUniqueId("Id", new java.util.UUID(10,21));
                pair.appendTag(partner);
                foyer.setInteger("AbyssSpawned", 3);
                site.setTag("AbyssFoyer", foyer);
                dungeon.readFromNBT(input);
                NBTTagCompound restoredSite = dungeon.writeToNBT(new NBTTagCompound()).getTagList("Sites", 10).getCompoundTagAt(0);
                NBTTagCompound restoredFoyer = restoredSite.getCompoundTag("AbyssFoyer");
                require(!restoredFoyer.getBoolean("Cleared") && restoredFoyer.getInteger("AbyssSpawned") == 3
                        && restoredFoyer.getTagList("Enemies", 10).tagCount() == 2);

                NBTTagCompound third=partner.copy();
                third.setUniqueId("Id",new java.util.UUID(10,22));
                pair.appendTag(third);
                foyer.setInteger("AbyssWave",3);
                foyer.setInteger("AbyssSpawned",6);
                site.setInteger("BoulderProgress",0);
                NBTTagCompound puzzleState=new NBTTagCompound();
                puzzleState.setBoolean("BeamSolved",true);
                puzzleState.setInteger("RunesEntered",2);
                puzzleState.setInteger("FoundRunes",7);
                puzzleState.setInteger("FoyerSeals",7);
                site.setTag("AbyssPuzzles",puzzleState);
                dungeon.readFromNBT(input);
                restoredSite=dungeon.writeToNBT(new NBTTagCompound()).getTagList("Sites",10).getCompoundTagAt(0);
                restoredFoyer=restoredSite.getCompoundTag("AbyssFoyer");
                require(!restoredFoyer.getBoolean("Cleared") && restoredFoyer.getInteger("AbyssWave")==3
                        && restoredFoyer.getInteger("AbyssSpawned")==6 && restoredFoyer.getTagList("Enemies",10).tagCount()==3);
                require(restoredSite.getCompoundTag("AbyssPuzzles").equals(puzzleState));
            }
        }
        System.out.println("Abyss roster: legacy, between guardians, active guardian, final clear and generator room survive save/load");
    }
    private static void checkAbyssPowerAndPads() throws Exception {
        Class<QueenDungeonBuilder> type = QueenDungeonBuilder.class;
        Constructor<?> constructor = type.getDeclaredConstructor(BlockPos.class, EnumFacing.class, int.class, int.class, int.class, int.class);
        constructor.setAccessible(true);
        Method planMethod = type.getDeclaredMethod("abyss");
        planMethod.setAccessible(true);
        Method locate = type.getDeclaredMethod("locate", int.class, BlockPos.MutableBlockPos.class);
        locate.setAccessible(true);
        Field field = type.getDeclaredField("cells");
        field.setAccessible(true);
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            Object builder = constructor.newInstance(new BlockPos(12, 90, 43), facing, QueenDungeonBuilder.ABYSS_HALF_WIDTH,
                    QueenDungeonBuilder.ABYSS_HEIGHT, QueenDungeonBuilder.ABYSS_BACK, QueenDungeonBuilder.ABYSS_START);
            QueenDungeonBuilder.Plan plan = (QueenDungeonBuilder.Plan)planMethod.invoke(builder);
            IBlockState[] states = (IBlockState[])field.get(builder);
            java.util.Map<BlockPos,IBlockState> map = new java.util.HashMap<>();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int i = 0; i < states.length; i++) if (states[i] != null) {
                locate.invoke(builder, i, pos);
                map.put(pos.toImmutable(), states[i]);
            }
            require(map.get(plan.abyssFoyer.gate).getBlock() == SpiderGate.BLOCK);
            QueenDungeonBuilder.Room[] rooms = {plan.abyssFoyer, plan.rooms[0], plan.rooms[1], plan.rooms[2], plan.rooms[3]};
            for (QueenDungeonBuilder.Room room : rooms) {
                int safe = 0;
                for (BlockPos pad : room.spawns) {
                    if (!map.containsKey(pad.down())) continue;
                    boolean clear = true;
                    for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 1; y++) {
                        IBlockState block = map.get(pad.add(x,y,z));
                        if (block != null && block.getBlock() != Blocks.AIR) clear = false;
                    }
                    if (clear) safe++;
                }
                if (safe < 2) throw new AssertionError("Only " + safe + " clear pads at " + room.gate + " facing " + facing);
                require(Math.min(room.bounds.maxX-room.bounds.minX,room.bounds.maxZ-room.bounds.minZ)>=27);
            }
            AbyssLightRoom lights = new AbyssLightRoom(plan.rooms[3].gate, facing, 0, true);
            for (int i = 0; i < lights.circuits.length; i++) {
                BlockPos local = lights.circuits[i][0];
                BlockPos generator = SpiderLairLayout.at(lights.center,facing,local.getX(),local.getY()-1,local.getZ());
                require(map.get(generator).getBlock() == AbyssControls.GENERATOR);
                require(lights.generatorAt(generator, AbyssControls.GENERATOR) == i);
                require(lights.generatorAt(generator.up(), Blocks.LEVER) == i);
            }
            require(lights.start(0) == AbyssLightRoom.Start.WRONG);
            require(lights.start(2) == AbyssLightRoom.Start.STARTED && lights.start(0) == AbyssLightRoom.Start.STARTED);
            require(lights.start(1) == AbyssLightRoom.Start.STARTED && lights.complete());
            AbyssLightRoom defenseLights=new AbyssLightRoom(plan.rooms[3].gate,facing,0,true);
            AbyssGeneratorDefense defense= new AbyssGeneratorDefense(defenseLights);
            require(map.get(defense.generator()).getBlock()==AbyssControls.GENERATOR);
            require(map.get(defenseLights.worldPos(AbyssGeneratorDefense.SPARES)).getBlock()==Blocks.DROPPER);
            for (AbyssWiring.Cell cell:AbyssWiring.CELLS) {
                BlockPos wire=defenseLights.worldPos(cell.local());
                if (cell.kind==AbyssWiring.Kind.GENERATOR) {
                    require(wire.equals(defense.generator()));
                    continue;
                }
                require(map.get(wire).equals(AbyssWiring.initialState(cell,facing.rotateY(),facing)));
            }
            int clearPads=0;
            for (BlockPos pad:plan.rooms[3].spawns) {
                boolean clear=true;
                for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++) for (int y=0;y<=1;y++) {
                    IBlockState block=map.get(pad.add(x,y,z));
                    if (block!=null && block.getBlock()!=Blocks.AIR) clear=false;
                }
                if (clear) clearPads++;
            }
            require(clearPads==plan.rooms[3].spawns.length);
            checkAbyssPuzzleLayout(plan,facing,map);
        }
        AbyssLightRoom lights=new AbyssLightRoom(BlockPos.ORIGIN,EnumFacing.NORTH,0,true);
        AbyssGeneratorDefense defense=new AbyssGeneratorDefense(lights);
        require(!defense.repaired());
        checkAbyssWiring();
        int[] route=AbyssWiring.solutionGaps();
        int leak=AbyssWiring.gapForEdge("2,-1-2,0");
        require(defense.bridge(route[0])==AbyssGeneratorDefense.Bridge.OK
                && defense.bridge(route[0])==AbyssGeneratorDefense.Bridge.ALREADY);
        require(defense.bridge(leak)==AbyssGeneratorDefense.Bridge.SHORT && defense.bridgedCount()==1);
        AbyssGeneratorDefense partial=new AbyssGeneratorDefense(lights);
        partial.load(defense.save());
        require(partial.bridgedCount()==1 && !partial.repaired());
        require(defense.unbridge(route[0]) && !defense.unbridge(route[0]) && defense.bridgedCount()==0);
        for (int gap:route) require(defense.bridge(gap)==AbyssGeneratorDefense.Bridge.OK);
        require(defense.repaired() && defense.bridgedCount()==AbyssGeneratorDefense.LIMIT);
        AbyssGeneratorDefense legacy=new AbyssGeneratorDefense(lights);
        net.minecraft.nbt.NBTTagCompound old=new net.minecraft.nbt.NBTTagCompound();
        old.setInteger("RepairedMask",7);
        legacy.load(old);
        require(legacy.repaired());
        old.setInteger("RepairedMask",3);
        legacy.load(old);
        require(!legacy.repaired() && legacy.bridgedCount()==0);
        defense.running=true;
        require(defense.nextWave(true) && defense.wave==1 && !defense.nextWave(true));
        defense.spawned=1;
        defense.pausedUntil=60;
        defense.advance(59);
        require(defense.charge==0);
        for (int tick=60;tick<=210;tick+=20) defense.advance(tick);
        require(defense.charge==32 && !defense.nextWave(false) && defense.nextWave(true) && defense.wave==2);
        defense.spawned=2;
        AbyssGeneratorDefense restored=new AbyssGeneratorDefense(lights);
        restored.load(defense.save());
        require(restored.repaired() && restored.running && restored.charge==32 && restored.wave==2 && restored.spawned==2);
        for (int tick=220;tick<=360;tick+=20) restored.advance(tick);
        require(restored.charge==64 && restored.nextWave(true) && restored.wave==3 && !restored.done(true));
        restored.spawned=3;
        for (int tick=380;tick<=560;tick+=20) restored.advance(tick);
        require(!lights.complete() && !restored.done(false) && restored.done(true));
        System.out.println("Abyss: expanded halls, spawn pads, optics, rune save and generator chain verified in four orientations");
    }

    private static void checkAbyssWiring() {
        int solution=AbyssWiring.SOLUTION;
        AbyssWiring.State none=AbyssWiring.evaluate(0);
        require(!none.connected && !none.shorted);
        AbyssWiring.State done=AbyssWiring.evaluate(solution);
        require(done.connected && !done.shorted);
        int all=(1<<AbyssWiring.GAPS)-1, valid=0, shorts=0;
        for (int mask=0;mask<=all;mask++) {
            AbyssWiring.State state=AbyssWiring.evaluate(mask);
            if (state.shorted) shorts++;
            if (state.connected && !state.shorted) {
                valid++;
                require((mask&solution)==solution);
            }
        }
        require(valid>1 && shorts>valid);
        require(Integer.bitCount(solution)==AbyssGeneratorDefense.LIMIT && AbyssGeneratorDefense.LIMIT>=8);
        require(AbyssWiring.gapForEdge("0,0-1,0")==-1 && AbyssWiring.gapForEdge("1,0-2,0")==-1);
        System.out.println("Wiring: "+AbyssWiring.GAPS+" breaks, one route of "+AbyssGeneratorDefense.LIMIT+" connectors, "
                +shorts+" shorting layouts, every valid layout contains the route.");
    }

    private static void checkAbyssPuzzleLayout(QueenDungeonBuilder.Plan plan,EnumFacing facing,java.util.Map<BlockPos,IBlockState> map) {
        BlockPos mirrorGate=plan.rooms[AbyssRoomPuzzles.MIRROR_HALL].gate;
        BlockPos runeGate=plan.rooms[AbyssRoomPuzzles.RUNE_HALL].gate;
        BlockPos origin=mirrorGate.down().offset(facing.rotateY(),-SpiderLairLayout.gateX(false));
        BlockPos hammerGate=plan.rooms[AbyssRoomPuzzles.LAMP_HALL].gate;
        BlockPos hammerOrigin=hammerGate.down().offset(facing.rotateY(),-SpiderLairLayout.gateX(false));
        AbyssRoomPuzzles.Optics optics=AbyssRoomPuzzles.EXPANDED;
        int beams=optics.sources.length;
        BlockPos[] sources=new BlockPos[beams], sinks=new BlockPos[beams];
        EnumFacing[] dirs=new EnumFacing[beams];
        for (int i=0;i<beams;i++) {
            sources[i]=atAbyss(origin,facing,optics.sources[i]);
            sinks[i]=atAbyss(origin,facing,optics.receivers[i]);
            dirs[i]=AbyssRoomPuzzles.direction(facing,optics.sourceFacing[i]);
            require(map.get(sources[i]).getBlock()==AbyssPuzzleFixtures.SOURCE
                    && map.get(sources[i]).getValue(BlockHorizontal.FACING)==dirs[i]);
            require(map.get(sinks[i]).getBlock()==AbyssPuzzleFixtures.RECEIVER
                    && map.get(sinks[i]).getValue(BlockHorizontal.FACING)==AbyssRoomPuzzles.direction(facing,optics.receiverFacing[i]));
        }
        BlockPos[] mirrors=new BlockPos[optics.mirrors.length];
        for (int i=0;i<mirrors.length;i++) {
            mirrors[i]=atAbyss(origin,facing,optics.mirrors[i]);
            require(map.get(mirrors[i]).getBlock()==AbyssPuzzleFixtures.MIRROR);
            for (int j=0;j<i;j++) require(!mirrors[i].equals(mirrors[j]));
        }
        require(beams==2 && mirrors.length==14);
        require(!beamsSolved(map,optics,sources,sinks,dirs));
        for (int i=0;i<beams;i++) require(!reaches(map,optics,sources[i],sinks[i],dirs[i],i));
        IBlockState[] scrambled=new IBlockState[mirrors.length];
        for (int i=0;i<mirrors.length;i++) scrambled[i]=map.get(mirrors[i]);
        for (int i=0;i<mirrors.length;i++) if (optics.solution[i]!=null)
            map.put(mirrors[i],AbyssPuzzleFixtures.optic(AbyssPuzzleFixtures.MIRROR,AbyssRoomPuzzles.direction(facing,optics.solution[i])));
        require(beamsSolved(map,optics,sources,sinks,dirs));
        BlockPos interruption=sources[0].offset(dirs[0],2);
        require(AbyssPuzzleFixtures.trace(sources[0],dirs[0],p->p.equals(interruption)?Blocks.STONE.getDefaultState():
                map.getOrDefault(p,Blocks.AIR.getDefaultState())).receiver==null);
        for (int i=0;i<mirrors.length;i++) {
            IBlockState right=map.get(mirrors[i]);
            for (int turn=1;turn<4;turn++) {
                IBlockState wrong=right;
                for (int k=0;k<turn;k++) wrong=wrong.withProperty(BlockHorizontal.FACING,wrong.getValue(BlockHorizontal.FACING).rotateY());
                map.put(mirrors[i],wrong);
                boolean solved=beamsSolved(map,optics,sources,sinks,dirs);
                require(optics.solution[i]==null?solved:!solved);
            }
            map.put(mirrors[i],right);
        }
        for (int i=0;i<mirrors.length;i++) map.put(mirrors[i],scrambled[i]);
        for (int i=0;i<AbyssRoomPuzzles.LAMPS.length;i++) {
            IBlockState lamp=map.get(atAbyss(hammerOrigin,facing,AbyssRoomPuzzles.LAMPS[i]));
            require(lamp!=null && lamp.getBlock()==LairDecor.GREY_CAGE);
        }
        require(map.get(atAbyss(hammerOrigin,facing,AbyssRoomPuzzles.LAMP_TABLET)).equals(AbyssPuzzleFixtures.rune(10)));
        int[] solved=new int[]{0};
        checkLamps(plan.home,solved);
        require(AbyssRoomPuzzles.LEGACY.mirrors.length==3 && AbyssRoomPuzzles.LEGACY.turns[0]==3);
        BlockPos runeOrigin=runeGate.down().offset(facing.rotateY(),-SpiderLairLayout.gateX(false));
        BlockPos foyerOrigin=plan.abyssFoyer.gate.down().offset(facing.rotateY(),-SpiderLairLayout.gateX(false));
        BlockPos lever=atAbyss(runeOrigin,facing,AbyssBoulderRoom.WIDE_SWITCH);
        require(map.get(lever.offset(facing.getOpposite())).isFullCube());
        for (int i=0;i<3;i++) {
            require(map.get(atAbyss(runeOrigin,facing,AbyssRoomPuzzles.CLUES[i])).equals(AbyssPuzzleFixtures.rune(0)));
            require(map.get(atAbyss(runeOrigin,facing,AbyssRoomPuzzles.CLUES[i].add(0,0,1))).equals(AbyssPuzzleFixtures.rune(7+i)));
            require(map.get(atAbyss(runeOrigin,facing,AbyssRoomPuzzles.KEYS[i])).equals(AbyssPuzzleFixtures.rune(i+1)));
            require(map.get(atAbyss(foyerOrigin,facing,AbyssRoomPuzzles.SEALS[i])).equals(AbyssPuzzleFixtures.rune(i+1)));
        }
        int wins=0;
        for (int a=0;a<3;a++) for (int b=0;b<3;b++) for (int c=0;c<3;c++) {
            AbyssRoomPuzzles puzzle=new AbyssRoomPuzzles(plan.home,facing,mirrorGate,hammerGate,runeGate,plan.abyssFoyer.gate);
            puzzle.acceptRune(a);
            AbyssRoomPuzzles loaded=new AbyssRoomPuzzles(plan.home,facing,mirrorGate,hammerGate,runeGate,plan.abyssFoyer.gate);
            loaded.load(puzzle.save());
            require(loaded.runesEntered==puzzle.runesEntered);
            loaded.acceptRune(b);
            loaded.acceptRune(c);
            require(!loaded.runeSolved());
            loaded.acceptRune(c);
            loaded.acceptRune(b);
            loaded.acceptRune(a);
            if (loaded.runeSolved()) wins++;
        }
        require(wins==1);
        for (int n=0;n<300;n++) {
            BlockPos at=plan.home.add(n*11,n%7,n*5);
            int[] seq=AbyssRoomPuzzles.sealSequence(at);
            require(seq.length==AbyssRoomPuzzles.SEQUENCE);
            int used=0;
            for (int i=0;i<seq.length;i++) {
                require(seq[i]>=0 && seq[i]<AbyssRoomPuzzles.SEAL_SPOTS.length);
                used|=1<<seq[i];
                if (i>=2) require(!(seq[i]==seq[i-1] && seq[i]==seq[i-2]));
            }
            require(used==15 && java.util.Arrays.equals(seq,AbyssRoomPuzzles.sealSequence(at)));
        }
        AbyssRoomPuzzles fresh=new AbyssRoomPuzzles(plan.home,facing,mirrorGate,hammerGate,runeGate,plan.abyssFoyer.gate);
        require(fresh.expanded() && !fresh.sealsReady() && fresh.runeSteps()==6 && fresh.sealSpots().length==4);
        net.minecraft.nbt.NBTTagCompound progress=fresh.save();
        progress.setInteger("SealProgress",AbyssRoomPuzzles.SEQUENCE);
        AbyssRoomPuzzles done=new AbyssRoomPuzzles(plan.home,facing,mirrorGate,hammerGate,runeGate,plan.abyssFoyer.gate);
        done.load(progress);
        require(done.sealsReady() && done.sealProgress()==AbyssRoomPuzzles.SEQUENCE);
        net.minecraft.nbt.NBTTagCompound legacyTag=new net.minecraft.nbt.NBTTagCompound();
        legacyTag.setInteger("FoyerSeals",7);
        legacyTag.setInteger("RunesEntered",3);
        legacyTag.setInteger("FoundRunes",7);
        AbyssRoomPuzzles legacy=new AbyssRoomPuzzles(plan.home,facing,mirrorGate,hammerGate,runeGate,plan.abyssFoyer.gate);
        legacy.load(legacyTag);
        require(!legacy.expanded() && legacy.sealsReady() && legacy.runeSolved() && legacy.runeSteps()==3);
    }

    private static boolean reaches(java.util.Map<BlockPos,IBlockState> map,AbyssRoomPuzzles.Optics optics,BlockPos source,BlockPos sink,EnumFacing dir,int beam) {
        AbyssPuzzleFixtures.Trace trace=AbyssPuzzleFixtures.trace(source,dir,p->map.getOrDefault(p,Blocks.AIR.getDefaultState()));
        return sink.equals(trace.receiver) && trace.turns==optics.turns[beam];
    }

    private static boolean beamsSolved(java.util.Map<BlockPos,IBlockState> map,AbyssRoomPuzzles.Optics optics,BlockPos[] sources,BlockPos[] sinks,EnumFacing[] dirs) {
        for (int i=0;i<sources.length;i++) if (!reaches(map,optics,sources[i],sinks[i],dirs[i],i)) return false;
        return true;
    }

    private static void checkLamps(BlockPos home,int[] unused) {
        int unsolvable=0;
        for (int n=0;n<400;n++) {
            BlockPos at=home.add(n*7,n%5,n*13);
            int mask=AbyssRoomPuzzles.initialLamps(at);
            require(mask!=AbyssRoomPuzzles.LAMP_ALL && Integer.bitCount(mask)>=6 && Integer.bitCount(mask)<=14);
            int best=99;
            for (int moves=0;moves<65536;moves++) {
                int state=mask;
                for (int i=0;i<16;i++) if ((moves>>i&1)!=0) state=AbyssRoomPuzzles.flip(state,i);
                if (state==AbyssRoomPuzzles.LAMP_ALL) best=Math.min(best,Integer.bitCount(moves));
            }
            if (best==99) unsolvable++;
            else require(best>=2 && best<=4 && best==AbyssRoomPuzzles.minimumMoves(mask));
            // a slam is a real move, so the board stays solvable
            int shocked=AbyssRoomPuzzles.flip(mask,n%16);
            boolean fine=false;
            for (int moves=0;moves<65536 && !fine;moves++) {
                int state=shocked;
                for (int i=0;i<16;i++) if ((moves>>i&1)!=0) state=AbyssRoomPuzzles.flip(state,i);
                fine=state==AbyssRoomPuzzles.LAMP_ALL;
            }
            require(fine);
        }
        require(unsolvable==0);
        // The hint walks the board to the solved state in the fewest presses.
        for (int n=0;n<60;n++) {
            int hinted=AbyssRoomPuzzles.initialLamps(home.add(n*11,0,n*3));
            int presses=0;
            while (hinted!=AbyssRoomPuzzles.LAMP_ALL) {
                int next=AbyssRoomPuzzles.nextPress(hinted);
                require(next>=0 && next<16 && AbyssRoomPuzzles.minimumMoves(AbyssRoomPuzzles.flip(hinted,next))<AbyssRoomPuzzles.minimumMoves(hinted));
                hinted=AbyssRoomPuzzles.flip(hinted,next);
                require(++presses<=4);
            }
        }
        require(AbyssRoomPuzzles.nextPress(AbyssRoomPuzzles.LAMP_ALL)==-1);
        BlockPos gate=new BlockPos(0,70,0);
        AbyssRoomPuzzles puzzle=new AbyssRoomPuzzles(home,EnumFacing.NORTH,gate,gate,gate,gate);
        require(puzzle.hasLamps() && !puzzle.lampsDone());
        net.minecraft.nbt.NBTTagCompound tag=puzzle.save();
        AbyssRoomPuzzles loaded=new AbyssRoomPuzzles(home,EnumFacing.NORTH,gate,gate,gate,gate);
        loaded.load(tag);
        require(loaded.expanded() && loaded.lampMask()==puzzle.lampMask() && !loaded.lampsDone());
        net.minecraft.nbt.NBTTagCompound old=new net.minecraft.nbt.NBTTagCompound();
        loaded.load(old);
        require(!loaded.expanded() && loaded.lampsDone() && !loaded.hasLamps() && loaded.optics()==AbyssRoomPuzzles.LEGACY);
        // hammer slams no longer change the lamps
        net.minecraft.util.math.Vec3d impact=new net.minecraft.util.math.Vec3d(
                puzzle.lampPos(5).getX()+.5,puzzle.lampPos(5).getY(),puzzle.lampPos(5).getZ()+.5);
        int before=puzzle.lampMask();
        require(puzzle.shock(impact,1000)==-1 && puzzle.lampMask()==before);
        // walking the board to the solved state
        int mask=puzzle.lampMask();
        for (int moves=0;moves<65536;moves++) {
            int state=mask;
            for (int i=0;i<16;i++) if ((moves>>i&1)!=0) state=AbyssRoomPuzzles.flip(state,i);
            if (state!=AbyssRoomPuzzles.LAMP_ALL) continue;
            for (int i=0;i<16;i++) if ((moves>>i&1)!=0) puzzle.pressLamp(i);
            break;
        }
        require(puzzle.lampsDone() && puzzle.lampMask()==AbyssRoomPuzzles.LAMP_ALL);
    }
    private static BlockPos atAbyss(BlockPos origin,EnumFacing facing,BlockPos local) {
        return SpiderLairLayout.at(origin,facing,local.getX(),local.getY(),local.getZ());
    }

    static Block get(IBlockState[] cells,int x,int y,int z) {
        IBlockState s=state(cells,x,y,z);
        return s==null?null:s.getBlock();
    }
    static IBlockState state(IBlockState[] cells,int x,int y,int z) { return cells[((z+152)*23+y)*61+x+30]; }

    private static void checkRing(QueenDungeonBuilder.Plan plan,IBlockState[] cells) {
        PlagueArena ring=plan.plagueArena;
        require(ring.at(0,4,0).equals(plan.home));
        for (int z=4;z<66;z++) for (int x=-29;x<=29;x++) {
            int dz=z-PlagueArena.CENTER;
            boolean deck=PlagueArena.deck(x,dz);
            require(ring.pit(ring.at(x,1,dz))!=deck);
            require(get(cells,x,1,z)==LairDecor.PLAGUE_PIT || deck);
            if (deck) require(get(cells,x,3,z)!=null && get(cells,x,4,z)==null);
        }
        for (int z=1;z<=3;z++) {
            require(get(cells,0,z,z)==Blocks.STONE_BRICK_STAIRS);
            for (int s:new int[]{-1,1}) require(get(cells,s*5,3,z)==Blocks.OBSIDIAN);
        }
        for(int s:new int[]{-1,1}) {
            int at=PlagueArena.CENTER+s*PlagueArena.WALL_SHIFT;
            require(get(cells,PlagueArena.WALL_X,PlagueArena.WALL_Y-1,at)==LairDecor.PLAGUE_LIGHT);
            require(get(cells,PlagueArena.WALL_X,PlagueArena.WALL_Y,at)==null);
            net.minecraft.util.math.Vec3d start=ring.feet(0,4,0), last=start;
            for(int t=1;t<=360;t++) {
                net.minecraft.util.math.Vec3d step=PlagueArena.flight(start,ring.wall(s),t/360D,3.4);
                require(step.squareDistanceTo(last)<.032 && step.y+3.2<plan.arena.maxY && step.y>=start.y);
                last=step;
            }
            require(last.squareDistanceTo(ring.wall(s))<.000001);
        }
        require(PlagueWallFight.wave(1)==1 && PlagueWallFight.wave(2)==2 && PlagueWallFight.wave(3)==3);
        require(PlagueWallFight.parasites(1)==2 && PlagueWallFight.parasites(2)==3 && PlagueWallFight.parasites(3)==4);
        require(PlagueWallFight.arrows(1)==3 && PlagueWallFight.arrows(10)==6);
        System.out.println("Ring: round deck, acid exclusions, stair approach, wall stations and sampled motion verified.");
    }

    private static void checkStory(IBlockState[] cells,EnumFacing forward) {
        int[] fronts={-128,-102,-76,-50}, edges={15,17,19,21};
        for (int i=0;i<fronts.length;i++) {
            IBlockState chapter=state(cells,1-edges[i],3,fronts[i]+11);
            require(chapter.getBlock()==LairDecor.STORY[i+1] && chapter.getValue(BlockHorizontal.FACING)==forward.rotateY());
            require(!chapter.getPropertyKeys().contains(LairDecor.MURAL_STATE));
        }
        require(get(cells,13,3,-141)==LairDecor.STORY[0] && get(cells,-10,5,1)==LairDecor.STORY[8]);
        require(get(cells,9,3,-2)==LairDecor.STORY[6] && get(cells,13,3,-2)==LairDecor.STORY[7]);
        IBlockState seated=state(cells,-6,1,-5);
        require(seated.getBlock()==LairDecor.SEATED_REMAINS && seated.getValue(BlockHorizontal.FACING)==forward.getOpposite());
        require(seated.getBlock().hasTileEntity(seated) && seated.getCollisionBoundingBox(null,BlockPos.ORIGIN)==null);
        require(get(cells,-11,2,-146)==LairDecor.CAPTIVE_HANG && get(cells,11,2,-146)==LairDecor.CAPTIVE_SLUMP);
        require(get(cells,-14,19,26)==LairDecor.DRIPSTONE && get(cells,-14,21,26)==LairDecor.DRIPSTONE_ROOT);
        System.out.println("Story: seven areas, separate murals, seated remains, captive variants and hanging spikes verified.");
    }

    private static void checkHarpoon(QueenDungeonBuilder.Plan plan,IBlockState[] cells) {
        PlagueArena ring=plan.plagueArena;
        int anchors=0;
        for (int z=1;z<66;z++) for(int x=-29;x<=29;x++) {
            int dz=z-PlagueArena.CENTER;
            boolean anchor=get(cells,x,3,z)==LairDecor.HARPOON_ANCHOR;
            require(anchor==ring.anchor(ring.at(x,3,dz)));
            if (!anchor) continue;
            anchors++;
            require(get(cells,x,4,z)==null && get(cells,x,5,z)==null);
            for (int[] n:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                int nx=x+n[0], nz=z+n[1];
                if (get(cells,nx,1,nz)!=LairDecor.PLAGUE_PIT) continue;
                Vec3d start=new Vec3d(nx+.5,1,nz+.5), goal=new Vec3d(x+.5,4.02,z+.5), last=start;
                for (int tick=1;tick<=PlagueHarpoon.TICKS;tick++) {
                    Vec3d next=PlagueHarpoon.point(start,goal,tick);
                    require(next.squareDistanceTo(last)<.7 && next.y>=1 && next.y<5);
                    if (next.squareDistanceTo(new Vec3d(start.x,next.y,start.z))>=.19*.19) require(next.y>=4);
                    last=next;
                }
                require(last.squareDistanceTo(goal)<1e-9);
            }
        }
        require(anchors>=25);
        System.out.printf("Harpoon: %d same-ring sockets with clear landings and sampled pull curves.%n",anchors);
    }

    private static void checkRespite(QueenDungeonBuilder.Plan plan,IBlockState[] cells,EnumFacing forward) {
        BlockPos source=plan.respite;
        BlockPos inside=source.offset(forward.getOpposite(),8).down(), arena=source.offset(forward).down();
        require(!plan.arena.contains(new net.minecraft.util.math.Vec3d(inside).addVector(.5,.1,.5)));
        require(plan.arena.contains(new net.minecraft.util.math.Vec3d(arena).addVector(.5,.1,.5)));
        require(QueenDungeons.respiteDepth(source,forward,inside.getX()+.5,inside.getZ()+.5)==8);
        require(QueenDungeons.respiteDepth(source,forward,arena.getX()+.5,arena.getZ()+.5)==-1);
        for (int z=-24;z<=0;z++) for (int x=-3;x<=3;x++) {
            require(get(cells,x,0,z)!=null && get(cells,x,1,z)==null && get(cells,x,2,z)==null);
        }
        for (int side:new int[]{-1,1}) {
            require(get(cells,side*12,3,-19)==LairDecor.PLAGUE_LAMP);
            require(get(cells,side*16,1,-17)==LairDecor.PLAGUE_CRACKED);
            for (int n=7;n<=15;n++) require(get(cells,side*n,1,-17)==null && get(cells,side*n,2,-17)==null);
            require(get(cells,side*4,5,-3)==LairDecor.CHAIN && get(cells,side*4,4,-3)==null);
        }
        require(get(cells,12,4,-8)==LairDecor.PLAGUE_HUSK && get(cells,12,2,-8)==null);
        require(get(cells,15,1,-9)==Blocks.BONE_BLOCK);
        int husk=0;
        for (int z=-24;z<0;z++) for (int x=-17;x<=17;x++) for (int y=1;y<15;y++) {
            Block b=get(cells,x,y,z);
            require(b!=LairDecor.PLAGUE_ACID && b!=LairDecor.OVERFLOW_CHANNEL);
            if (b==LairDecor.PLAGUE_HUSK) husk++;
        }
        require(husk>=50);
        System.out.println("Respite: walkable center and niches, hollow husk, dry volume and arena boundary verified.");
    }

    private static void checkIntegratedWaves(QueenDungeonBuilder.Plan plan,IBlockState[] cells) {
        int[] origins={-150,-128,-102,-76,-50};
        PlagueSpiderWave.Kind[] kinds=PlagueSpiderWave.Kind.values();
        require(kinds.length==5);
        for(int i=0;i<kinds.length;i++) {
            require(kinds[i].afterPuzzle==(i!=0));
            PlagueSpiderWave wave=new PlagueSpiderWave(kinds[i],BlockPos.ORIGIN,EnumFacing.SOUTH,plan.arena);
            if(kinds[i]==PlagueSpiderWave.Kind.GALLERY) {
                require(wave.done() && wave.roundLimit(3)==0 && wave.nextSpawnRound(1,0,false)==0);
                java.util.UUID oldEnemy=java.util.UUID.randomUUID(), trap=java.util.UUID.randomUUID();
                NBTTagCompound old=new NBTTagCompound(), enemyRow=new NBTTagCompound(), trapRow=new NBTTagCompound();
                old.setInteger("Issued",6);
                old.setInteger("Round",3);
                enemyRow.setUniqueId("Id",oldEnemy);
                trapRow.setUniqueId("Id",trap);
                trapRow.setBoolean("Trap",true);
                NBTTagList living=new NBTTagList();
                living.appendTag(enemyRow);
                living.appendTag(trapRow);
                old.setTag("Living",living);
                wave.read(old);
                require(wave.done() && !wave.tracks(oldEnemy) && wave.tracks(trap));
                wave.read(wave.write());
                require(wave.done() && wave.tracks(trap));
                continue;
            }
            boolean overflow=kinds[i]==PlagueSpiderWave.Kind.OVERFLOW;
            int[] limits=overflow?new int[]{2,4,7}:new int[]{1,3,6};
            PlagueSpiderWave.Kind[] order=overflow?new PlagueSpiderWave.Kind[]{kinds[0],kinds[2],kinds[1],kinds[3],kinds[4],kinds[4],kinds[4]}:null;
            int slot=0;
            for(int round=1;round<=3;round++) {
                int limit=limits[round-1];
                require(wave.roundLimit(round)==limit);
                for(;slot<limit;slot++) {
                    require(wave.nextSpawnRound(round,slot,true)==round);
                    require(wave.memberKind(slot)==(overflow?order[slot]:kinds[i]));
                }
                require(wave.nextSpawnRound(round,limit,true)==0);
                require(wave.nextSpawnRound(round,limit,false)==(round==3?0:round+1));
            }
            NBTTagCompound old=new NBTTagCompound();
            old.setBoolean("CurrentKinds",true);
            old.setBoolean("MixedOverflow",true);
            old.setInteger("Issued",kinds[i].oldCount);
            wave.read(old);
            require(wave.done() && wave.write().getInteger("Issued")==limits[2]);
            java.util.UUID survivor=java.util.UUID.randomUUID();
            NBTTagCompound member=new NBTTagCompound();
            member.setUniqueId("Id",survivor);
            NBTTagList living=new NBTTagList();
            living.appendTag(member);
            old.setTag("Living",living);
            wave.read(old);
            require(!wave.done() && wave.tracks(survivor) && wave.write().getInteger("Round")==3);
            NBTTagCompound active=wave.write();
            active.setLong("NextArrival",123L);
            wave.read(active);
            require(wave.tracks(survivor) && wave.write().equals(active));
            if(overflow) {
                require(wave.roundLimit(3)==6 && wave.memberKind(5)==kinds[4]);
                NBTTagCompound finale=new NBTTagCompound();
                finale.setBoolean("MixedOverflow",true);
                finale.setBoolean("ScorpionFinale",true);
                finale.setInteger("Issued",6);
                finale.setInteger("Round",3);
                wave.read(finale);
                require(!wave.done() && wave.memberKind(6)==kinds[4]);
                finale.setInteger("Issued",7);
                wave.read(finale);
                require(wave.done());
            }
            int clear=0;
            for(int[] pad:i==4?PlagueSpiderWave.OVERFLOW_PADS:PlagueSpiderWave.PADS) {
                int x=pad[0],z=origins[i]+pad[1];
                IBlockState floor=state(cells,x,0,z);
                boolean safe=floor!=null && floor.isFullCube();
                for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) for(int y=1;y<=2;y++)
                    safe &= get(cells,x+dx,y,z+dz)==null;
                if(safe) clear++;
            }
            if(clear<PlagueSpiderWave.ROUNDS) throw new AssertionError(kinds[i]+" clear pads: "+clear);
        }
    }

    private static void checkAcidTrajectory() {
        require(EntityParasiteSpider.strongHit(5F) && !EntityParasiteSpider.strongHit(4.99F));
        int pulses=0;
        for(int tick=0;tick<=EntityParasiteSpider.LATCH_TICKS;tick++) if(EntityParasiteSpider.drainTick(tick)) pulses++;
        require(pulses==4 && !EntityParasiteSpider.drainTick(EntityParasiteSpider.LATCH_TICKS));
        require(EntityParasiteSpider.wallImpact(.19,.01,true,true,1));
        require(EntityParasiteSpider.wallImpact(.16,.02,false,true,0));
        require(!EntityParasiteSpider.wallImpact(.19,.01,true,false,2));
        require(!EntityParasiteSpider.wallImpact(.02,.01,false,true,0));
        net.minecraft.util.math.Vec3d mouth=new net.minecraft.util.math.Vec3d(1.7,1.43,-2.0);
        for(int ticks=4;ticks<=11;ticks++) for(int angle=0;angle<360;angle+=15) {
            double rad=Math.toRadians(angle);
            net.minecraft.util.math.Vec3d target=new net.minecraft.util.math.Vec3d(Math.cos(rad)*9,1.14,Math.sin(rad)*9);
            net.minecraft.util.math.Vec3d launch=EntityAcidSpider.launchVelocity(mouth,target,ticks);
            require(EntityAcidSpider.trajectory(mouth,launch,ticks).squareDistanceTo(target)<1.e-12);
            double middle=mouth.y+(target.y-mouth.y)*(ticks/2)/(double)ticks;
            require(EntityAcidSpider.trajectory(mouth,launch,ticks/2).y>middle);
        }
        require(EntityAcidSpider.critical(7F,32F) && !EntityAcidSpider.critical(7.1F,32F));
        net.minecraft.util.math.Vec3d forward=SpiderAim.lead(mouth,new net.minecraft.util.math.Vec3d(.23,0,-.15),5);
        require(forward.squareDistanceTo(mouth.addVector(1.15,0,-.75))<1.e-12);
        require(SpiderAim.lead(mouth,new net.minecraft.util.math.Vec3d(20,0,20),5).equals(mouth));
        require(SpiderAim.turn(172,-172,10)==182);
        net.minecraft.util.math.AxisAlignedBB victim=new net.minecraft.util.math.AxisAlignedBB(2.4,0,-.3,3,1.8,.3);
        require(EntityIncubator.lungeTouches(new net.minecraft.util.math.Vec3d(0,0,0),
                new net.minecraft.util.math.Vec3d(4,0,0),victim,1.95F));
        require(!EntityIncubator.lungeTouches(new net.minecraft.util.math.Vec3d(0,0,2),
                new net.minecraft.util.math.Vec3d(4,0,2),victim,1.95F));
    }

    private static void checkScorpionAttacks() {
        for(int yaw=0;yaw<360;yaw+=15) {
            net.minecraft.util.math.Vec3d forward=EntityScorpionSpider.course(yaw);
            require(EntityScorpionSpider.inArc(forward,forward.x*2,forward.z*2,2.50));
            require(!EntityScorpionSpider.inArc(forward,-forward.x,-forward.z,2.50));
            require(!EntityScorpionSpider.inArc(forward,forward.z,-forward.x,2.50));
            require(!EntityScorpionSpider.inArc(forward,forward.x*3,forward.z*3,2.50));
        }
        require(EntityScorpionSpider.inSting(0,0) && EntityScorpionSpider.inSting(0,1.05));
        require(!EntityScorpionSpider.inSting(0,1.08));
        require(EntityScorpionSpider.nextAttack(EntityScorpionSpider.WIND,2)==EntityScorpionSpider.SWEEP_WIND);
        require(EntityScorpionSpider.nextAttack(EntityScorpionSpider.SWEEP_WIND,2)==EntityScorpionSpider.WIND);
        require(EntityScorpionSpider.nextAttack(EntityScorpionSpider.WIND,2.7)==0);
    }

    private static void checkOverflow(QueenDungeonBuilder.Plan plan, IBlockState[] cells) throws Exception {
        PlagueOverflow room=PlagueOverflow.read(plan.overflow.write());
        require(room.origin.equals(plan.overflow.origin) && room.forward==plan.overflow.forward && !room.complete());
        require(room.at(-4,1,PlagueOverflow.END).equals(plan.rooms[3].gate));
        require(plan.rooms[3].spawns.length==0 && !plan.arena.intersects(plan.rooms[3].bounds));
        for (int z=1;z<PlagueOverflow.END;z++) for (int x=-PlagueOverflow.EDGE;x<=PlagueOverflow.EDGE;x++) {
            require(get(cells,x,0,z-50)!=null);
            require(get(cells,x,1,z-50)==(PlagueOverflow.channel(z)<0 ? null : LairDecor.OVERFLOW_CHANNEL));
            int row=PlagueOverflow.channel(z);
            boolean barrier=row>=0 && z==PlagueOverflow.start(row)+1 && Math.abs(x-PlagueOverflow.crossing(row))>=PlagueOverflow.CROSSING_HALF_WIDTH;
            require(get(cells,x,2,z-50)==(x==PlagueOverflow.LATCH_X && z==PlagueOverflow.END-1
                    ? LairDecor.OVERFLOW_LATCH : barrier ? LairDecor.PLAGUE_CRACKED : null));
            if (barrier) require(get(cells,x,5,z-50)==LairDecor.PLAGUE_CRACKED);
        }
        IBlockState latch=state(cells,PlagueOverflow.LATCH_X,2,-26);
        require(latch==room.latchState() && latch.getBlock().getStateFromMeta(latch.getBlock().getMetaFromState(latch))==latch);
        require(get(cells,PlagueOverflow.LATCH_X,2,-25)==LairDecor.PLAGUE_BRICK);
        for (int phase=0;phase<3;phase++) {
            IBlockState s=PlagueOverflow.state(phase);
            require(s.getBlock().getStateFromMeta(phase)==s && s.getCollisionBoundingBox(null,BlockPos.ORIGIN)==null);
        }
        for (int z=-24;z<0;z++) for (int x=-17;x<=17;x++)
            require(get(cells,x,1,z)!=LairDecor.PLAGUE_ACID && get(cells,x,1,z)!=LairDecor.OVERFLOW_CHANNEL);
        require(room.contains(room.at(PlagueOverflow.EDGE+1,16,PlagueOverflow.END)));
        require(!room.contains(room.at(PlagueOverflow.EDGE+2,16,PlagueOverflow.END)));
        require(!room.contains(room.at(0,0,PlagueOverflow.END+1)));
        int warning = PlagueOverflow.FLOOD_AT-PlagueOverflow.WARN_AT;
        for (int i=0;i<PlagueOverflow.COUNT;i++) {
            int[] ticks=new int[3];
            for (int t=0;t<PlagueOverflow.CYCLE;t++) {
                int phase=room.phase(t,i);
                ticks[phase]++;
                require(room.phase(t+PlagueOverflow.CYCLE,i)==phase);
                if (phase==2 && room.phase(t-1,i)!=2) require(room.phase(t-warning,i)==1 && room.phase(t-warning-1,i)==0);
                if (i==PlagueOverflow.COUNT-1) require(room.canStop(t)==(phase==0));
            }
            require(java.util.Arrays.equals(ticks,new int[]{PlagueOverflow.WARN_AT,warning,PlagueOverflow.CYCLE-PlagueOverflow.FLOOD_AT}));
        }
        if (room.forward==EnumFacing.SOUTH) try (PrintWriter out=new PrintWriter("build/plague-overflow-layout.txt")) {
            out.printf("%d %d %d%n",PlagueOverflow.EDGE,PlagueOverflow.END,PlagueOverflow.LATCH_X);
            for (int t=0;t<PlagueOverflow.CYCLE;t+=20)
                out.printf("%d %d %d %d%n",t,room.phase(t,0),room.phase(t,1),room.phase(t,2));
            for (int z=0;z<=PlagueOverflow.END;z++) out.println(PlagueOverflow.channel(z));
        }
        require(room.stop() && !room.stop());
        require(room.desync());
        long[] spread=new long[PlagueOverflow.COUNT];
        for (int i=0;i<spread.length;i++) spread[i]=room.offset(i);
        for (int i=0;i<spread.length;i++) for (int j=i+1;j<spread.length;j++) {
            long gap=Math.abs(spread[i]-spread[j]);
            require(Math.min(gap,PlagueOverflow.CYCLE-gap)>=24);
        }
        net.minecraft.nbt.NBTTagCompound oldFlood=room.write();
        oldFlood.removeTag("Desync");
        PlagueOverflow wave=PlagueOverflow.read(oldFlood);
        require(!wave.desync() && wave.offset(0)==0 && wave.offset(1)==33 && wave.offset(2)==66);
        room=PlagueOverflow.read(room.write());
        require(room.complete() && room.latchState().getValue(LairDecor.LIT));
        for (int t=0;t<PlagueOverflow.CYCLE;t++) for (int i=0;i<3;i++) require(room.phase(t,i)==0);
        System.out.println("Overflow: three lanes, dry refuges, phase timing, cutoff NBT and dry antechamber verified.");
    }

    private static void checkOssuary(QueenDungeonBuilder.Plan plan, IBlockState[] cells) throws Exception {
        PlagueOssuary room=plan.ossuary;
        int[] counts=new int[6], target=new int[3];
        final int front=-76;
        require(plan.rooms[2].spawns.length==0);
        for (int i=0;i<PlagueOssuary.COUNT;i++) {
            int x=PlagueOssuary.x(i), z=front+PlagueOssuary.z(i), kind=room.glyph(i);
            counts[kind]++;
            if (kind<3) target[kind]=i;
            IBlockState s=state(cells,x,2,z);
            require(room.index(room.panel(i))==i && s==room.state(i) && s.getValue(LairDecor.MURAL_STATE)==1);
            require(s.getBlock().getStateFromMeta(s.getBlock().getMetaFromState(s))==s);
            require(get(cells,x,1,z)==null && get(cells,x,0,z)==LairDecor.PLAGUE_LIGHT);
            require(get(cells,i<4 ? x-1 : i<8 ? x+1 : x,2,i<8 ? z : z+1)!=null);
            require(room.touch(i)==PlagueOssuary.Result.REVEALED && room.progress()==0);
        }
        require(java.util.Arrays.equals(counts,new int[]{1,1,1,3,3,3}));
        for (int p=0;p<3;p++) {
            room=PlagueOssuary.read(room.write());
            for (int i=0;i<12;i++) {
                require(room.revealed(i));
                if (i!=target[room.order()[p]]) require(room.touch(i)==(room.rank(room.glyph(i))<p ? PlagueOssuary.Result.ALREADY : PlagueOssuary.Result.WRONG));
            }
            require(room.progress()==p && room.touch(target[room.order()[p]])==PlagueOssuary.Result.MATCH);
            require(room.state(target[room.order()[p]]).getValue(LairDecor.MURAL_STATE)==2);
        }
        boolean automatic=QueenDungeons.PLACE_NEW_SPIDERS;
        require(PlagueOssuary.read(room.write()).complete() && PlagueOssuary.read(room.write()).cleared()!=automatic);
        java.util.UUID actual=new java.util.UUID(1,2), wrong=new java.util.UUID(2,1);
        net.minecraft.nbt.NBTTagCompound record=room.write();record.setUniqueId("CrystalGuardian",actual);
        PlagueOssuary fight=PlagueOssuary.read(record);
        require(fight.owns(actual)==automatic && !fight.defeat(wrong) && fight.cleared()!=automatic);
        require(fight.defeat(actual)==automatic && !fight.defeat(actual) && PlagueOssuary.read(fight.write()).cleared());
        if(!automatic) require(!fight.tickFight(null));
        record.removeTag("CrystalFight");record.removeTag("CrystalGuardian");
        require(PlagueOssuary.read(record).cleared());
        record.setInteger("Step",2);fight=PlagueOssuary.read(record);
        require(!fight.cleared() && fight.touch(target[fight.order()[2]])==PlagueOssuary.Result.MATCH && fight.cleared()!=automatic);
        for(int[] pad:PlagueOssuary.STARTS) {
            int x=pad[0],z=front+pad[1];
            require(state(cells,x,0,z).isFullCube());
            require(room.fightArea().contains(new net.minecraft.util.math.Vec3d(room.at(x,1,pad[1])).addVector(.5,.2,.5)));
            for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) for(int dy=1;dy<=2;dy++) {
                IBlockState block=state(cells,x+dx,dy,z+dz);
                require(block==null || "minecraft:air".equals(block.getBlock().getRegistryName().toString()));
            }
        }
        require(EntityCrystalSpider.bearing(0,0,3)>.99 && EntityCrystalSpider.bearing(0,0,-3)<-.99);
        require(EntityCrystalSpider.bearing(90,-3,0)>.99 && Math.abs(EntityCrystalSpider.bearing(90,0,3))<.001);
        if (room.forward==EnumFacing.SOUTH) try (PrintWriter out=new PrintWriter("build/plague-ossuary-layout.txt")) {
            for (int i=0;i<PlagueOssuary.COUNT;i++) out.printf("%d %d %d%n",PlagueOssuary.x(i),PlagueOssuary.z(i),room.glyph(i));
        }
        PlagueOssuary memory=new PlagueOssuary(plan.ossuary.origin,plan.ossuary.forward);
        require(memory.fading());
        for (int i=0;i<PlagueOssuary.COUNT;i++) require(memory.touch(i)==PlagueOssuary.Result.REVEALED);
        require(!memory.fade(1000));
        require(!memory.fade(1000+PlagueOssuary.FADE_TICKS-1));
        require(memory.fade(1000+PlagueOssuary.FADE_TICKS));
        for (int i=0;i<PlagueOssuary.COUNT;i++) require(!memory.revealed(i));
        require(memory.touch(target[memory.order()[0]])==PlagueOssuary.Result.REVEALED && memory.touch(target[memory.order()[0]])==PlagueOssuary.Result.MATCH);
        memory.fade(6000);
        memory.fade(6000+PlagueOssuary.FADE_TICKS);
        require(memory.accepted(target[memory.order()[0]]) && memory.revealed(target[memory.order()[0]]));
        require(PlagueOssuary.read(memory.write()).fading());
        java.util.Set<String> orders=new java.util.HashSet<>();
        for (int n=0;n<60;n++) {
            PlagueOssuary other=new PlagueOssuary(plan.ossuary.origin.add(n*13,n%4,n*7),plan.ossuary.forward);
            int[] seq=other.order();
            require(seq.length==3 && other.rank(seq[0])==0 && other.rank(seq[1])==1 && other.rank(seq[2])==2 && other.rank(5)>2);
            orders.add(java.util.Arrays.toString(seq));
        }
        require(orders.size()>=4);
        net.minecraft.nbt.NBTTagCompound oldOssuary=new PlagueOssuary(plan.ossuary.origin,plan.ossuary.forward).write();
        oldOssuary.removeTag("Fading");
        PlagueOssuary steady=PlagueOssuary.read(oldOssuary);
        require(!steady.fading() && steady.touch(0)==PlagueOssuary.Result.REVEALED && !steady.fade(0) && !steady.fade(100000) && steady.revealed(0));
        System.out.println("Ossuary: covered panels, sequence, guardian pads, directional armor and progress migration verified.");
    }

    private static void checkGallery(QueenDungeonBuilder.Plan plan, IBlockState[] cells) throws Exception {
        PlagueGallery g = plan.gallery;
        require(g!=null && plan.rooms[1].spawns.length==0 && Integer.bitCount(g.active)==5 && g.socketY()==3);
        final int front=-102;
        int count=0, traps=0;
        for (int i=0;i<g.count();i++) {
            int x=g.x(i), z=front+PlagueGallery.z(i);
            require(g.index(g.socket(i))==i && get(cells,x,g.socketY(),z)==LairDecor.GALLERY_COCOON);
            require(get(cells,x,1,z)==null && get(cells,x,0,z)!=null);
            require(get(cells,x,g.socketY()+1,z)==(g.active(i) ? LairDecor.GALLERY_THREAD : LairDecor.GALLERY_HANGER));
            int chainZ=g.active(i) ? front+PlagueGallery.END : z;
            int ceiling=g.socketY()+(g.active(i) ? 4 : 3);
            require(get(cells,x,ceiling,chainZ)==LairDecor.CHAIN);
            while (get(cells,x,ceiling,chainZ)==LairDecor.CHAIN) ceiling++;
            require(state(cells,x,ceiling,chainZ).isFullCube());
            if (g.active(i)) {
                require(state(cells,x,g.socketY()+1,z).getValue(LairDecor.THREAD_AXIS)==2);
                for (int n=z;n<=front+PlagueGallery.END;n++) {
                    IBlockState s=state(cells,x,g.socketY()+2,n);
                    require(s.getBlock()==LairDecor.GALLERY_THREAD && s.getValue(LairDecor.THREAD_AXIS)==(g.forward.getAxis()==EnumFacing.Axis.X ? 1 : 0));
                }
            }
            if (g.trap(i)) {
                require(!g.active(i) && get(cells,x,1,z+1)==null && get(cells,x,2,z+1)==null && get(cells,x,0,z+1)!=null);
                traps++;
            }
        }
        require(traps==10);
        for(int[] spawn:PlagueGallery.STARTS) {
            int x=spawn[0],z=spawn[1];
            require(g.fightArea().contains(new net.minecraft.util.math.Vec3d(g.at(x,1,z)).addVector(.5,.2,.5)));
            require(state(cells,x,0,front+z).isFullCube());
            for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) for(int dy=1;dy<=2;dy++) {
                IBlockState block=state(cells,x+dx,dy,front+z+dz);
                if(block!=null && !"minecraft:air".equals(block.getBlock().getRegistryName().toString()))
                    throw new AssertionError("Incubator pad "+x+","+z+" blocked at "+dx+","+dy+","+dz+": "+block);
            }
        }
        boolean automatic=QueenDungeons.PLACE_NEW_SPIDERS;
        for (int seed=0;seed<30;seed++) {
            java.util.List<Integer> order = new java.util.ArrayList<>();
            for (int i=0;i<g.count();i++) order.add(i);
            java.util.Collections.shuffle(order,new java.util.Random(seed));
            PlagueGallery round=PlagueGallery.read(g.write());
            count=0;
            for (int i:order) {
                if (g.active(i) && i!=round.expected()) {
                    require(round.touch(i)==PlagueGallery.Touch.WRONG_ORDER && round.progress()==count);
                    continue;
                }
                require(round.touch(i)==PlagueGallery.Touch.OPEN);
                round=PlagueGallery.read(round.write());
                require(round.touch(i)==PlagueGallery.Touch.IGNORED && round.progress()==(count+=g.active(i) ? 1 : 0) && round.complete()==(count==g.lanes));
                require(round.cleared()==(round.complete() && !automatic));
            }
            while (!round.complete()) {
                require(round.touch(round.expected())==PlagueGallery.Touch.OPEN);
                round=PlagueGallery.read(round.write());
                require(round.progress()==++count);
            }
            require(round.complete() && round.expected()<0);
            java.util.UUID actual=new java.util.UUID(10,seed),wrong=new java.util.UUID(11,seed);
            net.minecraft.nbt.NBTTagCompound gallery=round.write();gallery.setUniqueId("Incubator",actual);
            round=PlagueGallery.read(gallery);
            require(round.owns(actual)==automatic && !round.defeat(wrong) && round.cleared()!=automatic);
            require(round.defeat(actual)==automatic && !round.defeat(actual) && PlagueGallery.read(round.write()).cleared());
            if(!automatic) require(!round.tickFight(null));
            gallery.removeTag("IncubatorFight");gallery.removeTag("Incubator");
            require(PlagueGallery.read(gallery).cleared());
        }
        require(g.ordered);
        PlagueGallery sorted=PlagueGallery.read(g.write());
        int lastDepth=-1;
        for (int step=0;step<g.lanes;step++) {
            int next=sorted.expected();
            require(next>=0 && g.active(next) && PlagueGallery.z(next)>=lastDepth);
            lastDepth=PlagueGallery.z(next);
            int decoy=-1;
            for (int i=0;i<g.count();i++) if (g.active(i) && i!=next && !sorted.used(i)) decoy=i;
            if (decoy>=0) require(sorted.touch(decoy)==PlagueGallery.Touch.WRONG_ORDER);
            require(sorted.touch(next)==PlagueGallery.Touch.OPEN);
        }
        require(sorted.complete());
        PlagueGallery timed=PlagueGallery.read(g.write());
        require(!timed.expire(100));
        require(timed.touch(timed.expected())==PlagueGallery.Touch.OPEN);
        timed.released(1000);
        require(!timed.expire(1000+PlagueGallery.WINDOW-1) && timed.progress()==1);
        require(timed.expire(1000+PlagueGallery.WINDOW) && timed.progress()==0 && !timed.expire(1000+PlagueGallery.WINDOW+5000));
        sorted.resetProgress();
        require(sorted.progress()==0 && !sorted.complete());
        net.minecraft.nbt.NBTTagCompound legacyGallery=g.write();
        legacyGallery.removeTag("Ordered");
        PlagueGallery old=PlagueGallery.read(legacyGallery);
        require(!old.ordered);
        for (int i=g.count()-1;i>=0;i--) if (g.active(i)) require(old.touch(i)==PlagueGallery.Touch.OPEN);
        require(old.complete());
        if (g.forward==EnumFacing.SOUTH) try (PrintWriter out=new PrintWriter("build/plague-gallery-geometry.txt")) {
            for (int z=1;z<=25;z++) {
                for (int x=-16;x<=16;x++) {
                    Block b=get(cells,x,g.socketY(),front+z);
                    out.print(b==LairDecor.GALLERY_COCOON ? (get(cells,x,g.socketY()+1,front+z)==LairDecor.GALLERY_THREAD ? 'T' : 'o')
                            : b==SpiderGate.BLOCK ? 'G' : get(cells,x,g.socketY()+2,front+z)==LairDecor.GALLERY_THREAD ? '|' : '.');
                }
                out.println();
            }
        }
        System.out.println("Gallery: fifteen elevated cocoons, five continuous tethers, ten traps and saved progress in shuffled orders verified.");
    }

    private static void checkPump(QueenDungeonBuilder.Plan plan, IBlockState[] cells) {
        final int front = -128;
        PlaguePumpRoom pump = plan.pump;
        require(pump.branched && pump.valveCount() == 4 && plan.rooms[0].spawns.length == 0);
        require(get(cells,-9,2,front+7) == LairDecor.PLAGUE_VALVE && get(cells,9,2,front+19) == LairDecor.PLAGUE_VALVE);
        for (int i=0;i<4;i++) require(pump.valveAt(pump.valve(i)) == i);
        require(pump.valveAt(plan.entry) < 0);
        for (int z = 1; z <= 24; z++) {
            boolean moat = z >= PlaguePumpRoom.MOAT_FIRST && z <= PlaguePumpRoom.MOAT_LAST;
            // Direct route to the gate; each station is reachable from the adjacent dry aisle.
            require(get(cells,0,1,front+z) == (moat ? LairDecor.PLAGUE_MOAT : null));
            if (moat) for (int x=-7; x<=7; x++) {
                require(get(cells,x,1,front+z) == LairDecor.PLAGUE_MOAT && get(cells,x,0,front+z) != null);
                require(get(cells,x,2,front+z) == null || z == 11 && Math.abs(x) == 7 && get(cells,x,2,front+z) == LairDecor.PLAGUE_OUTLET);
            }
        }
        for (int i=1; i<=8; i++) for (int y=1; y<=2; y++) {
            require(get(cells,-i,y,front+7) == null && get(cells,i,y,front+19) == null);
        }
        for (int z = 2; z <= 24; z++) for (int y = 2; y <= 9; y++) for (int x = -14; x <= 14; x++) {
            IBlockState s = state(cells,x,y,front+z);
            if (s == null || s.getBlock() != LairDecor.PLAGUE_PIPE) continue;
            int phase = s.getValue(PlaguePipe.FLOW);
            require(phase != 0 && phase == pump.pipeFlow(x,y,z));
            require(s.getBlock().getStateFromMeta(phase).getValue(PlaguePipe.FLOW) == phase);
        }
        for (int bank = 0; bank < 2; bank++) {
            int z = bank == 0 ? 7 : 19;
            int side = (pump.target(bank)&1) == 0 ? -1 : 1;
            require(get(cells,9,2,front+z) == LairDecor.PLAGUE_VALVE && get(cells,-9,2,front+z) == LairDecor.PLAGUE_VALVE);
            require(get(cells,side*(bank == 0 ? 7 : 4),2,front+(bank == 0 ? 11 : 24)) == LairDecor.PLAGUE_OUTLET);
            require(get(cells,-side*14,2,front+z+1) == LairDecor.PLAGUE_OUTLET);
        }
        for (int variant=0; variant<2; variant++) {
            pump = PlaguePumpRoom.create(plan.pump.origin.add(variant*16,0,0),plan.pump.forward);
            for (int bank=0; bank<2; bank++) {
                int target = pump.target(bank), relief = target ^ 1, z = bank == 0 ? 7 : 19;
                int targetX = (target & 1) == 0 ? -10 : 10;
                require(!pump.begin(bank == 0 ? 2 : 0,100));
                pump = turn(pump,relief,100,true);
                require(pump.stage == bank && pump.pipeFlow(targetX,2,z) > 0 && pump.pipeFlow(-targetX,2,z) == 0);
                pump = turn(pump,target,200,true);
                require(pump.stage == bank && pump.pipeFlow(targetX,2,z) == 0 && pump.pipeFlow(-targetX,2,z) == 0);
                pump = turn(pump,relief,300,false);
                require(pump.stage == bank+1 && pump.isClosed(target) && !pump.isClosed(relief));
                require(!pump.begin(target,400) && pump.pipeFlow(targetX,2,z) == 0);
            }
            pump = PlaguePumpRoom.read(pump.write());
            require(pump.stage == PlaguePumpRoom.COMPLETE && pump.pipeFlow(10,4,19) == 0 && !pump.begin(3,500));
        }
        net.minecraft.nbt.NBTTagCompound legacyTag = new net.minecraft.nbt.NBTTagCompound();
        legacyTag.setLong("Finish",130);
        PlaguePumpRoom legacy = PlaguePumpRoom.read(legacyTag);
        require(!legacy.branched && legacy.pending == 0 && !legacy.advance(129) && legacy.advance(130));
        require(legacy.stage == 1 && legacy.begin(1,200) && legacy.advance(200+PumpMotion.DURATION) && legacy.stage == 2);
        for (Block pipe : new Block[]{LairDecor.PLAGUE_VALVE,LairDecor.PLAGUE_SIGHT,LairDecor.PLAGUE_OUTLET}) {
            for (EnumFacing f : EnumFacing.HORIZONTALS) {
                IBlockState state = LairDecor.onWall(pipe,f);
                require(pipe.getCollisionBoundingBox(state,null,BlockPos.ORIGIN)!=null);
            }
        }
        for (Block fixture : new Block[]{LairDecor.PLAGUE_GAUGE,LairDecor.PLAGUE_SIGHT,LairDecor.PLAGUE_OUTLET}) {
            for (EnumFacing f : EnumFacing.HORIZONTALS) for (boolean active : new boolean[]{true,false}) {
                IBlockState s = LairDecor.onWall(fixture,f).withProperty(LairDecor.PUMP_ACTIVE,active);
                require(fixture.getStateFromMeta(fixture.getMetaFromState(s)) == s);
            }
        }
        PlaguePumpRoom blast=PlaguePumpRoom.create(plan.pump.origin.add(48,0,0),plan.pump.forward);
        require(blast.hard() && !blast.burst(0));
        int wrongValve=blast.target(0)^1;
        blast=turn(blast,wrongValve,100,true);
        require(blast.hard() && blast.isClosed(wrongValve) && !blast.burst(1000));
        require(!blast.burst(1000+PlaguePumpRoom.BURST_DELAY-1) && blast.burst(1000+PlaguePumpRoom.BURST_DELAY));
        require(!blast.isClosed(wrongValve) && blast.stage==0);
        blast=turn(blast,wrongValve,3000,true);
        blast=turn(blast,blast.target(0),3200,true);
        require(!blast.burst(9000) && !blast.burst(9000+PlaguePumpRoom.BURST_DELAY * 4));
        net.minecraft.nbt.NBTTagCompound steadyPump=PlaguePumpRoom.create(plan.pump.origin,plan.pump.forward).write();
        steadyPump.removeTag("Hard");
        PlaguePumpRoom calm=PlaguePumpRoom.read(steadyPump);
        calm=turn(calm,calm.target(0)^1,100,true);
        require(!calm.hard() && !calm.burst(1000) && !calm.burst(100000));
        PlaguePumpRoom spit=PlaguePumpRoom.create(plan.pump.origin.add(96,0,0),plan.pump.forward);
        java.util.List<net.minecraft.util.math.BlockPos> sprays=spit.spurting(1000);
        require(sprays.size()==2 && sprays.contains(spit.valve(0)) && sprays.contains(spit.valve(1)));
        require(spit.spurting(1030).isEmpty() && spit.spurting(1060).size()==2);
        spit=turn(spit,spit.target(0),100,true);
        require(spit.spurting(5000).isEmpty() || !spit.spurting(5060).contains(spit.valve(spit.target(0))));
        PlaguePumpRoom quiet=PlaguePumpRoom.read(steadyPump);
        require(quiet.spurting(1000).isEmpty());
        System.out.println("Pump: routes, mirrored solutions, reversible relief, bad valve order, legacy and persisted stages verified.");
    }

    private static PlaguePumpRoom turn(PlaguePumpRoom pump, int valve, long time, boolean pose) {
        require(pump.begin(valve,time) && pump.pendingPose() == pose && !pump.begin(valve ^ 1,time+1));
        PlaguePumpRoom restored = PlaguePumpRoom.read(pump.write());
        require(restored.valve(valve).equals(pump.valve(valve)) && restored.pendingPose() == pose && restored.mirrored == pump.mirrored);
        require(!restored.advance(time+PumpMotion.DURATION-1) && restored.advance(time+PumpMotion.DURATION));
        return restored;
    }
    private static void checkFieldGuide() throws Exception {
        java.util.Map<String,java.util.Set<String>> lang=new java.util.HashMap<>();
        for (String name:new String[]{"ru_ru","en_us"}) {
            java.util.Set<String> keys=new java.util.HashSet<>();
            for (String line:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("src/main/resources/assets/necrocraft/lang/"+name+".lang"),java.nio.charset.StandardCharsets.UTF_8))
                if (line.contains("=")) keys.add(line.substring(0,line.indexOf('=')));
            lang.put(name,keys);
        }
        String[] grey={"shieldbearer_spider","hook_spider","drill_spider","hammer_spider","boulder_spider"};
        for (String id:grey) {
            SpiderFieldGuide guide=SpiderFieldGuide.of(new net.minecraft.util.ResourceLocation("necrocraft",id));
            require(guide!=null && guide.moves()==3);
            require(new java.io.File("src/main/resources/assets/necrocraft/textures/gui/spider_guide/portraits/"+id+".png").isFile());
            for (java.util.Set<String> keys:lang.values()) {
                require(keys.contains("entity.necrocraft."+id+".name") && keys.contains(guide.key("habitat")));
                for (int move=0;move<guide.moves();move++) {
                    String icon=guide.icon(move);
                    require(keys.contains(guide.key(icon)) && keys.contains(guide.key(icon+".description")));
                }
            }
            for (int move=0;move<guide.moves();move++)
                require(new java.io.File("src/main/resources/assets/necrocraft/textures/gui/spider_guide/moves/"+guide.icon(move)+".png").isFile());
        }
        for (SpiderFieldGuide guide:SpiderFieldGuide.values()) {
            require(guide.id.getResourcePath().length()>0);
            for (int move=0;move<guide.moves();move++)
                require(new java.io.File("src/main/resources/assets/necrocraft/textures/gui/spider_guide/moves/"+guide.icon(move)+".png").isFile());
        }
        System.out.println("Field guide: "+SpiderFieldGuide.values().length+" spiders with portraits, moves, icons and texts in both languages verified.");
    }

    private static void checkNecromancerModel() throws Exception {
        com.google.gson.JsonObject json=new com.google.gson.JsonParser().parse(new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("models/blockbench/necromancer.bbmodel")),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        double width=json.getAsJsonObject("resolution").get("width").getAsDouble(), height=json.getAsJsonObject("resolution").get("height").getAsDouble();
        java.util.Set<String> cubes=new java.util.HashSet<>(), groups=new java.util.HashSet<>(), referenced=new java.util.HashSet<>();
        for (com.google.gson.JsonElement element:json.getAsJsonArray("elements")) {
            com.google.gson.JsonObject cube=element.getAsJsonObject();
            cubes.add(cube.get("uuid").getAsString());
            for (java.util.Map.Entry<String,com.google.gson.JsonElement> face:cube.getAsJsonObject("faces").entrySet()) {
                com.google.gson.JsonArray uv=face.getValue().getAsJsonObject().getAsJsonArray("uv");
                for (int i=0;i<4;i++) require(uv.get(i).getAsDouble()>=0 && uv.get(i).getAsDouble()<=(i%2==0?width:height));
            }
        }
        java.util.ArrayDeque<com.google.gson.JsonElement> queue=new java.util.ArrayDeque<>();
        for (com.google.gson.JsonElement e:json.getAsJsonArray("outliner")) queue.add(e);
        while (!queue.isEmpty()) {
            com.google.gson.JsonElement e=queue.poll();
            if (e.isJsonPrimitive()) { referenced.add(e.getAsString()); continue; }
            com.google.gson.JsonObject group=e.getAsJsonObject();
            groups.add(group.get("name").getAsString());
            for (com.google.gson.JsonElement child:group.getAsJsonArray("children")) queue.add(child);
        }
        require(referenced.equals(cubes) && cubes.size()==69);
        for (String name:new String[]{"root","body","head","armA","armB","staff","cloak","cloakLow","legA","legB","souls"}) require(groups.contains(name));
        java.util.Set<String> clips=new java.util.HashSet<>();
        for (com.google.gson.JsonElement element:json.getAsJsonArray("animations")) {
            com.google.gson.JsonObject clip=element.getAsJsonObject();
            clips.add(clip.get("name").getAsString());
            double length=clip.get("length").getAsDouble();
            for (java.util.Map.Entry<String,com.google.gson.JsonElement> animator:clip.getAsJsonObject("animators").entrySet()) {
                require(groups.contains(animator.getValue().getAsJsonObject().get("name").getAsString()));
                for (com.google.gson.JsonElement key:animator.getValue().getAsJsonObject().getAsJsonArray("keyframes")) {
                    double time=key.getAsJsonObject().get("time").getAsDouble();
                    require(time>=0 && time<=length);
                }
            }
        }
        require(clips.containsAll(java.util.Arrays.asList("idle","walk","cast","summon","slam","death","ritual","stun","roar")));
        for (int i=0;i<EntityNecromancer.DURATION.length;i++) {
            String name=new String[]{"idle","cast","summon","slam","ritual","stun","roar"}[i];
            for (com.google.gson.JsonElement element:json.getAsJsonArray("animations")) {
                com.google.gson.JsonObject clip=element.getAsJsonObject();
                if (clip.get("name").getAsString().equals(name) && i>0)
                    require(Math.abs(clip.get("length").getAsDouble()*20-EntityNecromancer.DURATION[i])<1.5);
            }
        }
        require(new java.io.File("src/main/resources/assets/necrocraft/textures/entity/necromancer.png").isFile()
                && new java.io.File("src/main/resources/assets/necrocraft/textures/entity/necromancer_glow.png").isFile());
        require(EntityNecromancer.RITUALS.length==2 && EntityNecromancer.RITUALS[0]>EntityNecromancer.RITUALS[1] && EntityNecromancer.RITUALS[1]>0F && EntityNecromancer.RITUALS[0]<1F);
        System.out.println("Necromancer: 69 cubes, 11 bones, 6 animations, ritual thresholds and textures verified.");
    }
    /** Every lair underground: under the surface, hollowed out, and entered through a closed lobby with a door. */
    private static void checkBuried() throws Exception {
        Class<QueenDungeonBuilder> type = QueenDungeonBuilder.class;
        Method shape = type.getDeclaredMethod("shape", QueenVariant.class, BlockPos.class, EnumFacing.class);
        shape.setAccessible(true);
        Method work = type.getDeclaredMethod("work", net.minecraft.world.WorldServer.class,
                net.minecraft.entity.player.EntityPlayerMP.class, LairBuildWork.Finish.class);
        work.setAccessible(true);
        Method addLobby = type.getDeclaredMethod("addLobby", QueenVariant.class, QueenDungeonBuilder.Plan.class);
        addLobby.setAccessible(true);
        Field buried = type.getDeclaredField("buried");
        buried.setAccessible(true);
        Field writing = LairBuildWork.class.getDeclaredField("writing");
        writing.setAccessible(true);
        for (QueenVariant variant : QueenVariant.values()) for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            BlockPos floor = new BlockPos(7, QueenDungeonBuilder.BURIED_FLOOR, -13);
            net.minecraft.util.math.AxisAlignedBB area = QueenDungeonBuilder.footprint(variant, floor, facing);
            require(area.minY >= 5 && area.maxY <= 50);
            Object builder = shape.invoke(null, variant, floor, facing);
            Method layout = variant == QueenVariant.VOID ? type.getDeclaredMethod("voidRuin", boolean.class)
                    : type.getDeclaredMethod(variant.name().toLowerCase(java.util.Locale.ROOT));
            layout.setAccessible(true);
            QueenDungeonBuilder.Plan plan = (QueenDungeonBuilder.Plan) (variant == QueenVariant.VOID ? layout.invoke(builder, false)
                    : layout.invoke(builder));
            buried.setBoolean(builder, true);
            addLobby.invoke(builder, variant, plan);
            LairBuildWork.Cursor cursor = (LairBuildWork.Cursor) writing.get(work.invoke(builder, null, null, null));
            java.util.Map<BlockPos, IBlockState> map = new java.util.HashMap<>();
            while (cursor.advance()) require(map.put(cursor.position().toImmutable(), cursor.state()) == null);
            for (BlockPos pos : map.keySet()) require(area.contains(new net.minecraft.util.math.Vec3d(pos).addVector(.5, .5, .5)));
            BlockPos at = plan.lobby;
            require(map.get(at).getBlock() == net.minecraft.init.Blocks.AIR && map.get(at.up()).getBlock() == net.minecraft.init.Blocks.AIR);
            require(map.get(at.down()).getBlock() != net.minecraft.init.Blocks.AIR);
            // The door stands seven blocks ahead of the arrival point, with the first hall behind it.
            require(map.get(at.offset(facing, 7)).getBlock() == net.minecraft.init.Blocks.DARK_OAK_DOOR);
            require(map.get(plan.entry).getBlock() == net.minecraft.init.Blocks.AIR);
            // Walking about the lobby never leaves it except through that door.
            java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
            java.util.Set<BlockPos> seen = new java.util.HashSet<>();
            queue.add(at);
            seen.add(at);
            while (!queue.isEmpty()) {
                BlockPos next = queue.remove();
                require(plan.lobbyBounds.contains(new net.minecraft.util.math.Vec3d(next).addVector(.5, .5, .5)));
                for (EnumFacing side : EnumFacing.VALUES) {
                    BlockPos to = next.offset(side);
                    IBlockState state = map.get(to);
                    require(state != null);
                    if (state.getBlock() == net.minecraft.init.Blocks.AIR && seen.add(to)) queue.add(to);
                }
            }
        }
        System.out.println("Buried lairs: depth, skin, lobby seal and door verified for four variants and facings.");
    }

    private static void checkSystem() {
        // New kinds are only appended (saved slots count from the start of the list) and stay within the client's 64-bit mask.
        // The goblin takes the last free bit: one more kind needs a wider mask first.
        require(ServantType.values().length<=64 && ServantType.GOBLIN.ordinal()==ServantType.values().length-1);
        require(ServantType.GOBLIN.ordinal()==ServantType.BELLION.ordinal()+1 && !ServantType.GOBLIN.isNamed());
        require(ServantType.FANG.ordinal()==ServantType.THIEF.ordinal()+1 && ServantType.IGRIS.isNamed() && !ServantType.THIEF.isNamed());
        net.minecraft.nbt.NBTTagCompound book=new net.minecraft.nbt.NBTTagCompound();
        require(SystemQuests.rank(book)==0 && SystemQuests.activeCount(book)==0);
        for (long day=0;day<60;day++) for (int salt=0;salt<5;salt++) {
            java.util.List<SystemQuests.Quest> offers=SystemQuests.offers(book,day,salt);
            require(offers.size()==SystemQuests.DAILY_OFFERS+2 && offers.get(0)==SystemQuests.mandateFor(day) && new java.util.HashSet<>(offers).size()==offers.size());
            int trials=0;
            for (SystemQuests.Quest q:offers) if (!q.daily() && !q.mandate()) { trials++; require(q==SystemQuests.Quest.TRIAL_ADEPT); }
            require(trials==1);
        }
        java.util.Set<SystemQuests.Quest> seen=new java.util.HashSet<>();
        for (long day=0;day<10;day++) seen.addAll(SystemQuests.offers(book,day,0));
        require(seen.size()>=6);
        long day=3;
        SystemQuests.Quest hunt=null;
        for (SystemQuests.Quest q:SystemQuests.offers(book,day,0)) if (q.daily()) { hunt=q; break; }
        require(SystemQuests.accept(book,hunt,day,0) && !SystemQuests.accept(book,hunt,day,0));
        require(!SystemQuests.accept(book,SystemQuests.Quest.TRIAL_MASTER,day,0));
        require(SystemQuests.claim(book,hunt)==null);
        java.util.List<SystemQuests.Quest> finished=new java.util.ArrayList<>();
        for (int n=0;n<hunt.target+5;n++) finished.addAll(SystemQuests.progress(book,hunt.kind,1));
        require(finished.size()==1 && finished.get(0)==hunt && SystemQuests.ready(book,hunt) && SystemQuests.progressOf(book,hunt)==hunt.target);
        require(SystemQuests.progress(book,SystemQuests.Kind.RAID,5).isEmpty());
        SystemQuests.Reward reward=SystemQuests.claim(book,hunt);
        require(reward!=null && reward.experience>0 && !SystemQuests.isActive(book,hunt) && SystemQuests.doneToday(book,hunt));
        require(!SystemQuests.accept(book,hunt,day,0));
        SystemQuests.refresh(book,day+1);
        require(!SystemQuests.doneToday(book,hunt));
        SystemQuests.Quest tomorrow=SystemQuests.offers(book,day+1,0).get(1);
        require(SystemQuests.accept(book,tomorrow,day+1,0));
        SystemQuests.refresh(book,day+2);
        require(!SystemQuests.isActive(book,tomorrow) && book.getInteger("Penalty")==2);
        // Contracts that need a servant wait for one.
        net.minecraft.nbt.NBTTagCompound fresh=new net.minecraft.nbt.NBTTagCompound();
        for (long d=0;d<30;d++) require(!SystemQuests.offers(fresh,d,0).contains(SystemQuests.Quest.BURGLAR) && !SystemQuests.offers(fresh,d,0).contains(SystemQuests.Quest.SKY_EYES));
        fresh.setBoolean("CanThief",true); fresh.setBoolean("CanParrot",true);
        java.util.Set<SystemQuests.Quest> every=new java.util.HashSet<>();
        for (long d=0;d<30;d++) every.addAll(SystemQuests.offers(fresh,d,0));
        for (SystemQuests.Quest q:SystemQuests.Quest.values()) if (q.repeating()) require(every.contains(q));
        // A chain counts only forward and pays once; a hidden deed is found once.
        require(!SystemQuests.advance(fresh,SystemQuests.Quest.CROWNS,3) && !SystemQuests.advance(fresh,SystemQuests.Quest.CROWNS,1));
        require(SystemQuests.progressOf(fresh,SystemQuests.Quest.CROWNS)==3 && SystemQuests.advance(fresh,SystemQuests.Quest.CROWNS,4));
        require(SystemQuests.claim(fresh,SystemQuests.Quest.CROWNS)!=null && SystemQuests.claim(fresh,SystemQuests.Quest.CROWNS)==null);
        require(SystemQuests.discover(fresh,SystemQuests.Quest.SHARP_EYE) && !SystemQuests.discover(fresh,SystemQuests.Quest.SHARP_EYE));
        require(SystemQuests.Quest.values().length<=31);
        // An old book keeps its rank and drops the old quests without a penalty.
        net.minecraft.nbt.NBTTagCompound before=new net.minecraft.nbt.NBTTagCompound();
        before.setInteger("Rank",2); before.setLong("Day",1); before.setInteger("Trials",1<<9|1<<10);
        SystemQuests.refresh(before,5);
        require(SystemQuests.rank(before)==2 && before.getInteger("Penalty")==0 && SystemQuests.activeCount(before)==1
                && !SystemQuests.doneForever(before,SystemQuests.Quest.CROWNS));
        // The penalty ladder: debt, hunter, zone, and no further.
        require(PenaltySystem.stage(0,1)==1 && PenaltySystem.stage(1,1)==2 && PenaltySystem.stage(2,1)==3 && PenaltySystem.stage(3,1)==3);
        // The trials lead up the ranks one at a time.
        SystemQuests.Quest[] trials={SystemQuests.Quest.TRIAL_ADEPT,SystemQuests.Quest.TRIAL_MASTER,SystemQuests.Quest.TRIAL_LORD};
        for (int rank=0;rank<3;rank++) {
            require(SystemQuests.rank(book)==rank);
            for (int other=0;other<3;other++) if (other!=rank) require(!SystemQuests.accept(book,trials[other],day+2,0));
            require(SystemQuests.accept(book,trials[rank],day+2,0));
            SystemQuests.progress(book,trials[rank].kind,trials[rank].target);
            require(SystemQuests.claim(book,trials[rank])!=null && SystemQuests.rank(book)==rank+1);
            require(!SystemQuests.accept(book,trials[rank],day+2,0));
        }
        require(SystemQuests.rank(book)==3 && SystemQuests.offers(book,day,0).size()==SystemQuests.DAILY_OFFERS+1);
        require(SystemQuests.RANK_HEALTH.length==4 && SystemQuests.RANK_HEALTH[3]>SystemQuests.RANK_HEALTH[1]);
        net.minecraft.nbt.NBTTagCompound copy=book.copy();
        require(SystemQuests.rank(copy)==3 && SystemQuests.doneForever(copy,SystemQuests.Quest.TRIAL_LORD));
        // The book survives being stored in the progress capability.
        SystemQuests.Quest[] all=SystemQuests.Quest.values();
        for (SystemQuests.Quest q:all) require(SystemQuests.Quest.byId(q.id)==q && q.target>0);
        require(SystemQuests.RANK_ARMOR.length==SystemQuests.MAX_RANK+1 && SystemQuests.RANK_SPEED.length==4 && SystemQuests.RANK_TOUGHNESS.length==4 && SystemQuests.RANK_DAMAGE.length==4);
        for (int r=1;r<=SystemQuests.MAX_RANK;r++) require(SystemQuests.RANK_ARMOR[r]>=SystemQuests.RANK_ARMOR[r-1] && SystemQuests.RANK_SPEED[r]>=SystemQuests.RANK_SPEED[r-1]
                && SystemQuests.RANK_TOUGHNESS[r]>=SystemQuests.RANK_TOUGHNESS[r-1] && SystemQuests.RANK_DAMAGE[r]>=SystemQuests.RANK_DAMAGE[r-1] && SystemQuests.RANK_HEALTH[r]>SystemQuests.RANK_HEALTH[r-1]);
        require(RankSkills.COST.length==RankSkills.COUNT && RankSkills.COOLDOWN.length==RankSkills.COUNT && !RankSkills.unlocked(0,0) && RankSkills.unlocked(1,0) && !RankSkills.unlocked(1,1)
                && RankSkills.unlocked(2,1) && RankSkills.unlocked(3,2) && !RankSkills.unlocked(3,3));
        net.minecraft.nbt.NBTTagCompound stats=new net.minecraft.nbt.NBTTagCompound();
        require(!PlayerStats.raise(stats,1,PlayerStats.STRENGTH) && PlayerStats.free(3,PlayerStats.read(stats))==6 && PlayerStats.skillMask(stats)==0);
        for (int n=0;n<5;n++) require(PlayerStats.raise(stats,3,PlayerStats.STRENGTH));
        require(PlayerStats.skillMask(stats)==PersonalSkill.SLASH.bit() && PlayerStats.free(3,PlayerStats.read(stats))==1);
        require(PlayerStats.raise(stats,3,PlayerStats.LUCK) && !PlayerStats.raise(stats,3,PlayerStats.LUCK) && !PlayerStats.raise(stats,30,PlayerStats.COUNT));
        require(ShadowArmy.grade(1)==ShadowArmy.SOLDIER && ShadowArmy.grade(4)==ShadowArmy.SOLDIER && ShadowArmy.grade(5)==ShadowArmy.ELITE);
        require(ShadowArmy.grade(10)==ShadowArmy.KNIGHT && ShadowArmy.grade(18)==ShadowArmy.COMMANDER && ShadowArmy.grade(SoulProgress.MAX_LEVEL)==ShadowArmy.MARSHAL);
        require(ShadowArmy.nextLevel(1)==5 && ShadowArmy.nextLevel(30)==0);
        require(GateRules.highest(1)==0 && GateRules.highest(5)==1 && GateRules.highest(30)==5 && GateRules.roll(1,99)==0 && GateRules.roll(30,0)==5);
        for (int gateRank=0;gateRank<GateRules.COUNT;gateRank++) {
            int[][] rooms=GateRules.rooms(gateRank);
            require(rooms.length>=3 && rooms[rooms.length-1][2]==30 && rooms[rooms.length-1][1]<GateRules.SPACING/2);
            for (int i=1;i<rooms.length;i++) require(rooms[i][0]==rooms[i-1][1]+2);
        }
        require(GateRules.instanceAt(0)==0 && GateRules.instanceAt(3*GateRules.SPACING-9)==3 && GateRules.instanceAt(3*GateRules.SPACING+9)==3);
        net.minecraft.nbt.NBTTagCompound crown=new net.minecraft.nbt.NBTTagCompound();
        require(!ShadowMonarch.is(crown) && ShadowMonarch.clean(crown) && ShadowMonarch.gatesClosed(crown)==0);
        crown.setInteger("GatesCleared0",2); crown.setInteger("GatesCleared5",1); crown.setInteger("Debt",3);
        require(ShadowMonarch.gatesClosed(crown)==ShadowMonarch.GATES && !ShadowMonarch.clean(crown));
        require(ShadowMonarch.cost(false,35)==35 && ShadowMonarch.cost(true,35)==18 && ShadowMonarch.cost(true,10)==5);
        System.out.println("System: ranks, daily contracts, trials, rank perks, active skills and rewards verified.");
    }
    private static void checkTower() {
        int seeds=0;
        java.util.Set<Integer> starts=new java.util.HashSet<>();
        for (long seed=0;seed<400;seed++) {
            TowerPath board=TowerPath.create(seed*7919+13);
            int free=Integer.bitCount(board.free());
            require(free>=12 && free<=14 && !board.isBlocked(board.start) && board.solution.length==free);
            require(TowerPath.countRoutes(board.blocked,board.start,9)>=1 && TowerPath.countRoutes(board.blocked,board.start,9)<=8);
            int seen=0;
            for (int i=0;i<board.solution.length;i++) {
                int tile=board.solution[i];
                require(!board.isBlocked(tile) && (seen>>tile&1)==0);
                seen|=1<<tile;
                if (i>0) require(Math.abs(TowerPath.x(tile)-TowerPath.x(board.solution[i-1]))+Math.abs(TowerPath.z(tile)-TowerPath.z(board.solution[i-1]))==1);
            }
            require(seen==board.free() && board.solution[0]==board.start);
            int other=-1;
            for (int t=0;t<TowerPath.CELLS && other<0;t++) if (!board.isBlocked(t) && t!=board.start) other=t;
            require(board.enter(other)==TowerPath.Step.WRONG_START && board.visited()==0);
            int blockedTile=-1;
            for (int t=0;t<TowerPath.CELLS && blockedTile<0;t++) if (board.isBlocked(t)) blockedTile=t;
            require(board.enter(blockedTile)==TowerPath.Step.OUT && board.enter(-1)==TowerPath.Step.OUT);
            for (int i=0;i<board.solution.length;i++) {
                require(board.enter(board.solution[i])==TowerPath.Step.NEW);
                require(board.complete()==(i==board.solution.length-1));
            }
            require(board.enter(board.start)==TowerPath.Step.REVISIT);
            board.reset();
            require(board.visited()==0 && !board.complete());
            board.restore(0xFFFF);
            require(board.visited()==board.free());
            starts.add(board.blocked);
            seeds++;
        }
        require(seeds==400 && starts.size()>50);
        for (EnumFacing facing:EnumFacing.HORIZONTALS) {
            NecromancerTower.Tower tower=new NecromancerTower.Tower(new BlockPos(100,70,-40),facing);
            for (int lx=-9;lx<=9;lx+=3) for (int lz=-9;lz<=9;lz+=2) {
                BlockPos pos=tower.pos(lx,5,lz);
                net.minecraft.util.math.Vec3d at=new net.minecraft.util.math.Vec3d(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
                require(Math.abs(tower.localX(at)-lx)<1e-9 && Math.abs(tower.localZ(at)-lz)<1e-9 && pos.getY()==75);
            }
            for (int chamber=0;chamber<tower.chambers()-1;chamber++) {
                int z=tower.holeZ(chamber);
                require(z*z<tower.inner()*tower.inner() && (z+(z>0?1:-1))*(z+(z>0?1:-1))>tower.inner()*tower.inner());
            }
            require(tower.resetPlate().getY()==70);
        }
        for (EnumFacing facing:new EnumFacing[]{EnumFacing.NORTH,EnumFacing.WEST}) {
            NecromancerTower.Tower tower=new NecromancerTower.Tower(new BlockPos(0,64,0),facing);
            double inner=tower.inner(), outer=tower.outer();
            int last=tower.chambers()-1;
            for (int rel=NecromancerTower.FIRST_LAYER;rel<=tower.lastLayer();rel++) {
                // The crown of a wide tower is broader than the shaft and starts with the floor that carries it.
                boolean crown=tower.wide() && rel>=last*NecromancerTower.CHAMBER-1;
                double in=crown ? NecromancerTower.BOSS_INNER : inner, out=crown ? NecromancerTower.BOSS_OUTER : outer;
                double disc=crown ? NecromancerTower.BOSS_OUTER+.4 : tower.disc();
                int chamber=Math.min(rel/NecromancerTower.CHAMBER,last), ry=rel-chamber*NecromancerTower.CHAMBER;
                boolean floor=ry==(chamber==last ? tower.bossHeight() : NecromancerTower.CHAMBER)-1;
                int openRing=0, slab=0;
                for (int lx=-tower.reach();lx<=tower.reach();lx++) for (int lz=-tower.reach();lz<=tower.reach();lz++) {
                    IBlockState s=NecromancerTower.blockAt(tower,lx,rel,lz);
                    double d2=lx*lx+lz*lz;
                    if (d2>disc*disc) { require(s==null); continue; }
                    boolean air=s!=null && s.getBlock()==Blocks.AIR;
                    if (rel<0) { require(s!=null && !air); continue; }
                    if (rel==tower.lastLayer()) continue;
                    if (floor) {
                        slab++;
                        boolean hole=chamber<last && lx==0 && lz==tower.holeZ(chamber);
                        require(s!=null && (hole ? s.getBlock()==Blocks.IRON_BARS : !air));
                    } else if (d2<=in*in) {
                        require(air);
                    } else if (d2<=out*out) {
                        if (air || s.getBlock()==Blocks.IRON_BARS) openRing++;
                    }
                }
                if (rel>=0 && rel!=tower.lastLayer() && !floor) {
                    // Only the doorway of the ground chamber and the barred slits of the upper ones open the wall.
                    if (chamber==0) require(ry<=2 ? openRing>0 : openRing==0);
                    else require((ry==4 || ry==5) ? openRing>0 : openRing==0);
                } else if (rel>=0 && floor && rel!=tower.lastLayer()) require(slab>100);
            }
            // The doorway reaches the floor chamber from outside and the ladders stand inside against a wall.
            for (int z=-tower.reach();z<=-(int)Math.floor(tower.inner());z++) for (int x=-1;x<=1;x++) for (int rel=0;rel<=2;rel++) {
                IBlockState s=NecromancerTower.blockAt(tower,x,rel,z);
                require(x*x+z*z>tower.outer()*tower.outer() ? s==null : s!=null && s.getBlock()==Blocks.AIR);
            }
            for (int chamber=0;chamber<tower.chambers()-1;chamber++) {
                int z=tower.holeZ(chamber), wall=z+(z>0?1:-1);
                require(NecromancerTower.blockAt(tower,0,chamber*10+4,z).getBlock()==Blocks.AIR);
                require(NecromancerTower.blockAt(tower,0,chamber*10+4,wall).getBlock()!=Blocks.AIR && NecromancerTower.blockAt(tower,0,chamber*10+4,wall).getBlock()!=Blocks.IRON_BARS);
            }
            // Every path tile lies inside the chamber.
            for (int tile=0;tile<TowerPath.CELLS;tile++) {
                int x0=-4+2*TowerPath.x(tile), z0=-4+2*TowerPath.z(tile);
                for (int dx=0;dx<2;dx++) for (int dz=0;dz<2;dz++) {
                    int lx=x0+dx, lz=z0+dz;
                    require(lx*lx+lz*lz<inner*inner && NecromancerTower.blockAt(tower,lx,0,lz).getBlock()==Blocks.AIR);
                }
            }
        }        NecromancerTower data=new NecromancerTower("necrocraft_necromancer_towers");
        NecromancerTower.Tower a=new NecromancerTower.Tower(new BlockPos(500,64,500),EnumFacing.EAST);
        a.built=a.layers();
        a.decorated=true;
        a.pathSolved=true;
        a.wave=2;
        a.mobs.add(new java.util.UUID(1,2));
        a.boss=new java.util.UUID(3,4);
        a.path.enter(a.path.start);
        NecromancerTower.Tower b=new NecromancerTower.Tower(new BlockPos(-900,70,12),EnumFacing.NORTH);
        b.bossDead=true;
        b.wavesCleared=true;
        data.towers.add(a);
        data.towers.add(b);
        NecromancerTower loaded=new NecromancerTower("necrocraft_necromancer_towers");
        loaded.readFromNBT(data.writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        NecromancerTower.Tower la=loaded.at(a.base), lb=loaded.at(b.base);
        require(loaded.towers.size()==2 && la!=null && lb!=null && la.facing==EnumFacing.EAST);
        require(la.built==la.layers() && la.version==a.version && a.version==4 && la.decorated && la.pathSolved && !la.wavesCleared && la.wave==2);
        require(la.mobs.contains(new java.util.UUID(1,2)) && new java.util.UUID(3,4).equals(la.boss));
        require(la.path.visited()==a.path.visited() && la.path.blocked==a.path.blocked && la.path.start==a.path.start);
        require(lb.bossDead && lb.wavesCleared && !lb.pathSolved && lb.boss==null);
        require(loaded.tooClose(new BlockPos(600,64,500)) && !loaded.tooClose(new BlockPos(500+NecromancerTower.SPACING+10,64,500)));
        require(loaded.around(new BlockPos(505,70,500))==la && loaded.around(new BlockPos(520,70,500))==null);
        // Hourglass levers: some order works, some do not, and the state survives a save.
        int solutions=TowerLevers.solutions();
        require(solutions>=1 && solutions<=12);
        int bigSolutions=TowerLevers.solutions(TowerLevers.BIG_POSITIONS,TowerLevers.BIG_HOLD);
        require(bigSolutions>=1 && bigSolutions<=12);
        TowerLevers lv=new TowerLevers();
        lv.pull(0,100); lv.pull(2,110);
        require(lv.active(0,120) && lv.active(2,120) && lv.remaining(0,120)==75 && lv.remaining(2,120)==140);
        require(lv.remaining(0,120)>0);
        lv.pull(1,120); lv.pull(3,125);
        require(!lv.active(0,200) && lv.active(2,200));
        for (int fixedBase=0;fixedBase<40;fixedBase++) {
            NecromancerTower.Tower five=new NecromancerTower.Tower(new BlockPos(fixedBase*37,64,-fixedBase*11),EnumFacing.HORIZONTALS[fixedBase&3]);
            require(five.chambers()==5 && five.kinds()[1]==NecromancerTower.Chamber.HOURGLASS && five.kinds()[2]==NecromancerTower.Chamber.TRIBUTE && five.bossChamber()==4);
            for (int i=0;i<TowerLevers.COUNT;i++) {
                int lx=five.leverSpots()[i][0], lz=five.leverSpots()[i][1];
                require(lx*lx+lz*lz<five.inner()*five.inner());
                BlockPos lever=five.lever(i), wall=five.leverWall(i);
                require(lever.getY()==64+12 && wall.getY()==lever.getY() && lever.distanceSq(wall)==1);
                // the wall lies in the stone ring and the lever in the open air
                int wx=0, wz=0;
                for (int ax=-13;ax<=13;ax++) for (int az=-13;az<=13;az++) if (five.pos(ax,12,az).equals(wall)) { wx=ax; wz=az; }
                IBlockState s=NecromancerTower.blockAt(five,wx,12,wz);
                require(s!=null && s.getBlock()!=Blocks.AIR && s.getBlock()!=Blocks.IRON_BARS);
                require(NecromancerTower.blockAt(five,lx,12,lz).getBlock()==Blocks.AIR && NecromancerTower.blockAt(five,lx,13,lz).getBlock()==Blocks.AIR);
                require(NecromancerTower.blockAt(five,wx,13,wz).getBlock()!=Blocks.AIR);
            }
            for (int altar=0;altar<3;altar++) {
                int ax=five.altarSpots()[altar][0], az=five.altarSpots()[altar][1];
                require(ax*ax+az*az<five.inner()*five.inner()-4);
                require(five.need(altar)>=NecromancerTower.OFFERING_BASE[altar] && five.need(altar)<NecromancerTower.OFFERING_BASE[altar]+3);
            }
            require(five.holeZ(0)==10 && five.holeZ(1)==-10 && five.holeZ(2)==10 && five.holeZ(3)==-10);
            require(five.lastLayer()==40+five.bossHeight() && five.bossPos().getY()==64+40);
        }
        NecromancerTower.Tower five=new NecromancerTower.Tower(new BlockPos(5,64,5),EnumFacing.SOUTH);
        five.built=five.layers(); five.pathSolved=true; five.hourglassSolved=true; five.given[0]=3; five.given[2]=1;
        five.levers.pull(1,500);
        NecromancerTower.Tower legacy=new NecromancerTower.Tower(new BlockPos(900,64,900),EnumFacing.WEST,1);
        require(legacy.chambers()==3 && legacy.lastLayer()==30 && legacy.layers()==35 && legacy.bossPos().getY()==84);
        NecromancerTower fresh=new NecromancerTower("necrocraft_necromancer_towers");
        fresh.towers.add(five); fresh.towers.add(legacy);
        NecromancerTower reread=new NecromancerTower("necrocraft_necromancer_towers");
        reread.readFromNBT(fresh.writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        NecromancerTower.Tower r5=reread.at(five.base), rl=reread.at(legacy.base);
        require(r5.version==five.version && r5.hourglassSolved && !r5.tributeSolved && r5.given[0]==Math.min(3,r5.need(0)) && r5.given[2]==1 && r5.levers.active(1,501));
        require(rl.version==1 && rl.chambers()==3);
        net.minecraft.nbt.NBTTagCompound oldSave=fresh.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
        net.minecraft.nbt.NBTTagList oldList=oldSave.getTagList("Towers",10);
        net.minecraft.nbt.NBTTagCompound oldRow=oldList.getCompoundTagAt(1);
        oldRow.removeTag("Version"); oldRow.removeTag("Given"); oldRow.removeTag("LeverUntil"); oldRow.removeTag("HourglassSolved");
        NecromancerTower old=new NecromancerTower("necrocraft_necromancer_towers");
        old.readFromNBT(oldSave);
        require(old.at(legacy.base).version==1 && old.at(legacy.base).built==Math.min(35,legacy.built));
        checkMineGate();
        {
            java.util.Random shape=new java.util.Random(5);
            require(SoulMeteor.crater(0,shape).getBlock()==Blocks.OBSIDIAN && SoulMeteor.crater(SoulMeteor.RADIUS+1,shape)==null && SoulMeteor.crater(2,shape)!=null && SoulMeteor.crater(3,shape)!=null);
        }
        System.out.println("Tower: 400 solvable path boards, geometry and saved state verified.");
    }
    private static void checkMineGate() {
        for (LairPortalKind kind:LairPortalKind.values()) {
            for (boolean eastWest:new boolean[]{false,true}) {
                for (int salt=0;salt<12;salt++) {
                    // The gate stands in clear air, the visitor lands inside the tunnel and the way in is open.
                    for (int lx=-1;lx<=1;lx++) for (int y=0;y<=3;y++) {
                        IBlockState s=MineGate.blockAt(kind,lx,y,0,eastWest,salt);
                        require(s!=null && s.getBlock()==Blocks.AIR);
                    }
                    for (int lz=-7;lz<=-1;lz++) for (int y=1;y<=2;y++) {
                        IBlockState s=MineGate.blockAt(kind,0,y,lz,eastWest,salt);
                        require(s!=null && s.getBlock()==Blocks.AIR);
                    }
                    require(MineGate.blockAt(kind,0,0,-2,eastWest,salt).getBlock()==Blocks.RAIL);
                    require(MineGate.blockAt(kind,0,-1,-2,eastWest,salt).getBlock()!=Blocks.AIR);
                    for (int lx=-1;lx<=1;lx++) for (int y=0;y<=3;y++) require(MineGate.blockAt(kind,lx,y,1,eastWest,salt).getBlock()!=Blocks.AIR);
                    for (int y=0;y<=3;y++) require(MineGate.blockAt(kind,3,y,-3,eastWest,salt).getBlock()!=Blocks.AIR && MineGate.blockAt(kind,-3,y,-3,eastWest,salt).getBlock()!=Blocks.AIR);
                    require(MineGate.blockAt(kind,2,1,-5,eastWest,salt).getBlock()==Blocks.OAK_FENCE
                            || MineGate.blockAt(kind,2,1,-5,eastWest,salt).getBlock()==Blocks.DARK_OAK_FENCE
                            || MineGate.blockAt(kind,2,1,-5,eastWest,salt).getBlock()==Blocks.JUNGLE_FENCE
                            || MineGate.blockAt(kind,2,1,-5,eastWest,salt).getBlock()==Blocks.SPRUCE_FENCE);
                    require(MineGate.blockAt(kind,0,3,-7,eastWest,salt).getBlock()==Blocks.PLANKS);
                    require(MineGate.blockAt(kind,9,0,0,eastWest,salt)==null && MineGate.blockAt(kind,0,0,-9,eastWest,salt)==null && MineGate.blockAt(kind,0,0,3,eastWest,salt)==null);
                }
            }
        }
        System.out.println("Mine gate: tunnel, frames and walls verified for every lair kind.");
    }

    private static void checkNests() {
        SpiderNests data=new SpiderNests("necrocraft_spider_nests");
        SpiderNests.Nest a=new SpiderNests.Nest(new BlockPos(100,70,100),3);
        a.guardian=new java.util.UUID(5,6);
        SpiderNests.Nest b=new SpiderNests.Nest(new BlockPos(-400,64,20),9);
        b.cleared=true;
        data.nests.add(a);
        data.nests.add(b);
        SpiderNests loaded=new SpiderNests("necrocraft_spider_nests");
        loaded.readFromNBT(data.writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        require(loaded.nests.size()==2 && loaded.at(a.chest)!=null && loaded.at(a.chest).kind==3 && !loaded.at(a.chest).cleared);
        require(a.guardian.equals(loaded.at(a.chest).guardian));
        require(loaded.at(b.chest).cleared && loaded.at(b.chest).kind==9%SpiderNests.KINDS && loaded.at(b.chest).guardian==null);
        require(loaded.at(new BlockPos(1,1,1))==null);
        require(loaded.tooClose(new BlockPos(150,80,100)) && !loaded.tooClose(new BlockPos(100+SpiderNests.SPACING+5,80,100)));
        System.out.println("Nests: saved state, spacing and guardian kinds verified.");
    }
    private static void checkValveMotion() {
        require(PumpMotion.angle(-1, true) == 0 && PumpMotion.angle(0, false) == 132);
        require(PumpMotion.angle(PumpMotion.TURN, true) == 138);
        require(PumpMotion.angle(PumpMotion.DURATION, true) == 132 && PumpMotion.angle(500, false) == 0);
        float previous = 0;
        for (int i = 1; i <= PumpMotion.DURATION * 20; i++) {
            float age = i / 20F;
            float angle = PumpMotion.angle(age, true);
            require(Math.abs(angle - previous) <= .7F);
            require(age <= PumpMotion.TURN ? angle >= previous - .001F : angle <= previous + .001F);
            require(Math.abs(angle + PumpMotion.angle(age, false) - 132) < .001F);
            previous = angle;
        }
        net.minecraft.nbt.NBTTagCompound saved = new net.minecraft.nbt.NBTTagCompound();
        saved.setBoolean("OpenPose", true);
        saved.setLong("TurnStart", 123);
        PumpValveTile tile = new PumpValveTile();
        tile.readFromNBT(saved);
        net.minecraft.nbt.NBTTagCompound roundTrip = tile.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
        require(roundTrip.getBoolean("OpenPose") && roundTrip.getLong("TurnStart") == 123);
        System.out.println("Valve: sampled motion, settling and persisted target verified.");
    }

    private static void checkPipeConnections() {
        PlaguePipe pipe = (PlaguePipe) LairDecor.PLAGUE_PIPE;
        for (int mask = 0; mask < 64; mask++) {
            java.util.Set<BlockPos> neighbours = new java.util.HashSet<>();
            for (EnumFacing face : PlaguePipe.FACES) {
                if ((mask & (1 << face.ordinal())) != 0) neighbours.add(BlockPos.ORIGIN.offset(face));
            }
            IBlockAccess world = (IBlockAccess) Proxy.newProxyInstance(IBlockAccess.class.getClassLoader(),
                    new Class<?>[] {IBlockAccess.class}, (proxy, method, args) -> {
                        if (!method.getName().equals("getBlockState")) throw new AssertionError(method);
                        return neighbours.contains(args[0]) ? pipe.getDefaultState() : Blocks.STONE.getDefaultState();
                    });
            IBlockState actual = pipe.getActualState(pipe.getStateFromMeta(0), world, BlockPos.ORIGIN);
            for (EnumFacing face : PlaguePipe.FACES) {
                require(PlaguePipe.on(actual, face) == neighbours.contains(BlockPos.ORIGIN.offset(face)));
            }
            require(pipe.getMetaFromState(actual) == 0);
        }
        System.out.println("Pipe: verified all 64 adjacent combinations.");
    }

    private static void checkPipeLayout(IBlockState[] cells) {
        java.util.Set<BlockPos> network = new java.util.HashSet<>();
        for (int z = -152; z <= 66; z++) for (int y = 0; y <= 22; y++) for (int x = -30; x <= 30; x++) {
            if (get(cells,x,y,z) != LairDecor.PLAGUE_PIPE) continue;
            require(z > -128 && z < -103 && y >= 2 && (y == 9 || Math.abs(x) >= 10 || y == 2 && (z == -118 || z == -105)));
            network.add(new BlockPos(x,y,z));
        }
        require(network.size() > 65);
        java.util.ArrayDeque<BlockPos> work = new java.util.ArrayDeque<>();
        BlockPos start = new BlockPos(0,9,-126);
        require(network.remove(start));
        work.add(start);
        while (!work.isEmpty()) {
            BlockPos pos = work.remove();
            for (EnumFacing face : PlaguePipe.FACES) {
                BlockPos neighbor = pos.offset(face);
                if (network.remove(neighbor)) work.add(neighbor);
            }
        }
        require(network.isEmpty());
    }

    static void require(boolean ok) { if(!ok) throw new AssertionError(); }
}
