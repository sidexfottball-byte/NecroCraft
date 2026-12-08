package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** Operator command: builds a supported nest near the player in a valid habitat. */
final class NestCommand extends CommandBase {
    @Override public String getName() { return "necro_nest"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.nest.usage"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        if (world.provider.getDimension() != 0) throw new CommandException("necrocraft.nest.overworld");
        BlockPos here=player.getPosition();
        EnumFacing ahead=player.getHorizontalFacing();
        BlockPos target=here.offset(ahead,8);
        SpiderNests data=SpiderNests.get(world);
        NestSites mine=NestSites.mine(world,here,false,data);
        if(mine!=null) {
            if(!SpiderNests.place(world,mine,world.rand,data)) throw new CommandException("necrocraft.nest.failed");
        } else {
            BlockPos surface=new BlockPos(here.getX(),world.getSeaLevel(),here.getZ());
            if(world.getBiome(here)!=InfectedSwamp.biome() || here.getY()<surface.getY()-4)
                throw new CommandException("necrocraft.nest.habitat");
            BlockPos[] candidates={target,target.offset(ahead.rotateY(),4),target.offset(ahead.rotateYCCW(),4),
                    target.offset(ahead,4),target.offset(ahead.getOpposite(),3)};
            boolean placed=false;
            for(BlockPos candidate:candidates) if(SpiderNests.place(world,candidate,world.rand,true)) {
                placed=true;
                break;
            }
            if(!placed) throw new CommandException("necrocraft.nest.failed");
        }
        sender.sendMessage(new TextComponentTranslation("necrocraft.nest.built"));
    }
}
