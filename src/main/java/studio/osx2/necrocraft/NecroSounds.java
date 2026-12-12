package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** The sounds and music of the gates (docs/art/gate_sounds.js), the goblins and the other places (world_sounds.js). */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NecroSounds {
    public static final SoundEvent AMBIENT = sound("ambient"), BATTLE = sound("battle"), IGRIS_THEME = sound("igris_theme"), IGRIS_ROOM = sound("igris_room");
    public static final SoundEvent SLASH = sound("slash"), BLOW = sound("blow"), STEP = sound("step"), SLAM = sound("slam"),
            CHOKE = sound("choke"), WAKE = sound("wake"), RUNE = sound("rune"), OPEN = sound("open");

    public static final SoundEvent GOBLIN_IDLE = event("goblin.idle"), GOBLIN_HURT = event("goblin.hurt"), GOBLIN_DEATH = event("goblin.death"),
            GOBLIN_LAUGH = event("goblin.laugh"), GOBLIN_CRY = event("goblin.cry"), GOBLIN_KING = event("goblin.king"), GOBLIN_TRADE = event("goblin.trade");
    public static final SoundEvent GOBLIN_CAMP = event("music.goblin_camp"), GOBLIN_WAR = event("music.goblin_war"),
            QUEEN_DEPTHS = event("music.queen_depths"), QUEEN_FIGHT = event("music.queen_fight"), PENALTY = event("music.penalty"),
            TOWER = event("music.tower");

    static final SoundEvent GOBLIN_MINE_CHAIN=event("goblin.mine_chain");
    private static SimpleNetworkWrapper channel;
    /** Client: until when (by the system clock) the server says the gate's monsters are alive around the player. */
    public static volatile long fightUntil;
    private static volatile IgrisRoom room;
    private static volatile long roomUntil;

    public static boolean inIgrisRoom(net.minecraft.entity.player.EntityPlayer player) {
        IgrisRoom current = room;
        return player != null && player.dimension == GateSystem.ID && player.isEntityAlive() && !player.isSpectator()
                && current != null && current.active && System.currentTimeMillis() < roomUntil
                && GateRules.insideRoom(current.gate, current.bounds, player.posX, player.posY, player.posZ);
    }

    public static void clearRoomMusic() { room = null; roomUntil = 0; }

    static void igrisRoom(EntityPlayerMP player, int gate, int[] bounds) {
        if (player.connection != null) channel.sendTo(new IgrisRoom(gate, bounds), player);
    }

    private NecroSounds() {}

    static void network() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_mood");
        channel.registerMessage(FightHandler.class, Fight.class, 0, Side.CLIENT);
        channel.registerMessage(IgrisRoomHandler.class, IgrisRoom.class, 1, Side.CLIENT);
    }

    /** Only the server knows which monsters are the gate's and which are the player's own shadows. */
    static void fighting(EntityPlayerMP player) {
        if (player.connection != null) channel.sendTo(new Fight(), player);
    }

    public static final class Fight implements IMessage {
        @Override public void fromBytes(ByteBuf buffer) {}
        @Override public void toBytes(ByteBuf buffer) {}
    }

    public static final class FightHandler implements IMessageHandler<Fight, IMessage> {
        @Override public IMessage onMessage(Fight message, MessageContext context) {
            fightUntil = System.currentTimeMillis() + 4000;
            return null;
        }
    }

    /** The server sends the actual accessible boss-room bounds, not an entity-distance guess. */
    public static final class IgrisRoom implements IMessage {
        private boolean active;
        private int gate;
        private int[] bounds = new int[3];

        public IgrisRoom() {}
        IgrisRoom(int gate, int[] bounds) {
            this.active = bounds != null;
            this.gate = gate;
            if (bounds != null) this.bounds = bounds.clone();
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeBoolean(active);
            if (active) {
                buffer.writeInt(gate);
                for (int n : bounds) buffer.writeInt(n);
            }
        }
        @Override public void fromBytes(ByteBuf buffer) {
            active = buffer.readBoolean();
            if (active) {
                gate = buffer.readInt();
                for (int i = 0; i < bounds.length; i++) bounds[i] = buffer.readInt();
            }
        }
    }

    public static final class IgrisRoomHandler implements IMessageHandler<IgrisRoom, IMessage> {
        @Override public IMessage onMessage(IgrisRoom message, MessageContext context) {
            roomUntil = System.currentTimeMillis() + 2000;
            room = message;
            return null;
        }
    }

    private static SoundEvent sound(String name) { return event("gate." + name); }

    private static SoundEvent event(String name) {
        ResourceLocation id = new ResourceLocation(NecroCraft.ID, name);
        return new SoundEvent(id).setRegistryName(id);
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(AMBIENT, BATTLE, IGRIS_THEME, IGRIS_ROOM, SLASH, BLOW, STEP, SLAM, CHOKE, WAKE, RUNE, OPEN);
        event.getRegistry().registerAll(GOBLIN_IDLE, GOBLIN_HURT, GOBLIN_DEATH, GOBLIN_LAUGH, GOBLIN_CRY, GOBLIN_KING, GOBLIN_TRADE,
                GOBLIN_CAMP, GOBLIN_WAR, QUEEN_DEPTHS, QUEEN_FIGHT, PENALTY, TOWER, GOBLIN_MINE_CHAIN);
    }
}
