package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/**
 * The rune stone sells portals. Click the stone, pick a gate or a Queen's lair from the list and pay in rune amethyst:
 * the portal opens beside the stone at once, for the same few minutes a natural one would last.
 */
public final class RunePortals {
    /** Gates E..S first, then the lairs of the Queens and the Necromancer's tower. */
    private static final int GATES = GateRules.COUNT;
    private static final int[] GATE_PRICE = {5, 5, 8, 8, 10, 10};
    private static final LairPortalKind[] LAIRS = {LairPortalKind.STANDARD, LairPortalKind.PLAGUE, LairPortalKind.NECROMANCER, LairPortalKind.ABYSS, LairPortalKind.VOID};
    private static final int[] LAIR_PRICE = {10, 12, 10, 12, 12};
    public static final int COUNT = GATES + LAIRS.length;
    private static final double REACH = 8;
    private static SimpleNetworkWrapper channel;

    private RunePortals() {}

    public static boolean isGate(int index) { return index < GATES; }

    public static int price(int index) { return isGate(index) ? GATE_PRICE[index] : LAIR_PRICE[index - GATES]; }

    /** Rank letter of a gate entry. */
    public static String letter(int index) { return GateRules.LETTERS[isGate(index) ? index : LAIRS[index - GATES].rank()]; }

    public static int level(int index) { return GateRules.LEVELS[isGate(index) ? index : LAIRS[index - GATES].rank()]; }

    public static String lairKey(int index) { return LAIRS[index - GATES] == LairPortalKind.STANDARD ? "necrocraft.rune_portal.crimson_lair" : LAIRS[index - GATES].nameKey(); }

    public static int lairColor(int index) { return LAIRS[index - GATES].color; }

    public static int gateColor(int index) { return GateRules.COLORS[index]; }

    // ------------------------------------------------------------------------------------------------ the deal

    /** A player touched a rune stone: send the window. */
    static void open(EntityPlayerMP player, Entity stone) {
        channel.sendTo(new State(stone.getEntityId(), RuneAmethyst.count(player), true), player);
    }

    static void say(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune_portal." + key, args), true);
    }

    private static final java.util.Map<EntityPlayerMP, Long> lastBuy = new java.util.WeakHashMap<>();

    static final class Purchase {
        final EntityPlayerMP player;
        final Entity stone;
        final int cost;

        Purchase(EntityPlayerMP player, Entity stone, int cost) {
            this.player = player;
            this.stone = stone;
            this.cost = cost;
        }

        boolean valid() {
            return player.world == stone.world && !stone.isDead && player.isEntityAlive()
                    && player.world.getEntityByID(stone.getEntityId()) == stone
                    && player.getServerWorld().getMinecraftServer().getPlayerList().getPlayerByUUID(player.getUniqueID()) == player
                    && RuneAmethyst.count(player) >= cost;
        }

        void failed() { say(player, "failed"); }

        void ritual(WorldServer world, BlockPos portal, EnumFacing facing, int rank) {
            sendRitual(world, stone.getPosition(), portal, facing, rank, player.getEntityId(), stone.getEntityId());
        }

        void pay() {
            lastBuy.put(player, player.world.getTotalWorldTime());
            RuneAmethyst.take(player, cost);
            player.world.playSound(null, stone.getPosition(), SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, .8F, 1.4F);
            say(player, "opened");
            channel.sendTo(new State(stone.getEntityId(), RuneAmethyst.count(player), false), player);
        }
    }

    private static final int[] HEIGHTS = {0, 1, -1, 2, -2};

    private static BlockPos nearbyGate(WorldServer world, BlockPos anchor, EnumFacing toward) {
        // Never use the column's highest block: it can be a roof or the bottom of the ravine.
        for (int dy : HEIGHTS) for (int distance = 6; distance >= 3; distance--) for (int turn = 0; turn < 4; turn++) {
            EnumFacing side = EnumFacing.getHorizontal((toward.getHorizontalIndex() + turn) & 3);
            BlockPos pos = anchor.offset(side, distance).up(dy);
            if (pos.getY() < 2 || pos.getY() + 3 >= world.getHeight() || !world.isAreaLoaded(pos, 1)
                    || !world.getWorldBorder().contains(pos) || !ServantAi.safeGround(world, pos)) continue;
            net.minecraft.util.math.AxisAlignedBB area = new net.minecraft.util.math.AxisAlignedBB(pos).expand(0, 3, 0);
            area = area.grow(.6, 0, .6); // Gate width 2.2, height 3.2 (four block cells).
            if (!world.getWorldBorder().contains(pos.add(-1, 0, -1)) || !world.getWorldBorder().contains(pos.add(1, 0, 1))) continue;
            if (!world.getCollisionBoxes(null, area).isEmpty() || world.containsAnyLiquid(area)) continue;
            boolean occupied = false;
            for (GateData.Gate gate : GateData.get(world).gates.values())
                if (gate.pos.distanceSq(pos) < 9) { occupied = true; break; }
            if (!occupied && world.getEntitiesWithinAABB(EntityLairPortal.class, area.grow(1)).isEmpty()) return pos;
        }
        return null;
    }

    static void buy(EntityPlayerMP player, int entityId, int index) {
        Entity stone = player.world.getEntityByID(entityId);
        if (!(stone instanceof EntityGoblinProp) || ((EntityGoblinProp) stone).kind() != EntityGoblinProp.RUNE_STONE
                || stone.isDead || stone.getDistanceSq(player) > REACH * REACH || index < 0 || index >= COUNT) return;
        WorldServer world = player.getServerWorld();
        if (player.dimension != 0) { say(player, "overworld"); return; }
        int cost = price(index);
        if (RuneAmethyst.count(player) < cost) { say(player, "poor", cost - RuneAmethyst.count(player)); return; }
        EnumFacing toward = player.getHorizontalFacing();
        Long last = lastBuy.get(player);
        if (last != null && world.getTotalWorldTime() - last < 10 && world.getTotalWorldTime() >= last) return;
        Purchase purchase = new Purchase(player, stone, cost);
        if (isGate(index)) {
            // On the ground in front of the stone, on the side the buyer looks to.
            BlockPos pos = nearbyGate(world, stone.getPosition(), toward);
            if (pos == null || GateSystem.open(world, pos, index) == null) { say(player, "no_room"); return; }
            purchase.pay();
            BlockPos rune = stone.getPosition();
            EnumFacing side = EnumFacing.getFacingFromVector(pos.getX() - rune.getX(), 0, pos.getZ() - rune.getZ());
            purchase.ritual(world, pos, side, index);
        } else {
            LairPortalKind kind = LAIRS[index - GATES];

            BlockPos base = null;
            EnumFacing facing = toward;
            EntityLairPortal sample = new EntityLairPortal(world);
            for (int dy : HEIGHTS) for (int turn = 0; turn < 4 && base == null; turn++) {
                EnumFacing side = EnumFacing.getHorizontal((toward.getHorizontalIndex() + turn) & 3);
                for (int distance = 3; distance <= 6 && base == null; distance++) {
                    BlockPos candidate = stone.getPosition().offset(side, distance).up(dy);
                    sample.prepare(candidate, side, null, side);
                    if (LairPortals.space(world, sample)
                            && EntityLairPortal.clearLanding(world, candidate.offset(side.getOpposite(), 2), player)) { base = candidate; facing = side; }
                }
            }
            if (base == null) { say(player, "no_room"); return; }
            // A lair is built the first time somebody asks for it (a few seconds), and every portal after it leads to the same one.
            try {
                AutomaticLairPortals.requireIdle(world);
                if (!AutomaticLairPortals.open(world, player, base, facing, kind, purchase)) { say(player, "failed"); return; }
            } catch (net.minecraft.command.CommandException busy) {
                say(player, "busy");
                return;
            }
        }
    }

    private static void sendRitual(WorldServer world, BlockPos rune, BlockPos portal, EnumFacing facing, int rank,
                                   int buyer, int stoneId) {
        int dimension = world.provider.getDimension();
        Ritual message = new Ritual(dimension, rune, portal, rank, facing.getHorizontalIndex(), buyer, stoneId);
        channel.sendToAllAround(message, new NetworkRegistry.TargetPoint(dimension, portal.getX() + .5,
                portal.getY() + 1.5, portal.getZ() + .5, 48));
    }

    // ------------------------------------------------------------------------------------------------ the wire

    public static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_runes");
        channel.registerMessage(Ask.Handler.class, Ask.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, State.class, 1, Side.CLIENT);
        channel.registerMessage(RitualHandler.class, Ritual.class, 2, Side.CLIENT);
        channel.registerMessage(TempleAsk.Handler.class, TempleAsk.class, 3, Side.SERVER);
        channel.registerMessage(TempleListHandler.class, TempleList.class, 4, Side.CLIENT);
    }

    private static final java.util.concurrent.ConcurrentLinkedQueue<Ritual> CLIENT_RITUALS =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    public static Ritual pollRitual() { return CLIENT_RITUALS.poll(); }

    public static final class Ritual implements IMessage {
        public int dimension, rank, facing, buyer, stone;
        public BlockPos rune, portal;

        public Ritual() {}

        Ritual(int dimension, BlockPos rune, BlockPos portal, int rank, int facing, int buyer, int stone) {
            this.dimension = dimension; this.rune = rune; this.portal = portal;
            this.rank = rank; this.facing = facing; this.buyer = buyer; this.stone = stone;
        }

        @Override public void toBytes(ByteBuf b) {
            b.writeInt(dimension); b.writeLong(rune.toLong()); b.writeLong(portal.toLong());
            b.writeByte(rank); b.writeByte(facing); b.writeInt(buyer); b.writeInt(stone);
        }

        @Override public void fromBytes(ByteBuf b) {
            dimension = b.readInt(); rune = BlockPos.fromLong(b.readLong()); portal = BlockPos.fromLong(b.readLong());
            rank = b.readUnsignedByte(); facing = b.readUnsignedByte(); buyer = b.readInt(); stone = b.readInt();
        }
    }

    public static final class RitualHandler implements IMessageHandler<Ritual, IMessage> {
        @Override public IMessage onMessage(Ritual ritual, MessageContext context) {
            if (ritual.rank < GateRules.COUNT && ritual.facing < 4)
                CLIENT_RITUALS.offer(ritual);
            return null;
        }
    }

    /** Client: buy entry {@code index} at the stone with this entity id; a negative index only asks for the purse. */
    public static void ask(int stone, int index) { channel.sendToServer(new Ask(stone, index)); }

    public static final class Ask implements IMessage {
        private int stone, index;

        public Ask() {}

        private Ask(int stone, int index) {
            this.stone = stone;
            this.index = index;
        }

        @Override public void fromBytes(ByteBuf buffer) { stone = buffer.readInt(); index = buffer.readInt(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeInt(stone); buffer.writeInt(index); }

        public static final class Handler implements IMessageHandler<Ask, IMessage> {
            @Override public IMessage onMessage(Ask message, MessageContext context) {
                EntityPlayerMP player = context.getServerHandler().player;
                player.getServerWorld().addScheduledTask(() -> {
                    if (message.index >= 0) buy(player, message.stone, message.index);
                    else channel.sendTo(new State(message.stone, RuneAmethyst.count(player), false), player);
                });
                return null;
            }
        }
    }

    public static final class State implements IMessage {
        private int stone, amethyst;
        private boolean open;

        public State() {}

        private State(int stone, int amethyst, boolean open) {
            this.stone = stone;
            this.amethyst = amethyst;
            this.open = open;
        }

        @Override public void fromBytes(ByteBuf buffer) { stone = buffer.readInt(); amethyst = buffer.readInt(); open = buffer.readBoolean(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeInt(stone); buffer.writeInt(amethyst); buffer.writeBoolean(open); }
    }

    // ------------------------------------------------------------------------------------------------ the temple list

    /** Server: show this player the temples of the map in the hand; each row is {entry, rune, state, blocks}. */
    static void sendTempleList(EntityPlayerMP player, int stone, java.util.List<int[]> rows) {
        channel.sendTo(new TempleList(stone, RuneAmethyst.count(player), rows), player);
    }

    /** Client: the entry picked in the temple window. */
    public static void askTemple(int stone, int entry) { channel.sendToServer(new TempleAsk(stone, entry)); }

    /** What the temple window shows: rows of {entry, rune, state (0 built, 1 rising, 2 to come), blocks away}. */
    public static volatile int[][] templeRows = new int[0][];
    public static volatile int templeOpenFor = -1;

    public static final class TempleAsk implements IMessage {
        private int stone, entry;
        public TempleAsk() {}
        private TempleAsk(int stone, int entry) { this.stone = stone; this.entry = entry; }
        @Override public void fromBytes(ByteBuf b) { stone = b.readInt(); entry = b.readInt(); }
        @Override public void toBytes(ByteBuf b) { b.writeInt(stone); b.writeInt(entry); }

        public static final class Handler implements IMessageHandler<TempleAsk, IMessage> {
            @Override public IMessage onMessage(TempleAsk message, MessageContext context) {
                EntityPlayerMP player = context.getServerHandler().player;
                player.getServerWorld().addScheduledTask(() -> TemplePortals.open(player, message.stone, message.entry));
                return null;
            }
        }
    }

    public static final class TempleList implements IMessage {
        private int stone, amethyst;
        private int[][] rows = new int[0][];
        public TempleList() {}
        private TempleList(int stone, int amethyst, java.util.List<int[]> rows) {
            this.stone = stone; this.amethyst = amethyst; this.rows = rows.toArray(new int[0][]);
        }
        @Override public void fromBytes(ByteBuf b) {
            stone = b.readInt(); amethyst = b.readInt();
            rows = new int[Math.min(16, b.readUnsignedByte())][];
            for (int i = 0; i < rows.length; i++) rows[i] = new int[] {b.readUnsignedByte(), b.readUnsignedByte(), b.readUnsignedByte(), b.readInt()};
        }
        @Override public void toBytes(ByteBuf b) {
            b.writeInt(stone); b.writeInt(amethyst); b.writeByte(rows.length);
            for (int[] r : rows) { b.writeByte(r[0]); b.writeByte(r[1]); b.writeByte(r[2]); b.writeInt(r[3]); }
        }
    }

    public static final class TempleListHandler implements IMessageHandler<TempleList, IMessage> {
        @Override public IMessage onMessage(TempleList message, MessageContext context) {
            shownAmethyst = message.amethyst;
            templeRows = message.rows;
            templeOpenFor = message.stone;
            return null;
        }
    }

    /** What the client last heard; the window reads it, and a client tick opens the window when {@link #openFor} is set. */
    public static volatile int shownAmethyst, openFor = -1;

    public static final class StateHandler implements IMessageHandler<State, IMessage> {
        @Override public IMessage onMessage(State message, MessageContext context) {
            shownAmethyst = message.amethyst;
            if (message.open) openFor = message.stone;
            return null;
        }
    }
}