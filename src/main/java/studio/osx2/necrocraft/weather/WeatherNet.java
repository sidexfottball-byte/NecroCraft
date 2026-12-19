package studio.osx2.necrocraft.weather;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Tells clients how the server draws the weather regions, so both sides agree on where it snows. */
public final class WeatherNet {
    private static SimpleNetworkWrapper channel;

    private WeatherNet() {}

    /** Call in init. */
    public static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("necrocraft_wx");
        channel.registerMessage(Handler.class, Sync.class, 0, Side.CLIENT);
    }

    static void send(EntityPlayerMP player, Sync message) {
        if (channel != null && player.connection != null) channel.sendTo(message, player);
    }

    static void sendAll(Sync message) {
        if (channel != null) channel.sendToAll(message);
    }

    public static final class Sync implements IMessage {
        boolean enabled;
        long salt;
        int forced, regionSize, warmSnowPercent;

        public Sync() {}

        Sync(boolean enabled, long salt, int forced, int regionSize, int warmSnowPercent) {
            this.enabled = enabled;
            this.salt = salt;
            this.forced = forced;
            this.regionSize = regionSize;
            this.warmSnowPercent = warmSnowPercent;
        }

        @Override public void fromBytes(ByteBuf buf) {
            enabled = buf.readBoolean();
            salt = buf.readLong();
            forced = buf.readInt();
            regionSize = buf.readInt();
            warmSnowPercent = buf.readInt();
        }

        @Override public void toBytes(ByteBuf buf) {
            buf.writeBoolean(enabled);
            buf.writeLong(salt);
            buf.writeInt(forced);
            buf.writeInt(regionSize);
            buf.writeInt(warmSnowPercent);
        }
    }

    public static final class Handler implements IMessageHandler<Sync, IMessage> {
        @Override public IMessage onMessage(Sync m, MessageContext ctx) {
            apply(m);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void apply(Sync m) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                RegionalWeather.salt = m.salt;
                RegionalWeather.forced = m.forced;
                RegionalWeather.regionSize = m.regionSize;
                RegionalWeather.warmSnowPercent = m.warmSnowPercent;
                RegionalWeather.enabled = m.enabled;
                studio.osx2.necrocraft.weather.client.WeatherClient.refresh();
            });
        }
    }
}
