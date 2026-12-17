package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Opens the job board on the client. Taking and dropping a job goes back through /necro_job, which checks everything itself. */
public final class TavernBoardNet {
    private static final SimpleNetworkWrapper NET = NetworkRegistry.INSTANCE.newSimpleChannel("necro_tav_board");
    private static boolean registered;

    private TavernBoardNet() {}

    static void register() {
        if (registered) return;
        NET.registerMessage(OpenHandler.class, Open.class, 0, Side.CLIENT);
        registered = true;
    }

    static void open(EntityPlayer player, BlockPos pos, NBTTagCompound active) {
        if (!(player instanceof EntityPlayerMP) || !registered) return;
        NBTTagCompound data = new NBTTagCompound();
        data.setLong("Pos", pos.toLong());
        data.setInteger("Rep", TavernRep.points(player));
        data.setBoolean("Festival", TavernFestival.on(player.world));
        if (active != null) data.setTag("Active", active.copy());
        NET.sendTo(new Open(data), (EntityPlayerMP) player);
    }

    public static final class Open implements IMessage {
        NBTTagCompound data;

        public Open() {}

        Open(NBTTagCompound data) { this.data = data; }

        @Override public void fromBytes(ByteBuf buf) { data = ByteBufUtils.readTag(buf); }

        @Override public void toBytes(ByteBuf buf) { ByteBufUtils.writeTag(buf, data); }
    }

    public static final class OpenHandler implements IMessageHandler<Open, IMessage> {
        @Override public IMessage onMessage(Open message, MessageContext context) {
            if (context.side == Side.CLIENT && message.data != null) studio.osx2.necrocraft.client.TavernBoardScreen.receive(message.data);
            return null;
        }
    }
}
