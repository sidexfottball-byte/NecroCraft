package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.client.MercenaryOfferClient;

/** Private, transient invitations for the old mercenary-offer interaction. */
public final class MercenaryOfferNetwork {
    private static final int PASSIVE = 0, INTERACTIVE = 1, REJECTED = 2, HANDLED = 3;
    private static SimpleNetworkWrapper channel;

    private MercenaryOfferNetwork() {}

    static void register(SimpleNetworkWrapper wrapper) {
        channel = wrapper;
        wrapper.registerMessage(AnswerHandler.class, Answer.class, 60, Side.SERVER);
        wrapper.registerMessage(UpdateHandler.class, Update.class, 61, Side.CLIENT);
    }

    static void offer(EntityPlayerMP player, UUID group, String name, String kindId,
                      int count, int category, int remainingTicks, boolean interactive) {
        Update update = new Update(group, interactive ? INTERACTIVE : PASSIVE);
        update.dimension = player.dimension;
        update.name = limit(name, 48);
        update.kindId = limit(kindId, 24);
        update.count = Math.min(count, 255);
        update.category = category;
        update.remainingTicks = remainingTicks;
        channel.sendTo(update, player);
    }

    /** Sends only the group from a server offer and the player's chosen button. */
    public static void respond(UUID group, boolean hire) {
        if (group != null) channel.sendToServer(new Answer(group, hire));
    }

    private static String limit(String text, int maximum) {
        String clean = net.minecraft.util.StringUtils.stripControlCodes(text).replace('\n', ' ').replace('\r', ' ');
        if (clean.length() <= maximum) return clean;
        int end = Character.isHighSurrogate(clean.charAt(maximum - 1)) ? maximum - 1 : maximum;
        return clean.substring(0, end);
    }

    public static final class Answer implements IMessage {
        UUID group;
        boolean hire;

        public Answer() {}
        Answer(UUID group, boolean hire) { this.group = group; this.hire = hire; }

        @Override public void fromBytes(ByteBuf b) {
            group = new UUID(b.readLong(), b.readLong());
            hire = b.readBoolean();
        }

        @Override public void toBytes(ByteBuf b) {
            b.writeLong(group.getMostSignificantBits());
            b.writeLong(group.getLeastSignificantBits());
            b.writeBoolean(hire);
        }
    }

    public static final class AnswerHandler implements IMessageHandler<Answer, IMessage> {
        @Override public IMessage onMessage(Answer answer, MessageContext context) {
            NetHandlerPlayServer handler = context.getServerHandler();
            EntityPlayerMP player = handler.player;
            if (player != null && answer.group != null) player.getServerWorld().addScheduledTask(() -> {
                if (player.connection != handler || !handler.netManager.isChannelOpen()) return;
                boolean valid = MercenaryCompany.answerOffer(player, answer.group, answer.hire);
                channel.sendTo(new Update(answer.group, valid ? HANDLED : REJECTED), player);
            });
            return null;
        }
    }

    public static final class Update implements IMessage {
        UUID group;
        int action, dimension, count, category, remainingTicks;
        String name, kindId;

        public Update() {}
        Update(UUID group, int action) { this.group = group; this.action = action; }

        @Override public void fromBytes(ByteBuf b) {
            action = b.readUnsignedByte();
            group = new UUID(b.readLong(), b.readLong());
            if (action == PASSIVE || action == INTERACTIVE) {
                dimension = b.readInt();
                PacketBuffer packet = new PacketBuffer(b);
                name = packet.readString(48);
                kindId = packet.readString(24);
                count = b.readUnsignedByte();
                category = b.readUnsignedByte();
                remainingTicks = b.readUnsignedShort();
            }
        }

        @Override public void toBytes(ByteBuf b) {
            b.writeByte(action);
            b.writeLong(group.getMostSignificantBits());
            b.writeLong(group.getLeastSignificantBits());
            if (action == PASSIVE || action == INTERACTIVE) {
                b.writeInt(dimension);
                PacketBuffer packet = new PacketBuffer(b);
                packet.writeString(name);
                packet.writeString(kindId);
                b.writeByte(count);
                b.writeByte(category);
                b.writeShort(remainingTicks);
            }
        }
    }

    public static final class UpdateHandler implements IMessageHandler<Update, IMessage> {
        @Override public IMessage onMessage(Update update, MessageContext context) {
            if (update.action == HANDLED || update.action == REJECTED)
                MercenaryOfferClient.resolved(context.netHandler, update.group, update.action == HANDLED);
            else if ((update.action == PASSIVE || update.action == INTERACTIVE)
                    && update.count > 0 && update.category < 3 && update.remainingTicks > 0
                    && update.remainingTicks <= 12001)
                MercenaryOfferClient.receive(context.netHandler, update.group, update.dimension, update.name,
                        update.kindId, update.count, update.category, update.remainingTicks, update.action == INTERACTIVE);
            return null;
        }
    }
}
