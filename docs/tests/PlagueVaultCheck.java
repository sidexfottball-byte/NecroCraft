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
            require(husk==1 && large==1 && sail==1 && tether>=12);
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

    public static void main(String[] args) throws Exception {
        require(PlagueLightTint.color(15 << 20) == 0xFFFFFF);
        for (int level = 3; level <= 15; level++) {
            int color = PlagueLightTint.color(level << 4);
            require(color < PlagueLightTint.color((level - 1) << 4));
            require((color & 0xFF00) == 0xFF00 && color == PlagueLightTint.color((15 << 20) | (level << 4)));
        }
        Bootstrap.register();
        LairDecor.registerTile();
        checkGreyDecor();
        checkSquadControl();
        checkHarpoonRecipes();
        checkValveMotion();
        checkPipeConnections();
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
        require(PlagueWallFight.wave(1)==2 && PlagueWallFight.wave(10)==5);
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
        for(int ticks=9;ticks<=20;ticks++) for(int angle=0;angle<360;angle+=15) {
            double rad=Math.toRadians(angle);
            net.minecraft.util.math.Vec3d target=new net.minecraft.util.math.Vec3d(Math.cos(rad)*9,1.14,Math.sin(rad)*9);
            net.minecraft.util.math.Vec3d launch=EntityAcidSpider.launchVelocity(mouth,target,ticks);
            require(EntityAcidSpider.trajectory(mouth,launch,ticks).squareDistanceTo(target)<1.e-12);
            require(EntityAcidSpider.trajectory(mouth,launch,ticks/2).y>Math.max(mouth.y,target.y));
        }
        require(EntityAcidSpider.critical(7F,32F) && !EntityAcidSpider.critical(7.1F,32F));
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
    }

    private static void checkOverflow(QueenDungeonBuilder.Plan plan, IBlockState[] cells) throws Exception {
        PlagueOverflow room=PlagueOverflow.read(plan.overflow.write());
        require(room.origin.equals(plan.overflow.origin) && room.forward==plan.overflow.forward && !room.complete());
        require(room.at(-4,1,PlagueOverflow.END).equals(plan.rooms[3].gate));
        require(plan.rooms[3].spawns.length==0 && !plan.arena.intersects(plan.rooms[3].bounds));
        for (int z=1;z<PlagueOverflow.END;z++) for (int x=-PlagueOverflow.EDGE;x<=PlagueOverflow.EDGE;x++) {
            require(get(cells,x,0,z-50)!=null);
            require(get(cells,x,1,z-50)==(PlagueOverflow.channel(z)<0 ? null : LairDecor.OVERFLOW_CHANNEL));
            require(get(cells,x,2,z-50)==(x==PlagueOverflow.LATCH_X && z==PlagueOverflow.END-1 ? LairDecor.OVERFLOW_LATCH : null));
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
        for (int i=0;i<PlagueOverflow.COUNT;i++) {
            int[] ticks=new int[3];
            for (int t=0;t<PlagueOverflow.CYCLE;t++) {
                int phase=room.phase(t,i);
                ticks[phase]++;
                require(room.phase(t+PlagueOverflow.CYCLE,i)==phase);
                if (phase==2 && room.phase(t-1,i)!=2) require(room.phase(t-40,i)==1 && room.phase(t-41,i)==0);
            }
            require(java.util.Arrays.equals(ticks,new int[]{60,40,60}));
        }
        if (room.forward==EnumFacing.SOUTH) try (PrintWriter out=new PrintWriter("build/plague-overflow-layout.txt")) {
            out.printf("%d %d %d%n",PlagueOverflow.EDGE,PlagueOverflow.END,PlagueOverflow.LATCH_X);
            for (int t=0;t<PlagueOverflow.CYCLE;t+=20)
                out.printf("%d %d %d %d%n",t,room.phase(t,0),room.phase(t,1),room.phase(t,2));
            for (int z=0;z<=PlagueOverflow.END;z++) out.println(PlagueOverflow.channel(z));
        }
        require(room.stop() && !room.stop());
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
                if (i!=target[p]) require(room.touch(i)==(room.glyph(i)<p ? PlagueOssuary.Result.ALREADY : PlagueOssuary.Result.WRONG));
            }
            require(room.progress()==p && room.touch(target[p])==PlagueOssuary.Result.MATCH);
            require(room.state(target[p]).getValue(LairDecor.MURAL_STATE)==2);
        }
        require(PlagueOssuary.read(room.write()).complete() && !PlagueOssuary.read(room.write()).cleared());
        java.util.UUID actual=new java.util.UUID(1,2), wrong=new java.util.UUID(2,1);
        net.minecraft.nbt.NBTTagCompound record=room.write();record.setUniqueId("CrystalGuardian",actual);
        PlagueOssuary fight=PlagueOssuary.read(record);
        require(fight.owns(actual) && !fight.defeat(wrong) && !fight.cleared());
        require(fight.defeat(actual) && !fight.defeat(actual) && PlagueOssuary.read(fight.write()).cleared());
        record.removeTag("CrystalFight");record.removeTag("CrystalGuardian");
        require(PlagueOssuary.read(record).cleared());
        record.setInteger("Step",2);fight=PlagueOssuary.read(record);
        require(fight.touch(target[2])==PlagueOssuary.Result.MATCH && !fight.cleared());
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
        System.out.println("Ossuary: covered panels, sequence, guardian pads, directional armor and progress migration verified.");
    }

    private static void checkGallery(QueenDungeonBuilder.Plan plan, IBlockState[] cells) throws Exception {
        PlagueGallery g = plan.gallery;
        require(g!=null && plan.rooms[1].spawns.length==0 && Integer.bitCount(g.active)==3);
        final int front=-102;
        int count=0, traps=0;
        for (int i=0;i<PlagueGallery.COUNT;i++) {
            int x=PlagueGallery.x(i), z=front+PlagueGallery.z(i);
            require(g.index(g.socket(i))==i && get(cells,x,2,z)==LairDecor.GALLERY_COCOON);
            require(get(cells,x,1,z)==null && get(cells,x,0,z)!=null);
            require(get(cells,x,3,z)==(g.active(i) ? LairDecor.GALLERY_THREAD : LairDecor.CHAIN));
            if (g.active(i)) {
                require(state(cells,x,3,z).getValue(LairDecor.THREAD_AXIS)==2);
                for (int n=z;n<=front+PlagueGallery.END;n++) {
                    IBlockState s=state(cells,x,4,n);
                    require(s.getBlock()==LairDecor.GALLERY_THREAD && s.getValue(LairDecor.THREAD_AXIS)==(g.forward.getAxis()==EnumFacing.Axis.X ? 1 : 0));
                }
            }
            if (g.trap(i)) {
                require(!g.active(i) && get(cells,x,1,z+1)==null && get(cells,x,2,z+1)==null && get(cells,x,0,z+1)!=null);
                traps++;
            }
        }
        require(traps==2);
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
        for (int seed=0;seed<30;seed++) {
            java.util.List<Integer> order = new java.util.ArrayList<>();
            for (int i=0;i<9;i++) order.add(i);
            java.util.Collections.shuffle(order,new java.util.Random(seed));
            PlagueGallery round=PlagueGallery.read(g.write());
            count=0;
            for (int i:order) {
                require(round.touch(i));
                round=PlagueGallery.read(round.write());
                require(!round.touch(i) && round.progress()==(count+=g.active(i) ? 1 : 0) && round.complete()==(count==3));
                require(!round.cleared());
            }
            java.util.UUID actual=new java.util.UUID(10,seed),wrong=new java.util.UUID(11,seed);
            net.minecraft.nbt.NBTTagCompound gallery=round.write();gallery.setUniqueId("Incubator",actual);
            round=PlagueGallery.read(gallery);
            require(round.owns(actual) && !round.defeat(wrong) && !round.cleared());
            require(round.defeat(actual) && !round.defeat(actual) && PlagueGallery.read(round.write()).cleared());
            gallery.removeTag("IncubatorFight");gallery.removeTag("Incubator");
            require(PlagueGallery.read(gallery).cleared());
        }
        if (g.forward==EnumFacing.SOUTH) try (PrintWriter out=new PrintWriter("build/plague-gallery-geometry.txt")) {
            for (int z=1;z<=25;z++) {
                for (int x=-16;x<=16;x++) {
                    Block b=get(cells,x,2,front+z);
                    out.print(b==LairDecor.GALLERY_COCOON ? (get(cells,x,3,front+z)==LairDecor.GALLERY_THREAD ? 'T' : 'o')
                            : b==SpiderGate.BLOCK ? 'G' : get(cells,x,4,front+z)==LairDecor.GALLERY_THREAD ? '|' : '.');
                }
                out.println();
            }
        }
        System.out.println("Gallery: nine cocoons, three continuous tethers, two traps and saved progress in shuffled orders verified.");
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
        for (Block fixture : new Block[]{LairDecor.PLAGUE_GAUGE,LairDecor.PLAGUE_SIGHT,LairDecor.PLAGUE_OUTLET}) {
            for (EnumFacing f : EnumFacing.HORIZONTALS) for (boolean active : new boolean[]{true,false}) {
                IBlockState s = LairDecor.onWall(fixture,f).withProperty(LairDecor.PUMP_ACTIVE,active);
                require(fixture.getStateFromMeta(fixture.getMetaFromState(s)) == s);
            }
        }
        System.out.println("Pump: routes, mirrored solutions, reversible relief, bad valve order, legacy and persisted stages verified.");
    }

    private static PlaguePumpRoom turn(PlaguePumpRoom pump, int valve, long time, boolean pose) {
        require(pump.begin(valve,time) && pump.pendingPose() == pose && !pump.begin(valve ^ 1,time+1));
        PlaguePumpRoom restored = PlaguePumpRoom.read(pump.write());
        require(restored.valve(valve).equals(pump.valve(valve)) && restored.pendingPose() == pose && restored.mirrored == pump.mirrored);
        require(!restored.advance(time+PumpMotion.DURATION-1) && restored.advance(time+PumpMotion.DURATION));
        return restored;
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
