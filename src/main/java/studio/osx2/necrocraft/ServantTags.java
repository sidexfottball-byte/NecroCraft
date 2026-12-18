package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Tells each player whose servants stand around, when more than one player is on the server. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ServantTags {
    private static final int REACH = 40, MOST = 80, LASTS = 3000;
    private static SimpleNetworkWrapper channel;

    /** What the client was last told: whose a servant is, and until when to believe it. */
    public static final class Tag {
        public final boolean mine;
        public final String owner;
        public final long until;

        private Tag(boolean mine, String owner) {
            this.mine = mine;
            this.owner = owner;
            this.until = System.currentTimeMillis() + LASTS;
        }
    }

    /** Client side, by entity number. */
    public static final java.util.Map<Integer, Tag> SHOWN = new ConcurrentHashMap<>();

    /** Client side: another player is on the server, so the signs over servants are worth showing. */
    public static volatile boolean company;

    private ServantTags() {}

    public static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_tags");
        channel.registerMessage(Handler.class, Tags.class, 0, Side.CLIENT);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 10 != 0) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.getServer() == null) return;
        send(player);
    }

    static void send(EntityPlayerMP player) {
        Tags message = new Tags();
        // Alone there is nothing to mix up, so the signs stay off; the shadow tint is for everyone.
        message.company = player.getServer().getCurrentPlayerCount() >= 2;
        for (EntityLiving pet : player.world.getEntitiesWithinAABB(EntityLiving.class, player.getEntityBoundingBox().grow(REACH))) {
            UUID owner = Servants.ownerOf(pet);
            if (owner == null || message.ids.size() >= MOST) continue;
            boolean mine = owner.equals(player.getUniqueID());
            EntityPlayerMP master = player.getServer().getPlayerList().getPlayerByUUID(owner);
            message.ids.add(pet.getEntityId());
            message.mine.add(mine);
            message.owners.add(mine ? "" : master == null ? "?" : master.getName());
        }
        if (!message.ids.isEmpty()) channel.sendTo(message, player);
    }

    public static final class Tags implements IMessage {
        private boolean company;
        private final List<Integer> ids = new ArrayList<>();
        private final List<Boolean> mine = new ArrayList<>();
        private final List<String> owners = new ArrayList<>();

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeBoolean(company);
            buffer.writeByte(ids.size());
            for (int i = 0; i < ids.size(); i++) {
                buffer.writeInt(ids.get(i));
                buffer.writeBoolean(mine.get(i));
                ByteBufUtils.writeUTF8String(buffer, owners.get(i));
            }
        }

        @Override public void fromBytes(ByteBuf buffer) {
            company = buffer.readBoolean();
            int count = Math.min(MOST, buffer.readUnsignedByte());
            for (int i = 0; i < count; i++) {
                ids.add(buffer.readInt());
                mine.add(buffer.readBoolean());
                owners.add(ByteBufUtils.readUTF8String(buffer));
            }
        }
    }

    public static final class Handler implements IMessageHandler<Tags, IMessage> {
        @Override public IMessage onMessage(Tags message, MessageContext context) {
            long now = System.currentTimeMillis();
            company = message.company;
            SHOWN.values().removeIf(tag -> tag.until < now);
            for (int i = 0; i < message.ids.size(); i++)
                SHOWN.put(message.ids.get(i), new Tag(message.mine.get(i), message.owners.get(i)));
            return null;
        }
    }
}
