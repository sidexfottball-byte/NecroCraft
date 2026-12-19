package studio.osx2.necrocraft.weather;

import java.util.Collections;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/** /necro_weather auto|rain|snow|downpour|reroll|info. Vanilla /weather still starts and stops the weather. */
public class WeatherCommand extends CommandBase {
    @Override public String getName() { return "necro_weather"; }
    @Override public String getUsage(ICommandSender sender) { return "/necro_weather <auto|rain|snow|downpour|reroll|info>"; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 1) throw new WrongUsageException(getUsage(sender));
        World overworld = server.getWorld(0);
        String a = args[0].toLowerCase(java.util.Locale.ROOT);
        if (a.equals("auto")) {
            WeatherServer.force(overworld, -1);
            sender.sendMessage(new TextComponentTranslation("necrocraft.weather.auto"));
        } else if (a.equals("reroll")) {
            WeatherServer.reroll(overworld);
            sender.sendMessage(new TextComponentTranslation("necrocraft.weather.reroll"));
        } else if (a.equals("info")) {
            BlockPos pos = sender.getPosition();
            WeatherKind here = RegionalWeather.kindAt(overworld, overworld.getPrecipitationHeight(pos));
            sender.sendMessage(new TextComponentTranslation("necrocraft.weather.info",
                    new TextComponentTranslation("necrocraft.weather.kind." + here.name().toLowerCase(java.util.Locale.ROOT)),
                    overworld.isRaining() ? "+" : "-", RegionalWeather.forced >= 0 ? "+" : "-"));
        } else {
            WeatherKind kind = WeatherKind.byName(a);
            if (kind == null) throw new WrongUsageException(getUsage(sender));
            WeatherServer.force(overworld, kind.ordinal());
            sender.sendMessage(new TextComponentTranslation("necrocraft.weather.forced",
                    new TextComponentTranslation("necrocraft.weather.kind." + a)));
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos target) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "auto", "rain", "snow", "downpour", "reroll", "info")
                : Collections.emptyList();
    }
}
