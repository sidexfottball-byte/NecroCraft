package studio.osx2.necrocraft;

import java.util.Collections;
import java.util.Random;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

final class SwampCommand extends CommandBase {
    @Override public String getName() {return "necro_swamp";}
    @Override public String getUsage(ICommandSender sender) {return "necrocraft.swamp.usage";}

    @Override public void execute(MinecraftServer server,ICommandSender sender,String[] args) throws CommandException {
        boolean build=args.length==2 && args[0].equals("heart") && args[1].equals("build");
        if(args.length>2 || (args.length>=1 && !args[0].equals("heart")) || (args.length==2 && !build)) throw new CommandException(getUsage(sender));
        World world=sender.getEntityWorld();
        if(world.provider.getDimension()!=0) throw new CommandException("necrocraft.swamp.overworld");
        BlockPos at=sender.getPosition();
        if(build) {
            BlockPos missing=SwampHeart.missingNearest(world,at);
            if(missing==null) throw new CommandException("necrocraft.swamp.heart_all");
            if(!SwampHeart.forceBuild(world,missing)) {
                sender.sendMessage(new TextComponentTranslation("necrocraft.swamp.heart_far",missing.getX(),missing.getZ()));
                return;
            }
            sender.sendMessage(new TextComponentTranslation("necrocraft.swamp.heart_built",missing.getX(),missing.getZ()));
            return;
        }
        if(args.length==1) {
            BlockPos heart=SwampHeart.nearest(world,at);
            if(heart==null) throw new CommandException("necrocraft.swamp.heart_none");
            sender.sendMessage(new TextComponentTranslation("necrocraft.swamp.heart",heart.getX(),heart.getY(),heart.getZ()));
            return;
        }
        BlockPos found=world.getBiomeProvider().findBiomePosition(at.getX(),at.getZ(),2048,
                Collections.singletonList(InfectedSwamp.biome()),new Random(world.getSeed() ^ at.toLong()));
        if(found==null) throw new CommandException("necrocraft.swamp.not_found");
        sender.sendMessage(new TextComponentTranslation("necrocraft.swamp.found",found.getX(),found.getZ()));
    }
}
