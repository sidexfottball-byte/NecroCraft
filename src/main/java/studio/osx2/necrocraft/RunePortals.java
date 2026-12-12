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
    public static String letter(int index) { return GateRules.LETTERS[index]; }

    public static int level(int index) { return GateRules.LEVELS[index]; }

    public static String lairKey(int index) { return LAIRS[index - GATES].nameKey(); }

    public static int lairColor(int index) { return LAIRS[index - GATES].color; }

    public static int gateColor(int index) { return GateRules.COLORS[index]; }

    // ------------------------------------------------------------------------------------------------ the deal

    /** A player touched a rune stone: send the window. */
    static void open(EntityPlayerMP player, Entity stone) {
        channel.sendTo(new State(stone.getEntityId(), RuneAmethyst.count(player), true), player);
    }

    private static void say(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune_portal." + key, args), true);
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
        boolean done;
        if (isGate(index)) {
            // On the ground in front of the stone, on the side the buyer looks to.
            BlockPos pos = null;
            for (int turn = 0; turn < 4 && pos == null; turn++) {
                EnumFacing side = EnumFacing.getHorizontal((toward.getHorizontalIndex() + turn) & 3);
                BlockPos at = stone.getPosition().offset(side, 6);
                pos = GateSystem.ground(world, at.getX(), at.getZ(), at.getY());
            }
            done = pos != null && GateSystem.open(world, pos, index) != null;
            if (!done) { say(player, "no_room"); return; }
        } else {
            LairPortalKind kind = LAIRS[index - GATES];

            BlockPos base = null;
            EnumFacing facing = toward;
            EntityLairPortal sample = new EntityLairPortal(world);
            for (int turn = 0; turn < 4 && base == null; turn++) {
                EnumFacing side = EnumFacing.getHorizontal((toward.getHorizontalIndex() + turn) & 3);
                for (int distance = 3; distance <= 6 && base == null; distance++) {
                    BlockPos candidate = stone.getPosition().offset(side, distance);
                    sample.prepare(candidate, side, null, side);
                    if (LairPortals.space(world, sample)) { base = candidate; facing = side; }
                }
            }
            if (base == null) { say(player, "no_room"); return; }
            // A lair is built the first time somebody asks for it (a few seconds), and every portal after it leads to the same one.
            try {
                if (!AutomaticLairPortals.open(world, player, base, facing, kind)) { say(player, "failed"); return; }
            } catch (net.minecraft.command.CommandException busy) {
                say(player, "busy");
                return;
            }
        }
        RuneAmethyst.take(player, cost);
        world.playSound(null, stone.getPosition(), SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, .8F, 1.4F);
        say(player, "opened");
        channel.sendTo(new State(entityId, RuneAmethyst.count(player), false), player);
    }

    // ------------------------------------------------------------------------------------------------ the wire

    public static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_runes");
        channel.registerMessage(Ask.Handler.class, Ask.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, State.class, 1, Side.CLIENT);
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