package studio.osx2.necrocraft;

import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.BlockStone;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.border.WorldBorder;

import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import java.util.function.IntUnaryOperator;

final class QueenDungeonBuilder {
    private static final String TEXT = "necrocraft.queen_dungeon.";
    // Keep the original arena coordinates and prepend the encounter wing at negative local depths.
    private static final int START = -72;
    private static final int PLAGUE_START = -152;
    static final int PLAGUE_HEIGHT = 22;
    private static final int FOYER_END = START + 11;
    private static final int[] GATE_DEPTHS = {START + 25, START + 38, START + 52, START + 67};
    private static final IBlockState BRICK = Blocks.STONEBRICK.getDefaultState();
    private static final IBlockState MOSS = BRICK.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
    private static final IBlockState CRACKED = BRICK.withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);
    private static final IBlockState ROCK = Blocks.STONE.getDefaultState();
    private static final IBlockState ANDESITE = ROCK.withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE);
    private static final IBlockState RUBBLE = Blocks.COBBLESTONE.getDefaultState();
    private static final IBlockState NETHER = Blocks.NETHER_BRICK.getDefaultState();
    private static final IBlockState RED_BRICK = Blocks.RED_NETHER_BRICK.getDefaultState();
    private static final IBlockState OBSIDIAN = Blocks.OBSIDIAN.getDefaultState();
    private static final IBlockState GLOW = Blocks.GLOWSTONE.getDefaultState();
    private static final IBlockState WHITE_LIGHT = Blocks.SEA_LANTERN.getDefaultState();
    private static final IBlockState WEB = Blocks.WEB.getDefaultState();
    private static final IBlockState PURPUR = Blocks.PURPUR_BLOCK.getDefaultState();
    private static final IBlockState END_BRICK = Blocks.END_BRICKS.getDefaultState();

    static final class Room {
        final AxisAlignedBB bounds;
        final BlockPos gate;
        final BlockPos[] spawns;

        Room(AxisAlignedBB bounds, BlockPos gate, BlockPos[] spawns) {
            this.bounds = bounds;
            this.gate = gate;
            this.spawns = spawns;
        }
    }

    static final class Plan {
        final QueenVariant variant;
        final BlockPos entry, home, rematch;
        final AxisAlignedBB bounds, arena;
        final Room[] rooms;
        BlockPos echoEntry, echoCenter;
        PlaguePumpRoom pump;
        PlagueGallery gallery;
        PlagueOssuary ossuary;
        PlagueOverflow overflow;
        BlockPos respite;
        PlagueArena plagueArena;

        private Plan(QueenVariant variant, BlockPos entry, BlockPos home, BlockPos rematch,
                     AxisAlignedBB bounds, AxisAlignedBB arena, Room[] rooms) {
            this.variant = variant;
            this.entry = entry;
            this.home = home;
            this.rematch = rematch;
            this.bounds = bounds;
            this.arena = arena;
            this.rooms = rooms;
        }
    }

    private final BlockPos origin;
    private final EnumFacing forward, right;
    private final int halfWidth, height, back, width, start;
    private final AxisAlignedBB bounds;
    // Compose into local cells before writing any world blocks. Null cells stay empty.
    private final IBlockState[] cells;

    private QueenDungeonBuilder(EntityPlayerMP player, BlockPos floor, EnumFacing forward,
                                int halfWidth, int height, int back) throws CommandException {
        this(player, floor, forward, halfWidth, height, back, START);
    }

    private QueenDungeonBuilder(EntityPlayerMP player, BlockPos floor, EnumFacing forward,
                                int halfWidth, int height, int back, int start) throws CommandException {
        this(floor, forward, halfWidth, height, back, start);
        preflight(player.getServerWorld(), player);
    }

    private QueenDungeonBuilder(BlockPos floor, EnumFacing forward, int halfWidth, int height, int back, int start) {
        this.forward = forward;
        this.right = forward.rotateY();
        this.origin = floor;
        this.halfWidth = halfWidth;
        this.height = height;
        this.back = back;
        this.width = 2 * halfWidth + 1;
        this.start = start;
        this.bounds = volume(start);
        this.cells = new IBlockState[width * (height + 1) * (back - start + 1)];
    }

    static LairBuildWork prepare(EntityPlayerMP player, QueenVariant variant, BlockPos floor, EnumFacing forward,
                                 Consumer<Plan> finish) throws CommandException {
        QueenDungeonBuilder layout;
        Plan plan;
        switch (variant) {
            case CRIMSON:
                layout = new QueenDungeonBuilder(player, floor, forward, 17, 11, 49);
                plan = layout.crimson();
                break;
            case PLAGUE:
                layout = new QueenDungeonBuilder(player, floor, forward, 30, PLAGUE_HEIGHT, 66, PLAGUE_START);
                plan = layout.plague();
                break;
            case ABYSS:
                layout = new QueenDungeonBuilder(player, floor, forward, 18, 12, 52);
                plan = layout.abyss();
                break;
            case VOID:
                layout = new QueenDungeonBuilder(player, floor, forward, 18, 16, 55);
                plan = layout.voidRuin(EchoVaultSequence.selected(player.world.getSeed(), floor.toLong()));
                break;
            default:
                throw new IllegalArgumentException(variant.name());
        }
        WorldServer world = player.getServerWorld();
        return layout.work(world, player, () -> {
            int design = gateDesign(variant);
            for (int i = 0; i < plan.rooms.length; i++) {
                SpiderLairCommand.linkGate(world, plan.rooms[i].gate, forward, design, i == plan.rooms.length - 1, false);
            }
            finish.accept(plan);
        });
    }

    private static int gateDesign(QueenVariant variant) {
        int first = SpiderGateTile.FIRST_THEMED_DESIGN;
        switch (variant) {
            case CRIMSON: return first;
            case PLAGUE: return first + 1;
            case VOID: return first + 2;
            case ABYSS: return first + 3;
            default: throw new IllegalArgumentException(variant.name());
        }
    }

    private Plan crimson() {
        IBlockState red = clay(EnumDyeColor.RED);
        IBlockState coal = clay(EnumDyeColor.BLACK);
        hall(-7, 7, 0, 8, 6, NETHER);
        doorway(-7, 7, 0, 6, -2, 2, 1, 4, RED_BRICK);
        doorway(-7, 7, 8, 6, -4, 4, 1, 4, RED_BRICK);
        hall(-5, 5, 9, 16, 6, NETHER);
        for (int z : new int[]{3, 7, 11, 15}) {
            int side = z <= 7 ? 6 : 4;
            put(-side, 3, z, GLOW);
            put(side, 3, z, GLOW);
            box(-side, 5, z, side, 5, z, RED_BRICK);
        }
        hall(-halfWidth, halfWidth, 17, back, height, NETHER);
        doorway(-halfWidth, halfWidth, 17, height, -4, 4, 1, 5, RED_BRICK);
        box(-halfWidth, 1, back, halfWidth, height, back, RED_BRICK);

        // Flush battle squares leave a full cross of unobstructed charge and knockback lanes.
        for (int side : new int[]{-1, 1}) {
            int left = side < 0 ? -13 : 6;
            int right = side < 0 ? -6 : 13;
            for (int start : new int[]{22, 37}) {
                box(left, 0, start, right, 0, start + 7, RED_BRICK);
                box(left + 1, 0, start + 1, right - 1, 0, start + 6, coal);
                box(left + 2, 0, start + 2, right - 2, 0, start + 5, red);
                put(left + 1, 0, start + 1, GLOW);
                put(right - 1, 0, start + 6, GLOW);
            }
            for (int z : new int[]{21, 30, 36, 45}) {
                column(side * 16, z, 1, 9, RED_BRICK);
                column(side * 15, z, 1, 3, OBSIDIAN);
                put(side * 15, 4, z, GLOW);
                column(side * 15, z, 5, 8, red);
            }
        }
        for (int z : new int[]{18, 32, 47}) {
            box(-16, 10, z, 16, 10, z, RED_BRICK);
            put(-5, 9, z, GLOW);
            put(5, 9, z, GLOW);
        }
        box(-7, 2, 48, 7, 2, 48, OBSIDIAN);
        box(-5, 3, 48, 5, 5, 48, coal);
        for (int x : new int[]{-4, 4}) {
            column(x, 48, 3, 8, RED_BRICK);
            put(x, 6, 47, GLOW);
        }
        sigil(0, 0, 33, RED_BRICK, red);
        return plan(QueenVariant.CRIMSON, 1, 33, 17, NETHER, RED_BRICK, red, GLOW);
    }

    private Plan plague() {
        int foyerEnd = -129;
        int[] rears = {-103, -77, -51, -25};
        int[] edges = {15, 17, 19, 21};
        plagueVault(14, start, foyerEnd, 12, 5);
        doorway(-14, 14, start, 12, -3, 3, 1, 6, CRACKED);
        doorway(-14, 14, foyerEnd, 12, -2, 1, 1, SpiderGate.HEIGHT, MOSS);
        sigil(4, 0, start + 9, MOSS, LairDecor.PLAGUE_LIGHT.getDefaultState());
        story(13,3,start+11,right.getOpposite(),0);

        Room[] rooms = new Room[rears.length];
        PlaguePumpRoom pump = PlaguePumpRoom.create(at(0, 0, foyerEnd + 1), forward);
        PlagueGallery gallery = PlagueGallery.create(at(0, 0, rears[0] + 1), forward);
        PlagueOssuary ossuary = new PlagueOssuary(at(0,0,rears[1]+1),forward);
        PlagueOverflow overflow = new PlagueOverflow(at(0,0,rears[2]+1),forward);
        int front = foyerEnd + 1;
        for (int i = 0; i < rooms.length; i++) {
            int rear = rears[i], edge = edges[i], roof = 13 + i;
            boolean grand = i == rooms.length - 1;
            int left = SpiderLairLayout.gateX(grand);
            int right = left + (grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH) - 1;
            int gateHeight = grand ? SpiderGate.BOSS_HEIGHT : SpiderGate.HEIGHT;
            plagueVault(edge, front, rear, roof, 7);
            if (i == 0) plaguePipework(front, pump);
            if (i == 1) plagueGallery(front,gallery);
            doorway(-edge, edge, front, roof, -2, 1, 1, SpiderGate.HEIGHT, MOSS);
            doorway(-edge, edge, rear, roof, left, right, 1, gateHeight, MOSS);
            box(left, 1, rear, right, gateHeight, rear, SpiderGate.BLOCK.getDefaultState());
            if (i == 2) {
                for (int n=0;n<PlagueOssuary.COUNT;n++) {
                    int x=PlagueOssuary.x(n), z=front+PlagueOssuary.z(n);
                    put(x,2,z,ossuary.state(n));
                    put(x,1,z,null);
                    put(x,0,z,LairDecor.PLAGUE_LIGHT.getDefaultState());
                }
            }
            if (i==3) plagueOverflow(front,overflow);
            story(1-edge,3,front+11,this.right,i+1);
            story(edge-1,3,front+13,this.right.getOpposite(),i+1);
            BlockPos[] spawns = new BlockPos[0];
            rooms[i] = new Room(volume(2 - edge, 1, front + 1, edge - 2, roof - 3, rear - 1),
                    at(left, 1, rear), spawns);
            front = rear + 1;
        }

        int arenaFront = 0;
        plagueVault(18, front, arenaFront - 1, 15, 18);
        doorway(-18, 18, front, 15, -4, 3, 1, SpiderGate.BOSS_HEIGHT, MOSS);
        doorway(-18, 18, arenaFront - 1, 15, -5, 5, 1, 7, CRACKED);
        plagueRespite(front, arenaFront - 1);
        story(-13,3,-2,forward.getOpposite(),0);
        story(-11,3,-2,forward.getOpposite(),3);
        story(-9,3,-2,forward.getOpposite(),4);
        story(9,3,-2,forward.getOpposite(),6);
        story(11,3,-2,forward.getOpposite(),5);
        story(13,3,-2,forward.getOpposite(),7);
        put(-6,1,-5,LairDecor.onWall(LairDecor.SEATED_REMAINS,forward.getOpposite()));

        plagueVault(halfWidth, arenaFront, back, height, halfWidth);
        doorway(-halfWidth, halfWidth, arenaFront, height, -4, 4, 1, 7, CRACKED);
        box(-halfWidth, 1, back, halfWidth, height - 1, back, MOSS);
        plagueRing();
        story(-10,5,1,forward,8);
        story(10,5,1,forward,5);
        dripstone(-14,19,26,2);
        dripstone(13,20,42,1);
        IBlockState mossRock = Blocks.MOSSY_COBBLESTONE.getDefaultState();
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == mossRock) cells[i] = LairDecor.PLAGUE_MOSS.getDefaultState();
            else if (cells[i] == MOSS) cells[i] = LairDecor.PLAGUE_BRICK.getDefaultState();
            else if (cells[i] == CRACKED) cells[i] = LairDecor.PLAGUE_CRACKED.getDefaultState();
        }
        Plan plan = new Plan(QueenVariant.PLAGUE, at(0, 1, start + 2), at(0, PlagueArena.FLOOR+1, PlagueArena.CENTER), at(4, 0, start + 9),
                bounds, volume(arenaFront), rooms);
        plan.pump = pump;
        plan.gallery = gallery;
        plan.ossuary = ossuary;
        plan.overflow = overflow;
        plan.respite = at(0,2,arenaFront-1);
        plan.plagueArena = new PlagueArena(plan.home,forward);
        return plan;
    }

    private void story(int x,int y,int z,EnumFacing face,int chapter) {
        put(x,y,z,LairDecor.onWall(LairDecor.STORY[chapter],face));
    }

    private void dripstone(int x,int y,int z,int stem) {
        put(x,y,z,LairDecor.DRIPSTONE.getDefaultState());
        column(x,z,y+1,y+stem,LairDecor.DRIPSTONE_ROOT.getDefaultState());
    }

    private void plagueRing() {
        IBlockState light=LairDecor.PLAGUE_LIGHT.getDefaultState();
        IBlockState stair=Blocks.STONE_BRICK_STAIRS.getDefaultState().withProperty(net.minecraft.block.BlockStairs.FACING,forward);
        for (int z=1;z<back;z++) for (int x=1-halfWidth;x<halfWidth;x++) {
            int d=z-PlagueArena.CENTER;
            boolean deck=PlagueArena.deck(x,d);
            for (int y=1;y<=16;y++) put(x,y,z,null);
            if (!deck) {
                put(x,1,z,LairDecor.PLAGUE_PIT.getDefaultState());
                continue;
            }
            boolean rim=PlagueArena.rim(x,d);
            int floor=Math.min(z,PlagueArena.FLOOR);
            for (int y=1;y<=floor;y++) put(x,y,z,y==floor && z<=3 ? stair
                    : rim && y==floor ? ((x+z&3)==0 ? light : PlagueArena.anchor(x,d) ? LairDecor.HARPOON_ANCHOR.getDefaultState() : OBSIDIAN)
                    : ((x^z)&7)==0 ? CRACKED : MOSS);
        }
        sigil(0,PlagueArena.FLOOR,PlagueArena.CENTER,CRACKED,light);
        for (int side:new int[]{-1,1}) box(side*5,1,1,side*5,5,3,OBSIDIAN);
        int y=PlagueArena.WALL_Y-1;
        box(24,9,PlagueArena.CENTER-13,29,17,PlagueArena.CENTER+13,null);
        box(25,y,PlagueArena.CENTER-13,30,y,PlagueArena.CENTER+13,CRACKED);
        box(30,y+1,PlagueArena.CENTER-13,30,y+6,PlagueArena.CENTER+13,OBSIDIAN);
        for (int sign:new int[]{-1,1}) {
            int z=PlagueArena.CENTER+sign*PlagueArena.WALL_SHIFT;
            put(25,y,z,light);
            put(28,y,z,light);
        }
    }

    private void plagueRespite(int front, int rear) {
        IBlockState light=LairDecor.PLAGUE_LIGHT.getDefaultState(), lamp=LairDecor.PLAGUE_LAMP.getDefaultState();
        IBlockState chain=LairDecor.CHAIN.getDefaultState(), husk=LairDecor.PLAGUE_HUSK.getDefaultState();
        IBlockState bone=Blocks.BONE_BLOCK.getDefaultState();
        for (int z=front+1;z<rear;z++) {
            box(-3,0,z,3,0,z,z%4==0 ? CRACKED : MOSS);
            for (int side:new int[]{-1,1}) put(side*4,0,z,z%5==0 ? light : OBSIDIAN);
        }
        for (int side:new int[]{-1,1}) {
            int a=Math.min(side*10,side*17), b=Math.max(side*10,side*17);
            int z=front+3;
            // Two open-front alcoves with low lanterns and broad stone benches.
            box(a,1,z,b,7,z+8,null);
            box(a,0,z,b,0,z+8,ANDESITE);
            for (int end:new int[]{z,z+8}) {
                int near=Math.min(side*10,side*17), far=Math.max(side*10,side*17);
                box(near,1,end,far,4,end,CRACKED);
                column(side*10,end,1,6,MOSS);
            }
            for (int zz=z+2;zz<=z+6;zz++) put(side*16,1,zz,CRACKED);
            for (int zz:new int[]{z+2,z+6}) {
                put(side*12,3,zz,lamp);
                column(side*12,zz,4,7,chain);
                box(Math.min(side*12,side*17),8,zz,Math.max(side*12,side*17),8,zz,CRACKED);
            }
            put(side*17,6,z+1,WEB);
            put(side*17,1,z+7,LairDecor.BONES.getDefaultState());

            // Deep threshold frame with chain ends that stop above the clear walk-through.
            box(Math.min(side*6,side*8),1,rear-2,Math.max(side*6,side*8),8,rear,OBSIDIAN);
            column(side*6,rear-3,1,8,CRACKED);
            put(side*6,3,rear-4,lamp);
            put(side*6,4,rear-4,chain);
            column(side*4,rear-2,5,9,chain);
        }
        box(-8,8,rear,8,8,rear,OBSIDIAN);
        box(-7,9,rear-2,7,9,rear,CRACKED);
        box(-5,10,rear-1,5,10,rear,MOSS);
        column(-2,rear-1,7,8,chain);
        column(2,rear-1,6,8,chain);

        // An empty, split carapace: tapered arches, a hollow mouth, and fallen legs.
        box(7,1,rear-10,17,7,rear-4,null);
        for (int d=0;d<=6;d++) {
            int z=rear-10+d, span=(d==0 || d==6) ? 2 : 3;
            int crown=(d==0 || d==6) ? 3 : d==1 || d==5 ? 4 : 5;
            box(12-span+1,crown-1,z,12+span-1,crown-1,z,husk);
            if (d!=4) box(11,crown,z,13,crown,z,husk);
            for (int side:new int[]{-1,1}) {
                put(12+side*(span-1),crown-2,z,husk);
                put(12+side*span,crown-3,z,husk);
                if (d%2==0) {
                    put(12+side*span,1,z,bone);
                    put(12+side*(span+1),1,z-1,bone);
                    put(12+side*(span+2),1,z-2,husk);
                }
            }
        }
        put(11,1,rear-3,bone);
        put(13,1,rear-3,bone);
        put(9,0,rear-4,light);
        put(15,0,rear-9,light);
        put(-12,1,rear-7,LairDecor.heap(1));
        put(-15,1,rear-6,LairDecor.BONES.getDefaultState());
    }

    private void plagueOverflow(int front, PlagueOverflow room) {
        int edge=PlagueOverflow.EDGE;
        for (int z=1;z<PlagueOverflow.END;z++) for (int x=-edge;x<=edge;x++) {
            int row=PlagueOverflow.channel(z);
            for (int y=1;y<=2;y++) put(x,y,front+z,null);
            if (row>=0) {
                put(x,0,front+z,CRACKED);
                put(x,1,front+z,PlagueOverflow.state(PlagueOverflow.DRY));
            } else if (PlagueOverflow.channel(z+1)>=0 || PlagueOverflow.channel(z-1)>=0) {
                put(x,0,front+z,x%5==0 ? LairDecor.PLAGUE_LIGHT.getDefaultState() : OBSIDIAN);
            }
        }
        put(PlagueOverflow.LATCH_X,2,front+PlagueOverflow.END-1,room.latchState());
        put(PlagueOverflow.LATCH_X,0,front+PlagueOverflow.END-1,LairDecor.PLAGUE_LIGHT.getDefaultState());
    }

    private void plagueGallery(int front, PlagueGallery gallery) {
        IBlockState thread = LairDecor.GALLERY_THREAD.getDefaultState();
        IBlockState line = thread.withProperty(LairDecor.THREAD_AXIS,forward.getAxis()==EnumFacing.Axis.X ? 1 : 0);
        IBlockState drop = thread.withProperty(LairDecor.THREAD_AXIS,2);
        box(-8,5,front+PlagueGallery.END,8,5,front+PlagueGallery.END,CRACKED);
        box(0,5,front+PlagueGallery.END,0,5,front+25,CRACKED);
        for (int i=0;i<PlagueGallery.COUNT;i++) {
            int x=PlagueGallery.x(i), z=front+PlagueGallery.z(i);
            put(x,2,z,LairDecor.GALLERY_COCOON.getDefaultState());
            put(x,3,z,gallery.active(i) ? drop : LairDecor.CHAIN.getDefaultState());
            if (gallery.active(i)) {
                box(x,4,z,x,4,front+PlagueGallery.END,line);
                put(x,4,front+PlagueGallery.END+1,CRACKED);
            } else if (cells[index(x,4,z)] != line) {
                put(x,4,z,LairDecor.CHAIN.getDefaultState());
            }
        }
    }

    private void plaguePipework(int front, PlaguePumpRoom pump) {
        IBlockState pipe = LairDecor.PLAGUE_PIPE.getDefaultState();
        int cross = front + 2;
        box(-10, 9, cross, 10, 9, cross, pipe);
        for (int side : new int[]{-1, 1}) {
            int x = side * 10;
            column(x, cross, 4, 9, pipe);
            box(x, 4, cross, x, 4, front + 21, pipe);
            for (int z : new int[]{front + 7, front + 19}) column(x, z, 2, 4, pipe);
            for (int z : new int[]{front + 5, front + 11, front + 17}) {
                box(Math.min(x + side, side * 14), 4, z, Math.max(x + side, side * 14), 4, z, CRACKED);
            }
            EnumFacing inward = side < 0 ? right : right.getOpposite();
            for (int bank = 0; bank < 2; bank++) {
                int z = front + (bank == 0 ? 7 : 19);
                put(x - side, 2, z, LairDecor.onWall(LairDecor.PLAGUE_VALVE, inward));
                put(x - side, 3, z, LairDecor.onWall(LairDecor.PLAGUE_GAUGE, inward));
                put(x - side, 4, z, LairDecor.onWall(LairDecor.PLAGUE_SIGHT, inward));
                if (PlaguePumpRoom.branch(side,bank) == pump.target(bank)) {
                    // Follow this pipe to the lip of the yellow-green channel, or to the gate jamb.
                    int endX = side * (bank == 0 ? 7 : 4), endZ = front + (bank == 0 ? 10 : 23);
                    box(x,2,z,x,2,endZ,pipe);
                    box(Math.min(x,endX),2,endZ,Math.max(x,endX),2,endZ,pipe);
                    put(endX,2,endZ+1,LairDecor.onWall(LairDecor.PLAGUE_OUTLET,forward));
                    put(endX,0,endZ+1,LairDecor.PLAGUE_LIGHT.getDefaultState());
                } else {
                    // Relief line turns out toward a dry, stone-backed wall vent.
                    int endX = side * 14;
                    box(Math.min(x,endX),2,z,Math.max(x,endX),2,z,pipe);
                    put(endX,2,z+1,LairDecor.onWall(LairDecor.PLAGUE_OUTLET,forward));
                    put(endX,1,z+1,CRACKED);
                }
            }
        }
        for (int z = 2; z <= 24; z++) for (int y = 2; y <= 9; y++) for (int x = -14; x <= 14; x++) {
            if (cells[index(x,y,front+z)] == pipe) put(x,y,front+z,pipe.withProperty(PlaguePipe.FLOW,pump.pipeFlow(x,y,z)));
        }
        int low = front + PlaguePumpRoom.MOAT_FIRST, high = front + PlaguePumpRoom.MOAT_LAST;
        box(-PlaguePumpRoom.MOAT_EDGE, 1, low, PlaguePumpRoom.MOAT_EDGE, 1, high, LairDecor.PLAGUE_MOAT.getDefaultState());
        box(-14, 1, low, -PlaguePumpRoom.MOAT_EDGE - 1, 3, high, CRACKED);
        box(PlaguePumpRoom.MOAT_EDGE + 1, 1, low, 14, 3, high, CRACKED);
    }

    private void plagueVault(int edge, int front, int rear, int roof, int lane) {
        IBlockState mossRock = Blocks.MOSSY_COBBLESTONE.getDefaultState();
        IBlockState lamp = LairDecor.PLAGUE_LAMP.getDefaultState();
        IBlockState light = LairDecor.PLAGUE_LIGHT.getDefaultState();
        IBlockState acid = LairDecor.PLAGUE_ACID.getDefaultState();
        hall(-edge, edge, front, rear, roof, MOSS);
        for (int z = front + 1; z < rear; z++) {
            for (int x = 1 - edge; x < edge; x++) {
                int grain = (x * 23 ^ z * 37 ^ x * z) & 15;
                put(x, 0, z, grain < 5 ? mossRock : grain < 7 ? CRACKED : MOSS);
                int basinRow = (z - front) % 12;
                if (Math.abs(x) >= lane + 2 && Math.abs(x) <= edge - 4 && z >= front + 2
                        && z <= rear - 3 && basinRow >= 2 && basinRow <= 9 && z + 9 - basinRow <= rear - 3) {
                    boolean rim = Math.abs(x) == lane + 2 || Math.abs(x) == edge - 4 || basinRow == 2 || basinRow == 9;
                    put(x, 0, z, mossRock);
                    put(x, 1, z, rim ? ((x + z & 7) == 0 ? light : MOSS) : acid);
                }
                if (grain < 5) put(x, roof, z, mossRock);
            }
            for (int side : new int[]{-1, 1}) for (int y = 1; y < roof; y++) {
                if (((z * 37 ^ y * 21 ^ side * y * z) & 7) < 4) put(side * edge, y, z, mossRock);
            }
        }
        // Ground-level fixtures light broad walkways; extra lanterns keep the high ceiling readable.
        for (int z = front + 3; z < rear; z += 6) {
            for (int x = -edge + 3; x <= edge - 3; x++) {
                if ((x % 6 == 0 || Math.abs(x) == edge - 3) && cells[index(x, 1, z)] != acid) put(x, 0, z, light);
            }
            for (int x = -edge + 4; x <= edge - 4; x++) {
                if (x % 8 != 0 && Math.abs(x) != edge - 4) continue;
                int chain = 2 + ((x + z) & 1);
                column(x, z, roof - chain, roof - 1, LairDecor.CHAIN.getDefaultState());
                put(x, roof - chain - 1, z, lamp);
                if (roof >= 18 && ((x / 4 + z / 6) & 1) == 0) {
                    put(x, 10, z, lamp);
                    column(x, z, 11, roof - 1, LairDecor.CHAIN.getDefaultState());
                }
            }
        }
        for (int z = front + 6; z < rear - 4; z += 12) {
            int rib = (z - front) % 24 == 6 ? 1 : 0;
            for (int x = 1 - edge; x < edge; x++) {
                int bulge = Math.max(0, Math.abs(x) - edge + 5);
                column(x, z, roof - Math.max(1, bulge), roof - 1, (x & 3) == 0 ? mossRock : CRACKED);
            }
            for (int side : new int[]{-1, 1}) {
                int x = side * (edge - 2);
                column(x, z, 1, roof - 1, OBSIDIAN);
                put(x, 4, z, light);
                put(x - side, 1, z + 2, LairDecor.heap(rib == 1 ? 3 : 2));
                net.minecraft.block.Block captive=(side==1) == (rib==1) ? LairDecor.CAPTIVE_SLUMP : LairDecor.CAPTIVE_HANG;
                put(x-side,2,z,LairDecor.onWall(captive,side==1 ? right.getOpposite() : right));
                for (int i = 1; i <= edge - 3; i++) {
                    int wx = x - side * i, wy = roof - 2 - Math.min(i, edge - i) / 3, wz = z + i / 3;
                    if (cells[index(wx, wy, wz)] == null) put(wx, wy, wz, WEB);
                }
                int sacX = x - side * (4 + rib * 2);
                int sacZ = z - 2;
                column(sacX, sacZ, roof - 3, roof - 1, WEB);
                put(sacX, roof - 4, sacZ, LairDecor.PLAGUE_SAC.getDefaultState());
                put(sacX, roof - 5, sacZ, LairDecor.PLAGUE_SAC.getDefaultState());
                put(sacX + side, roof - 4, sacZ, WEB);
                put(x - side, 1, z - 2, LairDecor.BONES.getDefaultState());
            }
            dripstone(-5,roof-3,z,1);
            dripstone(5,roof-4,z,2);
        }
    }

    private Plan abyss() {
        IBlockState slate = clay(EnumDyeColor.GRAY);
        hall(-6, 6, 0, 8, 6, RUBBLE);
        doorway(-6, 6, 0, 6, -2, 2, 1, 4, ANDESITE);
        doorway(-6, 6, 8, 6, -5, 1, 1, 4, ANDESITE);
        hall(-11, 2, 9, 18, 7, ROCK);
        doorway(-11, 2, 9, 7, -5, 1, 1, 4, ANDESITE);
        box(-7, 0, 9, -2, 0, 18, ANDESITE);
        column(-10, 11, 1, 6, RUBBLE);
        column(1, 15, 1, 6, RUBBLE);
        put(-10, 4, 10, WHITE_LIGHT);
        put(1, 4, 17, WHITE_LIGHT);
        box(-10, 5, 9, -8, 6, 12, WEB);
        box(-1, 5, 12, 1, 6, 15, WEB);

        int front = 19;
        IntUnaryOperator cavern = z -> halfWidth - Math.max(0, 5 - Math.min(z - front, back - z));
        chamber(front, cavern, (x, z) -> height - Math.abs(x) / 5 - ((x * 3 + z * 7 & 3) == 0 ? 1 : 0),
                -8, -1, 1, 5, ROCK);
        // Mottled floor and perimeter darkness, with light only on the route and a few glints in the walls.
        for (int z = front + 1; z < back; z++) {
            int side = cavern.applyAsInt(z);
            for (int x = 1 - side; x < side; x++) {
                int grain = (x * 13 + z * 7) & 15;
                if (grain < 4) put(x, 0, z, Math.abs(x) <= 6 ? ANDESITE : RUBBLE);
                if (grain == 9 && Math.abs(x) > 11) put(x, 0, z, OBSIDIAN);
            }
            if ((z & 3) == 0) {
                for (int sign : new int[]{-1, 1}) {
                    int x = sign * (side - 1);
                    column(x, z, 1, 6, RUBBLE);
                    put(x - sign, 6, z, WEB);
                    put(x - sign * 2, 7, z, WEB);
                    put(x - sign * 3, 8, z + 1, WEB);
                }
            }
        }
        // Side pillars interrupt sightlines without blocking the spine or either side of the chamber.
        stalagmite(-11, 28, 6);
        stalagmite(11, 29, 5);
        stalagmite(-11, 42, 5);
        stalagmite(11, 41, 6);
        for (int z : new int[]{24, 35, 46}) {
            int x = z == 24 ? -4 : 0;
            put(x - 2, 0, z, WHITE_LIGHT);
            put(x + 2, 0, z, ANDESITE);
            for (int dx = -8; dx <= 8; dx++) {
                put(x + dx, 7 + Math.abs(dx) / 4, z + dx / 3, WEB);
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{23, 34, 47}) {
                int x = side * (cavern.applyAsInt(z) - 1);
                put(x, 4, z, WHITE_LIGHT);
                put(x, 3, z, OBSIDIAN);
                put(x, 5, z, WEB);
            }
        }
        sigil(0, 0, 36, OBSIDIAN, ANDESITE);
        return plan(QueenVariant.ABYSS, 1, 36, front, ROCK, ANDESITE, slate, WHITE_LIGHT);
    }

    private Plan voidRuin(boolean doubleDungeon) {
        IBlockState violet = clay(EnumDyeColor.PURPLE);
        IBlockState glass = glass(EnumDyeColor.PURPLE);
        hall(-7, 7, 0, 9, 8, NETHER);
        doorway(-7, 7, 0, 8, -2, 2, 1, 5, OBSIDIAN);
        doorway(-7, 7, 9, 8, -4, 4, 1, 6, PURPUR);
        hall(-5, 5, 10, 20, 8, NETHER);
        box(-2, 0, 1, 2, 0, 20, violet);
        for (int z : new int[]{4, 8, 12, 17}) {
            int side = z < 10 ? 6 : 4;
            for (int x : new int[]{-side, side}) {
                column(x, z, 1, 7, PURPUR);
                put(x, 3, z, WHITE_LIGHT);
                put(x - Integer.signum(x), 3, z, glass);
            }
            box(-side, 7, z, side, 7, z, PURPUR);
        }

        int front = 21;
        IntBinaryOperator vault = (x, z) -> height - (Math.abs(x) + 1) / 2;
        chamber(front, z -> halfWidth, vault, -4, 4, 1, 6, NETHER);
        box(-2, 0, front, 2, 0, back - 1, violet);
        for (int z : new int[]{25, 33, 41, 49}) {
            for (int x = -17; x <= 17; x++) {
                int spring = vault.applyAsInt(x, z) - 1;
                put(x, spring, z, PURPUR);
                if ((x & 1) != 0) put(x, spring + 1, z, PURPUR);
            }
            for (int side : new int[]{-1, 1}) {
                int x = side * 17;
                column(x, z, 1, 6, PURPUR);
                column(side * 16, z, 1, 3, OBSIDIAN);
                put(x, 4, z, WHITE_LIGHT);
                put(side * 16, 4, z, glass);
                put(side * 11, vault.applyAsInt(side * 11, z) - 2, z, Blocks.END_ROD.getDefaultState());
            }
        }
        for (int z : new int[]{30, 45}) {
            box(-13, 0, z, 13, 0, z, violet);
            for (int side : new int[]{-1, 1}) {
                int x = side * 9;
                box(x - 3, 0, z - 3, x + 3, 0, z + 3, END_BRICK);
                box(x - 2, 0, z - 2, x + 2, 0, z + 2, OBSIDIAN);
                sigil(x, 0, z, violet, WHITE_LIGHT);
            }
        }
        sigil(0, 0, 37, PURPUR, violet);
        box(-5, 1, 53, 5, 1, 54, OBSIDIAN);
        box(-3, 2, 54, 3, 8, 54, violet);
        for (int x : new int[]{-4, 4}) {
            column(x, 54, 2, 9, PURPUR);
            put(x, 4, 53, WHITE_LIGHT);
            put(x, 4, 52, glass);
        }
        column(0, 54, 3, 7, WHITE_LIGHT);
        column(0, 53, 3, 7, glass);
        Plan plan = plan(QueenVariant.VOID, 1, 37, front, NETHER, PURPUR, violet, WHITE_LIGHT);
        if (doubleDungeon) {
            hall(9,18,-61,-47,7,NETHER);
            box(10,1,-61,17,6,-61,OBSIDIAN);
            box(10,1,-47,17,6,-47,OBSIDIAN);
            box(12,0,-60,14,0,-48,PURPUR);
            for (int x : new int[]{10,13,16}) put(x,0,-50,WHITE_LIGHT);
            for (int z : new int[]{-59,-55,-51}) {
                put(9,3,z,WHITE_LIGHT);
                put(18,3,z,WHITE_LIGHT);
            }
            sigil(5,0,-51,OBSIDIAN,violet);
            plan.echoEntry=at(5,1,-51);
            plan.echoCenter=at(13,1,-54);
        }
        return plan;
    }

    private void stalagmite(int x, int z, int top) {
        box(x - 1, 1, z - 1, x + 1, 2, z + 1, RUBBLE);
        column(x, z, 2, top, ROCK);
        put(x + Integer.signum(x), 3, z, OBSIDIAN);
        put(x + Integer.signum(x), 4, z, WEB);
        put(x, top, z, WEB);
    }

    private Plan plan(QueenVariant variant, int feetY, int homeZ, int arenaFront,
                      IBlockState shell, IBlockState trim, IBlockState accent, IBlockState light) {
        // Reserve both sides of the entry lane for portals. The marker is opposite the preferred return slot.
        int markerX = variant == QueenVariant.PLAGUE || variant == QueenVariant.VOID ? 4 : -4;
        int markerZ = START + 9;
        hall(-7, 7, START, FOYER_END, 7, shell);
        doorway(-7, 7, START, 7, -2, 2, 1, 5, trim);
        doorway(-7, 7, FOYER_END, 7, -2, 1, 1, SpiderGate.HEIGHT, trim);
        box(-1, 0, START, 0, 0, FOYER_END, trim);
        sigil(markerX, 0, markerZ, accent, GLOW);
        for (int z = START + 3; z < FOYER_END; z += 5) {
            box(-6, 6, z, 6, 6, z, trim);
            put(-7, 3, z, light);
            put(7, 3, z, light);
        }

        Room[] rooms = new Room[GATE_DEPTHS.length];
        int front = FOYER_END + 1;
        for (int i = 0; i < rooms.length; i++) {
            int rear = GATE_DEPTHS[i];
            rooms[i] = encounterRoom(i, front, rear, shell, trim, accent, light);
            front = rear + 1;
        }

        // Taper down from the grand gate to the untouched old entrance.
        hall(-5, 5, front, -1, 8, shell);
        doorway(-5, 5, front, 8, -4, 3, 1, SpiderGate.BOSS_HEIGHT, trim);
        doorway(-5, 5, -1, 8, -2, 2, 1, 5, trim);
        box(-1, 0, front, 0, 0, -1, trim);
        put(-5, 3, front + 1, light);
        put(5, 3, front + 1, light);
        return new Plan(variant, at(0, 1, START + 2), at(0, feetY, homeZ), at(markerX, 0, markerZ),
                bounds, volume(arenaFront), rooms);
    }

    private Room encounterRoom(int stage, int front, int rear, IBlockState shell, IBlockState trim,
                               IBlockState accent, IBlockState light) {
        int edge = 8 + stage;
        int roof = stage == 2 ? 10 : 7 + stage;
        int mid = (front + rear) / 2;
        boolean grand = stage == GATE_DEPTHS.length - 1;
        int gateLeft = SpiderLairLayout.gateX(grand);
        int gateRight = gateLeft + (grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH) - 1;
        int gateHeight = grand ? SpiderGate.BOSS_HEIGHT : SpiderGate.HEIGHT;
        hall(-edge, edge, front, rear, roof, shell);
        doorway(-edge, edge, front, roof, -2, 1, 1, SpiderGate.HEIGHT, trim);
        doorway(-edge, edge, rear, roof, gateLeft, gateRight, 1, gateHeight, trim);
        box(gateLeft, 1, rear, gateRight, gateHeight, rear, SpiderGate.BLOCK.getDefaultState());
        put(gateLeft - 1, 3, rear, light);
        put(gateRight + 1, 3, rear, light);

        switch (stage) {
            case 0: // Low guard hall: transverse masonry and shallow buttresses.
                box(-6, 0, mid, 6, 0, mid, accent);
                box(-edge + 1, roof - 1, mid, edge - 1, roof - 1, mid, trim);
                break;
            case 1: // Pillared gallery: fluted sides and paired floor tracks.
                box(-4, 0, front + 1, -4, 0, rear - 1, accent);
                box(4, 0, front + 1, 4, 0, rear - 1, accent);
                break;
            case 2: // Web vault: a stepped ceiling and a crossed floor seam.
                for (int x = 1 - edge; x < edge; x++) {
                    int inset = Math.abs(x) / 3;
                    box(x, roof - inset, front + 1, x, roof - 1, rear - 1, shell);
                    put(x, roof - inset - 1, mid, trim);
                    if (Math.abs(x) <= 5) {
                        put(x, 0, mid + x, accent);
                        put(x, 0, mid - x, accent);
                    }
                    if ((x & 1) == 0) put(x, roof - inset - 2, mid + 1, WEB);
                }
                break;
            case 3: // Sentinel court: broad shoulders and a diamond-shaped inlay.
                for (int x = -6; x <= 6; x++) {
                    int radius = 6 - Math.abs(x);
                    put(x, 0, mid - radius, accent);
                    put(x, 0, mid + radius, accent);
                }
                break;
            default: throw new IllegalArgumentException("Unknown queen chamber " + stage);
        }
        box(-1, 0, front, 0, 0, rear, trim);
        put(0, 0, mid, light);

        BlockPos[] spawns = new BlockPos[4];
        int pad = 0;
        for (int side = -1; side <= 1; side += 2) {
            int x = side * (edge - 1);
            switch (stage) {
                case 0:
                    roomPillar(x, mid, roof - 1, shell, trim, light);
                    put(x, roof - 2, mid + 1, WEB);
                    break;
                case 1:
                    column(x, front + 1, 1, roof - 1, shell);
                    column(x, rear - 1, 1, roof - 1, shell);
                    roomPillar(x - side, mid - 2, roof - 1, shell, trim, light);
                    roomPillar(x - side, mid + 2, roof - 1, shell, trim, light);
                    put(x - side, roof - 2, mid, WEB);
                    break;
                case 2:
                    roomPillar(x - side, mid - 2, roof - 3, shell, trim, light);
                    roomPillar(x - side, mid + 2, roof - 3, shell, trim, light);
                    break;
                case 3:
                    column(x, front + 1, 1, roof - 1, shell);
                    column(x, rear - 1, 1, roof - 1, shell);
                    roomPillar(x - 2 * side, mid - 3, roof - 1, shell, trim, light);
                    roomPillar(x - 2 * side, mid + 3, roof - 1, shell, trim, light);
                    put(x - side, roof - 2, mid, WEB);
                    break;
            }
            for (int row = 0; row < 2; row++) {
                int z = row == 0 ? front + 3 : rear - 3;
                int center = side * 5;
                // The 3x3 floor plate is clear above it, including the cells a spider overhangs.
                box(center - 1, 0, z - 1, center + 1, 0, z + 1, trim);
                put(center, 0, z, accent);
                put(center + side, 0, z, light);
                spawns[pad++] = at(center, 1, z);
            }
        }
        return new Room(volume(-6, 1, front + 1, 6, roof - 3, rear - 1), at(gateLeft, 1, rear), spawns);
    }

    private void roomPillar(int x, int z, int top, IBlockState shell, IBlockState trim, IBlockState light) {
        column(x, z, 1, top, trim);
        put(x, 1, z, shell);
        put(x, 3, z, light);
    }

    private void sigil(int x, int y, int z, IBlockState arms, IBlockState center) {
        box(x - 1, y, z, x + 1, y, z, arms);
        box(x, y, z - 1, x, y, z + 1, arms);
        put(x, y, z, center);
    }

    private void hall(int left, int right, int front, int rear, int roof, IBlockState state) {
        box(left, 0, front, right, 0, rear, state);
        box(left, roof, front, right, roof, rear, state);
        box(left, 1, front, left, roof - 1, rear, state);
        box(right, 1, front, right, roof - 1, rear, state);
    }

    private void doorway(int left, int right, int z, int roof, int gapLeft, int gapRight,
                         int gapBottom, int gapTop, IBlockState state) {
        box(left, 1, z, gapLeft - 1, roof - 1, z, state);
        box(gapRight + 1, 1, z, right, roof - 1, z, state);
        box(gapLeft, 1, z, gapRight, gapBottom - 1, z, state);
        box(gapLeft, gapTop + 1, z, gapRight, roof - 1, z, state);
    }

    private void chamber(int front, IntUnaryOperator wall, IntBinaryOperator ceiling, int gapLeft,
                         int gapRight, int gapBottom, int gapTop, IBlockState state) {
        for (int z = front; z <= back; z++) {
            int span = wall.applyAsInt(z);
            int previous = z == front ? span : wall.applyAsInt(z - 1);
            int next = z == back ? span : wall.applyAsInt(z + 1);
            for (int x = -span; x <= span; x++) {
                int roof = ceiling.applyAsInt(x, z);
                int roofTop = roof;
                if (x > -span) roofTop = Math.max(roofTop, ceiling.applyAsInt(x - 1, z));
                if (x < span) roofTop = Math.max(roofTop, ceiling.applyAsInt(x + 1, z));
                if (z > front && Math.abs(x) <= previous) roofTop = Math.max(roofTop, ceiling.applyAsInt(x, z - 1));
                if (z < back && Math.abs(x) <= next) roofTop = Math.max(roofTop, ceiling.applyAsInt(x, z + 1));
                if (z == front && x >= gapLeft && x <= gapRight) {
                    column(x, z, 0, gapBottom - 1, state);
                    column(x, z, gapTop + 1, roofTop, state);
                } else if (z == front || z == back || Math.abs(x) == span || Math.abs(x) > Math.min(previous, next)) {
                    column(x, z, 0, roofTop, state);
                } else {
                    put(x, 0, z, state);
                    column(x, z, roof, roofTop, state);
                }
            }
        }
    }

    private void column(int x, int z, int bottom, int top, IBlockState state) {
        box(x, bottom, z, x, top, z, state);
    }

    private void box(int x1, int y1, int z1, int x2, int y2, int z2, IBlockState state) {
        for (int z = z1; z <= z2; z++) {
            for (int y = y1; y <= y2; y++) {
                int i = index(x1, y, z);
                for (int x = x1; x <= x2; x++) cells[i++] = state;
            }
        }
    }

    private void put(int x, int y, int z, IBlockState state) {
        cells[index(x, y, z)] = state;
    }

    private int index(int x, int y, int z) {
        if (Math.abs(x) > halfWidth || y < 0 || y > height || z < start || z > back) {
            throw new IllegalArgumentException("Queen dungeon cell outside layout: " + x + "," + y + "," + z);
        }
        return ((z - start) * (height + 1) + y) * width + x + halfWidth;
    }

    private BlockPos at(int x, int y, int z) {
        return SpiderLairLayout.at(origin, forward, x, y, z - start);
    }

    private void locate(int index, BlockPos.MutableBlockPos pos) {
        int x = index % width - halfWidth;
        int row = index / width;
        int y = row % (height + 1);
        int z = row / (height + 1);
        pos.setPos(origin.getX() + x * right.getFrontOffsetX() + z * forward.getFrontOffsetX(), origin.getY() + y,
                origin.getZ() + x * right.getFrontOffsetZ() + z * forward.getFrontOffsetZ());
    }

    private AxisAlignedBB volume(int front) {
        return volume(-halfWidth, 0, front, halfWidth, height, back);
    }

    private AxisAlignedBB volume(int left, int bottom, int front, int right, int top, int rear) {
        BlockPos a = at(left, bottom, front);
        BlockPos b = at(right, top, rear);
        return new AxisAlignedBB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1);
    }

    private void preflight(WorldServer world, EntityPlayerMP player) throws CommandException {
        WorldBorder border = world.getWorldBorder();
        if (bounds.minY < 0 || bounds.maxY > world.getHeight() || bounds.minX < border.minX()
                || bounds.maxX > border.maxX() || bounds.minZ < border.minZ() || bounds.maxZ > border.maxZ()) {
            throw new CommandException(TEXT + "bounds");
        }
        BlockPos min = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
        BlockPos max = new BlockPos(bounds.maxX - 1, bounds.maxY - 1, bounds.maxZ - 1);
        if (QueenDungeons.intersectsExisting(world, bounds)) throw new CommandException(TEXT + "overlap");
        // Check permissions before generating any chunks beyond view distance.
        for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
            if (!canEdit(world, player, pos)) throw atError("denied", pos);
        }
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                if (world.getChunkProvider().getLoadedChunk(x, z) != null) continue;
                world.getChunkFromChunkCoords(x, z);
            }
        }
        if (!world.getEntitiesWithinAABB(EntityLivingBase.class, bounds, EntityLivingBase::isEntityAlive).isEmpty()) {
            throw new CommandException(TEXT + "occupied");
        }
        for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
            if (world.getBlockState(pos).getBlock() != Blocks.AIR) throw atError("obstructed", pos);
        }
    }

    private LairBuildWork work(WorldServer world, EntityPlayerMP player, LairBuildWork.Finish finish) {
        return new LairBuildWork(world, () -> new LairBuildWork.Cursor() {
            private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            private int index = -1;

            @Override public boolean advance() {
                while (++index < cells.length) {
                    if (cells[index] == null) continue;
                    locate(index, pos);
                    return true;
                }
                return false;
            }
            @Override public BlockPos position() { return pos; }
            @Override public IBlockState state() { return cells[index]; }
        }, pos -> {
            if (world.getBlockState(pos).getBlock() != Blocks.AIR) throw atError("obstructed", pos);
            if (!canEdit(world, player, pos)) throw atError("denied", pos);
        }, finish, TEXT + "interrupted");
    }

    private static boolean canEdit(WorldServer world, EntityPlayerMP player, BlockPos pos) {
        return world.isBlockModifiable(player, pos) && player.canPlayerEdit(pos, EnumFacing.UP, ItemStack.EMPTY);
    }

    private static CommandException atError(String key, BlockPos pos) {
        return new CommandException(TEXT + key, pos.getX(), pos.getY(), pos.getZ());
    }

    private static IBlockState clay(EnumDyeColor color) {
        return Blocks.STAINED_HARDENED_CLAY.getDefaultState().withProperty(BlockColored.COLOR, color);
    }

    private static IBlockState glass(EnumDyeColor color) {
        return Blocks.STAINED_GLASS.getDefaultState().withProperty(BlockStainedGlass.COLOR, color);
    }
}
