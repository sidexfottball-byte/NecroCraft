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
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "accept", "claim", "track", "gate", "return");
        if (args.length == 2 && ("accept".equals(args[0]) || "claim".equals(args[0]))) {
            List<String> ids = new ArrayList<>();
            for (SystemQuests.Quest quest : SystemQuests.Quest.values()) ids.add(quest.id);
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
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) throw new CommandException("necrocraft.system.unavailable");
        NBTTagCompound book = progress.system;
        long day = SystemQuests.day(player);
        int salt = SystemQuests.salt(player);
        SystemQuests.refresh(book, day);
        if (args.length >= 1) {
            switch (args[0]) {
                case "accept": {
                    SystemQuests.Quest quest = quest(args);
                    if (!SystemQuests.accept(book, quest, day, salt)) throw new CommandException("necrocraft.system.cannot_accept");
                    player.sendMessage(new TextComponentTranslation("necrocraft.system.accepted", name(quest)));
                    break;
                }
                case "claim": {
                    SystemQuests.Quest quest = quest(args);
                    SystemQuests.Reward reward = SystemQuests.claim(book, quest);
                    if (reward == null) throw new CommandException("necrocraft.system.not_ready");
                    player.sendMessage(new TextComponentTranslation("necrocraft.system.claimed", name(quest)));
                    SystemQuests.grant(player, quest, reward);
                    break;
                }
                case "track":
                    track(player);
                    return;
                case "gate":
                    gate(player, book);
                    return;
                case "return":
                    back(player, book);
                    return;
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
        player.sendMessage(new TextComponentTranslation("necrocraft.system.offers"));
        for (SystemQuests.Quest quest : SystemQuests.offers(book, day, salt)) {
            boolean taken = SystemQuests.isActive(book, quest);
            boolean done = quest.daily() ? SystemQuests.doneToday(book, quest) : SystemQuests.doneForever(book, quest);
            ITextComponent line = new TextComponentTranslation(quest.daily() ? "necrocraft.system.offer_daily" : "necrocraft.system.offer_trial", name(quest), quest.target);
            line.appendText(" ");
            if (done) line.appendSibling(new TextComponentTranslation("necrocraft.system.done"));
            else if (!taken) line.appendSibling(button("necrocraft.system.button.accept", "/necro_system accept " + quest.id, TextFormatting.AQUA));
            else line.appendSibling(new TextComponentTranslation("necrocraft.system.taken"));
            player.sendMessage(line);
        }
        ITextComponent tools = new TextComponentString("");
        tools.appendSibling(button("necrocraft.system.button.track", "/necro_system track", TextFormatting.YELLOW));
        tools.appendText("  ");
        tools.appendSibling(button("necrocraft.system.button.gate", "/necro_system gate", TextFormatting.LIGHT_PURPLE));
        tools.appendText("  ");
        tools.appendSibling(button("necrocraft.system.button.return", "/necro_system return", TextFormatting.GRAY));
        player.sendMessage(tools);
    }

    static void track(EntityPlayerMP player) throws CommandException {
        WorldServer world = player.getServerWorld();
        BlockPos best = null;
        String kind = null;
        double distance = Double.MAX_VALUE;
        for (NecromancerTower.Tower tower : NecromancerTower.get(world).towers) {
            double d = tower.base.distanceSq(player.getPosition());
            if (d < distance) {
                distance = d;
                best = tower.base;
                kind = "tower";
            }
        }
        for (SpiderNests.Nest nest : SpiderNests.get(world).nests) {
            if (nest.cleared) continue;
            double d = nest.chest.distanceSq(player.getPosition());
            if (d < distance) {
                distance = d;
                best = nest.chest;
                kind = "nest";
            }
        }
        if (best == null) throw new CommandException("necrocraft.system.nothing_known");
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.system.track." + kind, best.getX(), best.getZ(), (int) Math.sqrt(distance)), true);
    }

    static void gate(EntityPlayerMP player, NBTTagCompound book) throws CommandException {
        WorldServer world = player.getServerWorld();
        if (world.provider.getDimension() != 0) throw new CommandException("necrocraft.system.overworld");
        if (SystemQuests.rank(book) < 0) throw new CommandException("necrocraft.system.cannot_accept");
        NecromancerTower data = NecromancerTower.get(world);
        NecromancerTower.Tower target = null;
        double distance = Double.MAX_VALUE;
        for (NecromancerTower.Tower tower : data.towers) {
            double d = tower.base.distanceSq(player.getPosition());
            if (d < distance) {
                distance = d;
                target = tower;
            }
        }
        if (target == null) {
            BlockPos ahead = player.getPosition().offset(player.getHorizontalFacing(), 90);
            world.getChunkFromBlockCoords(ahead);
            if (!NecromancerTower.site(world, ahead, world.rand, true)) throw new CommandException("necrocraft.tower.failed");
            target = data.towers.get(data.towers.size() - 1);
        }
        if (!book.hasKey("Return")) {
            NBTTagCompound back = new NBTTagCompound();
            back.setInteger("X", player.getPosition().getX());
            back.setInteger("Y", player.getPosition().getY());
            back.setInteger("Z", player.getPosition().getZ());
            book.setTag("Return", back);
        }
        BlockPos door = target.pos(0, 0, target.big() ? -15 : -11);
        world.getChunkFromBlockCoords(door);
        BlockPos ground = world.getTopSolidOrLiquidBlock(door);
        player.setPositionAndUpdate(ground.getX() + .5, ground.getY(), ground.getZ() + .5);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.system.gate"), true);
    }

    static void back(EntityPlayerMP player, NBTTagCompound book) throws CommandException {
        if (!book.hasKey("Return")) throw new CommandException("necrocraft.system.no_return");
        if (player.dimension != 0) throw new CommandException("necrocraft.system.overworld");
        NBTTagCompound back = book.getCompoundTag("Return");
        book.removeTag("Return");
        player.setPositionAndUpdate(back.getInteger("X") + .5, back.getInteger("Y"), back.getInteger("Z") + .5);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.system.returned"), true);
    }
}
