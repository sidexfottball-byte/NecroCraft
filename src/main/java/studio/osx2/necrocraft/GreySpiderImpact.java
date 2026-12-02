package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import studio.osx2.necrocraft.client.GreySpiderImpactClient;

public final class GreySpiderImpact implements IMessage {
    public enum Style {
        HAMMER, BOULDER_RAM, BOULDER_SLAM, DRILL_ERUPT, DRILL_CLAW, DRILL_TRAIL,
        SHIELD_BLOCK, SHIELD_BASH, SHIELD_CLAW, HOOK_HIT, HOOK_WALL, HOOK_BITE
    }

    private static final Style[] STYLES=Style.values();

    private Style style;
    private double x,y,z;
    private float yaw;
    private int state,seed,dimension;

    public GreySpiderImpact() {}

    static void emit(World world,Style style,Vec3d point,Vec3d direction) {
        if (!(world instanceof WorldServer)) return;
        GreySpiderImpact message=new GreySpiderImpact();
        message.style=style;
        message.x=point.x;
        message.y=point.y;
        message.z=point.z;
        message.yaw=(float)Math.atan2(direction.z,direction.x);
        BlockPos at=new BlockPos(point.x,point.y-.08,point.z);
        message.state=Block.getStateId(world.isBlockLoaded(at,false) && !world.isAirBlock(at)
                ?world.getBlockState(at):Blocks.STONE.getDefaultState());
        message.seed=world.rand.nextInt();
        message.dimension=world.provider.getDimension();
        BestiaryProgressNetwork.greySpiderImpact(message,message.dimension,point);
    }

    @Override public void toBytes(ByteBuf buf) {
        buf.writeByte(style.ordinal()).writeDouble(x).writeDouble(y).writeDouble(z).writeFloat(yaw)
                .writeInt(state).writeInt(seed).writeInt(dimension);
    }

    @Override public void fromBytes(ByteBuf buf) {
        int type=buf.readUnsignedByte();
        style=type<STYLES.length?STYLES[type]:null;
        x=buf.readDouble(); y=buf.readDouble(); z=buf.readDouble(); yaw=buf.readFloat();
        state=buf.readInt(); seed=buf.readInt(); dimension=buf.readInt();
    }

    public static final class Handler implements IMessageHandler<GreySpiderImpact,IMessage> {
        @Override public IMessage onMessage(GreySpiderImpact msg,MessageContext ctx) {
            if (msg.style!=null && Double.isFinite(msg.x) && Double.isFinite(msg.y) && Double.isFinite(msg.z)
                    && Float.isFinite(msg.yaw)) {
                INetHandler connection=ctx.netHandler;
                GreySpiderImpactClient.receive(connection,msg.dimension,msg.style,new Vec3d(msg.x,msg.y,msg.z),msg.yaw,msg.state,msg.seed);
            }
            return null;
        }
    }
}
