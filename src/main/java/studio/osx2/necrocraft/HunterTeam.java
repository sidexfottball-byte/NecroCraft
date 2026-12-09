package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;

/**
 * Hunters choose for themselves whether to go alone or with others, five at most. A team is only a shared number that each
 * member carries; whoever of them stands near the one who does a deed of a quest gets it too.
 */
final class HunterTeam extends CommandBase {
    static final int MOST = 5;
    private static final double NEAR_SQ = 64 * 64;
    private static final long INVITE_LASTS = 60_000L;
    private static final String TAG = "NecroCraftTeam";

    private static final class Invite {
        UUID from;
        long until;
    }

    private static final Map<UUID, Invite> INVITES = new HashMap<>();

    private static NBTTagCompound saved(EntityPlayer player) {
        NBTTagCompound data = player.getEntityData();
        NBTTagCompound saved = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG, saved);
        return saved;
    }

    private static String team(EntityPlayer player) { return saved(player).getString(TAG); }

    static boolean together(EntityPlayer one, EntityPlayer other) {
        String team = team(one);
        return one != other && !team.isEmpty() && team.equals(team(other));
    }

    /** Everyone of the player's team who is on the server, without the player. */
    static List<EntityPlayerMP> mates(EntityPlayerMP player) {
        List<EntityPlayerMP> mates = new ArrayList<>();
        if (player.getServer() == null || team(player).isEmpty()) return mates;
        for (EntityPlayerMP other : player.getServer().getPlayerList().getPlayers()) if (together(player, other)) mates.add(other);
        return mates;
    }

    static List<EntityPlayerMP> nearMates(EntityPlayerMP player) {
        List<EntityPlayerMP> near = mates(player);
        near.removeIf(other -> other.world != player.world || !other.isEntityAlive() || other.isSpectator()
                || other.getDistanceSq(player) > NEAR_SQ);
        return near;
    }

    private static void tell(EntityPlayerMP player, String key, Object... values) {
        player.sendMessage(new TextComponentTranslation("necrocraft.team." + key, values));
    }

    private static TextComponentTranslation button(String key, String command, TextFormatting color) {
        TextComponentTranslation text = new TextComponentTranslation("necrocraft.team." + key);
        text.getStyle().setColor(color).setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return text;
    }

    static void invite(EntityPlayerMP from, EntityPlayerMP to) {
        if (from == to) { tell(from, "self"); return; }
        if (together(from, to)) { tell(from, "already", to.getName()); return; }
        if (mates(from).size() + 1 >= MOST) { tell(from, "full", MOST); return; }
        Invite invite = new Invite();
        invite.from = from.getUniqueID();
        invite.until = System.currentTimeMillis() + INVITE_LASTS;
        INVITES.put(to.getUniqueID(), invite);
        tell(from, "sent", to.getName());
        tell(to, "invited", from.getName());
        to.sendMessage(button("accept", "/necro_team accept", TextFormatting.GREEN).appendSibling(new TextComponentString("   "))
                .appendSibling(button("decline", "/necro_team decline", TextFormatting.RED)));
    }

    static void accept(EntityPlayerMP player) {
        Invite invite = INVITES.remove(player.getUniqueID());
        EntityPlayerMP from = invite == null || invite.until < System.currentTimeMillis() ? null
                : player.getServer().getPlayerList().getPlayerByUUID(invite.from);
        if (from == null) { tell(player, "no_invite"); return; }
        if (mates(from).size() + 1 >= MOST) { tell(player, "full", MOST); return; }
        if (team(from).isEmpty()) saved(from).setString(TAG, UUID.randomUUID().toString());
        saved(player).setString(TAG, team(from));
        for (EntityPlayerMP mate : mates(player)) tell(mate, "joined", player.getName());
        tell(player, "you_joined", from.getName());
    }

    static void leave(EntityPlayerMP player) {
        if (team(player).isEmpty()) { tell(player, "alone"); return; }
        for (EntityPlayerMP mate : mates(player)) tell(mate, "left", player.getName());
        saved(player).removeTag(TAG);
        tell(player, "you_left");
    }

    static void list(EntityPlayerMP player) {
        List<EntityPlayerMP> mates = mates(player);
        if (mates.isEmpty()) { tell(player, "alone"); return; }
        StringBuilder names = new StringBuilder();
        for (EntityPlayerMP mate : mates) names.append(names.length() == 0 ? "" : ", ").append(mate.getName());
        tell(player, "list", names.toString());
    }

    @Override public String getName() { return "necro_team"; }

    @Override public String getUsage(ICommandSender sender) { return "/necro_team <invite name | accept | decline | leave | list>"; }

    @Override public int getRequiredPermissionLevel() { return 0; }

    @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        String action = args.length == 0 ? "list" : args[0];
        if (action.equals("invite") && args.length > 1) invite(player, getPlayer(server, sender, args[1]));
        else if (action.equals("accept")) accept(player);
        else if (action.equals("decline")) {
            INVITES.remove(player.getUniqueID());
            tell(player, "declined");
        } else if (action.equals("leave")) leave(player);
        else list(player);
    }
}
