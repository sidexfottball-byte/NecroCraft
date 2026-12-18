package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/**
 * The talk window of the tavern's residents. The server opens it with {@link Open}; the buttons come back as {@link Act};
 * what the resident answers goes to the window as {@link Say}, so no line of the conversation is written in the chat.
 */
public final class TavernTalk {
    private static SimpleNetworkWrapper channel;

    private TavernTalk() {}

    public static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_talk");
        channel.registerMessage(OpenHandler.class, Open.class, 0, Side.CLIENT);
        channel.registerMessage(SayHandler.class, Say.class, 1, Side.CLIENT);
        channel.registerMessage(ActHandler.class, Act.class, 2, Side.SERVER);
    }

    static void open(EntityPlayerMP player, int id, String name, int rank, int hireCost, boolean free, String hello) {
        Open m = new Open();
        m.id = id;
        m.name = name;
        m.rank = rank;
        m.hireCost = hireCost;
        m.free = free;
        m.hello = hello;
        channel.sendTo(m, player);
    }

    /** One line from the resident, shown in the window. */
    static void say(EntityPlayerMP player, ITextComponent text) {
        Say m = new Say();
        m.json = ITextComponent.Serializer.componentToJson(text);
        channel.sendTo(m, player);
    }

    public static final class Open implements IMessage {
        public int id, rank, hireCost;
        public boolean free;
        public String name = "", hello = "";

        @Override public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeByte(rank);
            b.writeShort(hireCost);
            b.writeBoolean(free);
            ByteBufUtils.writeUTF8String(b, name);
            ByteBufUtils.writeUTF8String(b, hello);
        }

        @Override public void fromBytes(ByteBuf b) {
            id = b.readInt();
            rank = b.readUnsignedByte();
            hireCost = b.readUnsignedShort();
            free = b.readBoolean();
            name = ByteBufUtils.readUTF8String(b);
            hello = ByteBufUtils.readUTF8String(b);
        }
    }

    public static final class Say implements IMessage {
        public String json = "";

        @Override public void toBytes(ByteBuf b) { ByteBufUtils.writeUTF8String(b, json); }

        @Override public void fromBytes(ByteBuf b) { json = ByteBufUtils.readUTF8String(b); }
    }

    /** A button of the window: 0 chat, 1 treat, 2 work, 3 hire. */
    public static final class Act implements IMessage {
        public int id, action;

        public Act() {}

        public Act(int id, int action) {
            this.id = id;
            this.action = action;
        }

        @Override public void toBytes(ByteBuf b) { b.writeInt(id); b.writeByte(action); }

        @Override public void fromBytes(ByteBuf b) { id = b.readInt(); action = b.readUnsignedByte(); }
    }

    /** Client side: sends a button press. */
    public static void press(int id, int action) { channel.sendToServer(new Act(id, action)); }

    public static final class OpenHandler implements IMessageHandler<Open, IMessage> {
        @Override public IMessage onMessage(Open m, MessageContext ctx) {
            studio.osx2.necrocraft.client.TavernTalkClient.open(m);
            return null;
        }
    }

    public static final class SayHandler implements IMessageHandler<Say, IMessage> {
        @Override public IMessage onMessage(Say m, MessageContext ctx) {
            studio.osx2.necrocraft.client.TavernTalkClient.say(m.json);
            return null;
        }
    }

    public static final class ActHandler implements IMessageHandler<Act, IMessage> {
        @Override public IMessage onMessage(Act m, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Entity e = player.world.getEntityByID(m.id);
                if (!TavernLife.resident(e) || player.getDistanceSq(e) > 64) {
                    say(player, new net.minecraft.util.text.TextComponentTranslation("necrocraft.tavern.talk.far"));
                    return;
                }
                TavernLife.act(player, (EntityMercenary) e, m.action);
            });
            return null;
        }
    }
}
