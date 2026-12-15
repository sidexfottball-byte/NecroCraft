package studio.osx2.necrocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;

/**
 * /necro_system: the window of the System. Everyone can use it. It lists the rank, the daily contracts and the trial of
 * the current rank, and the lines carry clickable buttons for the sub-commands.
 */
final class SystemCommand extends CommandBase {
    @Override public String getName() { return "necro_system"; }

    @Override public String getUsage(ICommandSender sender) { return "necrocraft.system.usage"; }

    @Override public int getRequiredPermissionLevel() { return 0; }

    @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length == 1) return sender.canUseCommand(2, getName())
                ? getListOfStringsMatchingLastWord(args, "claim", "robbery")
                : getListOfStringsMatchingLastWord(args, "claim");
        if (args.length == 2 && "claim".equals(args[0])) {
            List<String> ids = new ArrayList<>();
            for (SystemQuests.Quest quest : new SystemQuests.Quest[]{SystemQuests.Quest.GATE_RACE,SystemQuests.Quest.CROWNS,SystemQuests.Quest.CLEAN_CURRENT}) ids.add(quest.id);
            return getListOfStringsMatchingLastWord(args, ids);
        }
        return new ArrayList<>();
    }

    private static ITextComponent button(String key, String command, TextFormatting color) {
        ITextComponent text = new TextComponentTranslation(key);
        text.getStyle().setColor(color).setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return text;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        if (args.length == 1 && "robbery".equals(args[0])) {
            if (!sender.canUseCommand(2, getName())) throw new CommandException("commands.generic.permission");
            Challenges.startRobbery(player);
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) throw new CommandException("necrocraft.system.unavailable");
        NBTTagCompound book = progress.system;
        long day = SystemQuests.day(player);
        int salt = SystemQuests.salt(player);
        SystemQuests.pulse(player,progress,player.world.getTotalWorldTime());
        if (args.length >= 1) {
            switch (args[0]) {
                case "claim": {
                    SystemQuests.Quest quest = quest(args);
                    SystemQuests.Reward reward = SystemQuests.claim(book, quest);
                    if (reward == null) throw new CommandException("necrocraft.system.not_ready");
                    player.sendMessage(new TextComponentTranslation("necrocraft.system.claimed", name(quest)));
                    SystemQuests.grant(player, quest, reward);
                    break;
                }
                default:
                    throw new CommandException("necrocraft.system.usage");
            }
        }
        panel(player, book, day, salt);
    }

    private static SystemQuests.Quest quest(String[] args) throws CommandException {
        SystemQuests.Quest quest = args.length < 2 ? null : SystemQuests.Quest.byId(args[1]);
        if (quest == null) throw new CommandException("necrocraft.system.unknown_quest");
        return quest;
    }

    private static ITextComponent name(SystemQuests.Quest quest) {
        return new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name");
    }

    private static void panel(EntityPlayerMP player, NBTTagCompound book, long day, int salt) {
        int rank = SystemQuests.rank(book);
        ITextComponent head = new TextComponentTranslation("necrocraft.system.header", new TextComponentTranslation("necrocraft.system.rank." + rank), rank);
        head.getStyle().setColor(TextFormatting.GREEN).setBold(true);
        player.sendMessage(head);
        boolean any = false;
        for (SystemQuests.Quest quest : SystemQuests.Quest.values()) {
            if (!SystemQuests.isActive(book, quest)) continue;
            if (!any) player.sendMessage(new TextComponentTranslation("necrocraft.system.active"));
            any = true;
            ITextComponent line = new TextComponentTranslation("necrocraft.system.line", name(quest), SystemQuests.progressOf(book, quest), quest.target);
            line.appendText(" ");
            if (SystemQuests.ready(book, quest)) line.appendSibling(button("necrocraft.system.button.claim", "/necro_system claim " + quest.id, TextFormatting.GOLD));
            player.sendMessage(line);
            player.sendMessage(new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".desc"));
        }
        if (!any) player.sendMessage(new TextComponentTranslation("necrocraft.system.none_active"));
    }
}
