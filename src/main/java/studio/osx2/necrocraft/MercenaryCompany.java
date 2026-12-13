package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Squads of hunters for hire: they wait at gates, join for a share, fight beside their leader, and some of them betray
 * it. The squad is written in the leader's record; the bodies are made again wherever the leader goes.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class MercenaryCompany {
    /** How the traitors among a squad mean to do it. */
    static final int ABANDON = 0, AMBUSH = 1, LOOT = 2;
    static final String[] WAYS = {"abandon", "ambush", "loot"};
    private static final String BOOK = "Mercs", ASKED = "MercAskedGate";
    private static final String[] NAMES = {"Aron", "Bren", "Kaid", "Lorne", "Mira", "Nyx", "Orin", "Petra", "Rhea", "Silas", "Tov", "Vera"};

    private MercenaryCompany() {}

    // ------------------------------------------------------------------------------------------------ the record

    @Nullable
    private static NBTTagCompound record(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        return progress == null || !progress.system.hasKey(BOOK) ? null : progress.system.getCompoundTag(BOOK);
    }

    private static void forget(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null) progress.system.removeTag(BOOK);
    }

    private static List<EntityMercenary> bodies(World world, UUID leader) {
        List<EntityMercenary> all = new ArrayList<>();
        for (Entity entity : world.loadedEntityList)
            if (entity instanceof EntityMercenary && !entity.isDead && ((EntityMercenary) entity).isEntityAlive()
                    && Servants.ownerOf((EntityMercenary) entity) == null && leader.equals(((EntityMercenary) entity).leader()))
                all.add((EntityMercenary) entity);
        return all;
    }

    /** Whether this hired hand has treason in mind. */
    static boolean plots(EntityMercenary hunter) {
        if (hunter.leader() == null || hunter.slot() < 0) return false;
        EntityPlayerMP leader = (EntityPlayerMP) hunter.world.getPlayerEntityByUUID(hunter.leader());
        NBTTagCompound squad = leader == null ? null : record(leader);
        return squad != null && (squad.getInteger("Traitors") & 1 << hunter.slot()) != 0;
    }

    // ------------------------------------------------------------------------------------------------ meeting at a gate

    @SubscribeEvent
    public static void player(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.ticksExisted % 10 != 0 || !player.isEntityAlive() || player.isSpectator()) return;
        NBTTagCompound squad = record(player);
        if (squad != null) lead(player, squad);
        else if (player.dimension == 0 && player.ticksExisted % 40 == 0) offer(player);
    }

    /** A squad does not wait for a fallen leader, and traitors do not lie in wait for the one who comes back. */
    @SubscribeEvent
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP && record((EntityPlayerMP) event.getEntityLiving()) != null)
            dismiss((EntityPlayerMP) event.getEntityLiving());
    }

    /** Now and then a squad is standing by a gate the player comes up to. */
    private static void offer(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || player.isCreative()) return;
        for (EntityGate tear : player.world.getEntitiesWithinAABB(EntityGate.class, player.getEntityBoundingBox().grow(20, 8, 20))) {
            if (tear.exit() || tear.penalty() || progress.system.getInteger(ASKED) == tear.gateId + 1) continue;
            GateData.Gate gate = GateData.get(player.getServer().getWorld(0)).gates.get(tear.gateId);
            if (gate == null || gate.cleared || gate.private_() || gate.marshal) continue;
            progress.system.setInteger(ASKED, tear.gateId + 1);
            if (player.getRNG().nextInt(100) < 45) gather(player, tear.getPosition(), gate.rank);
        }
    }

    /** Three to five hunters of different trades, standing beside {@code at}. */
    static void gather(EntityPlayerMP player, BlockPos at, int rank) {
        List<Integer> kinds = new ArrayList<>();
        for (int i = 0; i < 4; i++) kinds.add(i);
        Collections.shuffle(kinds, player.getRNG());
        int count = 3 + player.getRNG().nextInt(3);
        if (count > 4) kinds.add(player.getRNG().nextInt(4));
        UUID squad = UUID.randomUUID();
        EntityMercenary first = null;
        for (int i = 0; i < count; i++) {
            EntityMercenary hunter = EntityMercenary.create(player.world, kinds.get(i));
            double angle = Math.PI * 2 * i / count;
            double x = at.getX() + .5 + Math.cos(angle) * 3, z = at.getZ() + .5 + Math.sin(angle) * 3;
            int y = at.getY() + 2;
            while (y > at.getY() - 4 && !player.world.getBlockState(new BlockPos(x, y - 1, z)).getMaterial().blocksMovement()) y--;
            hunter.setLocationAndAngles(x, y, z, SpiderAim.yaw(x, z, player.getPositionVector()), 0);
            hunter.renderYawOffset = hunter.rotationYawHead = hunter.rotationYaw;
            hunter.rank(rank);
            hunter.waitAt(squad, player.getUniqueID(), i);
            hunter.setCustomNameTag(NAMES[player.getRNG().nextInt(NAMES.length)]);
            hunter.getEntityData().setInteger("MercRank", rank);
            if (player.world.spawnEntity(hunter) && first == null) first = hunter;
        }
        if (first != null) talk(player, first);
    }

    static void talk(EntityPlayerMP player, EntityMercenary hunter) {
        say(player, hunter, "necrocraft.merc.offer");
        TextComponentString line = new TextComponentString("  ");
        line.appendSibling(button("necrocraft.merc.accept", "/necro_merc accept", TextFormatting.GREEN));
        line.appendText("   ");
        line.appendSibling(button("necrocraft.merc.refuse", "/necro_merc refuse", TextFormatting.RED));
        player.sendMessage(line);
    }

    private static TextComponentTranslation button(String key, String command, TextFormatting colour) {
        TextComponentTranslation text = new TextComponentTranslation(key);
        text.getStyle().setColor(colour).setBold(true).setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return text;
    }

    private static void say(EntityPlayerMP player, EntityMercenary hunter, String key) {
        TextComponentString line = new TextComponentString("<" + hunter.getName() + " · ");
        line.appendSibling(new TextComponentTranslation("entity." + hunter.kind().id() + ".name"));
        line.appendText("> ");
        line.getStyle().setColor(TextFormatting.AQUA);
        TextComponentTranslation words = new TextComponentTranslation(key);
        words.getStyle().setColor(TextFormatting.WHITE);
        player.sendMessage(line.appendSibling(words));
    }

    private static List<EntityMercenary> waiting(EntityPlayerMP player) {
        List<EntityMercenary> all = new ArrayList<>();
        for (EntityMercenary hunter : player.world.getEntitiesWithinAABB(EntityMercenary.class, player.getEntityBoundingBox().grow(24, 8, 24)))
            if (hunter.isEntityAlive() && hunter.state() == EntityMercenary.WAITING && hunter.squad() != null
                    && player.getUniqueID().equals(hunter.leader())) all.add(hunter);
        return all;
    }

    private static void refuse(EntityPlayerMP player) {
        List<EntityMercenary> all = waiting(player);
        if (all.isEmpty()) return;
        say(player, all.get(0), "necrocraft.merc.refused");
        for (EntityMercenary hunter : all) hunter.setDead();
    }

    private static void accept(EntityPlayerMP player) {
        List<EntityMercenary> all = waiting(player);
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (all.isEmpty() || progress == null || record(player) != null) return;
        int rank = all.get(0).getEntityData().getInteger("MercRank");
        NBTTagCompound squad = new NBTTagCompound();
        NBTTagList members = new NBTTagList();
        for (int slot = 0; slot < all.size(); slot++) {
            EntityMercenary hunter = all.get(slot);
            NBTTagCompound one = new NBTTagCompound();
            one.setInteger("Kind", hunter.kind().ordinal());
            one.setString("Name", hunter.getName());
            one.setFloat("Health", hunter.getMaxHealth());
            members.appendTag(one);
            hunter.serve(player.getUniqueID(), slot);
        }
        squad.setTag("Members", members);
        squad.setInteger("Rank", rank);
        // Richer gates and a weak leader tempt them; a great army of shadows puts them off.
        int chance = 30 + rank * 6 + (player.getHealth() < player.getMaxHealth() * .6F ? 20 : 0) - shadows(player) * 6;
        int traitors = 0;
        if (player.getRNG().nextInt(100) < Math.max(5, chance)) {
            int count = 1 + player.getRNG().nextInt(Math.max(1, all.size() - 2));
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < all.size(); i++) slots.add(i);
            Collections.shuffle(slots, player.getRNG());
            for (int i = 0; i < count; i++) traitors |= 1 << slots.get(i);
        }
        squad.setInteger("Traitors", traitors);
        squad.setInteger("Way", player.getRNG().nextInt(3));
        squad.setInteger("Gate", progress.system.getInteger(ASKED) - 1);
        progress.system.setTag(BOOK, squad);
        say(player, all.get(0), "necrocraft.merc.joined");
    }

    private static int shadows(EntityPlayerMP player) {
        int count = 0;
        for (Entity entity : player.world.loadedEntityList)
            if (entity instanceof net.minecraft.entity.EntityLiving && entity.isEntityAlive()
                    && player.getUniqueID().equals(Servants.ownerOf((net.minecraft.entity.EntityLiving) entity))) count++;
        return count;
    }

    // ------------------------------------------------------------------------------------------------ on the road

    private static void lead(EntityPlayerMP player, NBTTagCompound squad) {
        NBTTagList members = squad.getTagList("Members", 10);
        int left = 0;
        for (int i = 0; i < members.tagCount(); i++) if (!members.getCompoundTagAt(i).getBoolean("Gone")) left++;
        if (left == 0) {
            forget(player);
            return;
        }
        boolean inside = player.dimension == GateSystem.ID;
        GateData data = GateData.get(player.getServer().getWorld(0));
        GateData.Gate gate = data.gates.get(inside ? GateRules.instanceAt(player.posX) : squad.getInteger("Gate"));
        if (squad.getBoolean("Entered") && !inside) {
            // out again, or thrown out: the contract is over
            dismiss(player);
            return;
        }
        if (inside && !squad.getBoolean("Entered")) {
            squad.setBoolean("Entered", true);
            squad.setInteger("Gate", GateRules.instanceAt(player.posX));
        }
        if (!inside && squad.getInteger("Gate") >= 0 && gate == null) {
            dismiss(player);
            return;
        }
        remake(player, squad, members);
        List<EntityMercenary> here = bodies(player.world, player.getUniqueID());
        if (inside && gate != null) plot(player, squad, gate, here);
        chatter(player, squad, here);
    }

    /** Bodies that are not where the leader is are made again beside it. */
    private static void remake(EntityPlayerMP player, NBTTagCompound squad, NBTTagList members) {
        List<EntityMercenary> here = bodies(player.world, player.getUniqueID());
        for (int slot = 0; slot < members.tagCount(); slot++) {
            NBTTagCompound one = members.getCompoundTagAt(slot);
            if (one.getBoolean("Gone")) continue;
            boolean found = false;
            for (EntityMercenary hunter : here) found |= hunter.slot() == slot;
            if (found) continue;
            EntityMercenary hunter = EntityMercenary.create(player.world, one.getInteger("Kind"));
            hunter.rank(squad.getInteger("Rank"));
            hunter.setCustomNameTag(one.getString("Name"));
            hunter.setHealth(Math.max(1, one.getFloat("Health")));
            hunter.setLocationAndAngles(player.posX + (slot - 2) * .8, player.posY + .1, player.posZ - 1.2, player.rotationYaw, 0);
            hunter.serve(player.getUniqueID(), slot);
            if (squad.getBoolean("Turned") && (squad.getInteger("Traitors") & 1 << slot) != 0) hunter.turnTraitor(player);
            player.world.spawnEntity(hunter);
        }
        for (EntityMercenary hunter : here) {
            NBTTagCompound one = members.getCompoundTagAt(hunter.slot());
            one.setFloat("Health", hunter.getHealth());
        }
    }

    /** The traitors wait for their moment. */
    private static void plot(EntityPlayerMP player, NBTTagCompound squad, GateData.Gate gate, List<EntityMercenary> here) {
        int traitors = squad.getInteger("Traitors");
        if (traitors == 0 || squad.getBoolean("Turned")) {
            if (gate.cleared && !squad.getBoolean("Paid")) pay(player, squad, gate, here);
            return;
        }
        List<EntityMercenary> false_ = new ArrayList<>(), loyal = new ArrayList<>();
        for (EntityMercenary hunter : here) ((traitors & 1 << hunter.slot()) != 0 ? false_ : loyal).add(hunter);
        if (false_.isEmpty()) {
            if (gate.cleared && !squad.getBoolean("Paid")) pay(player, squad, gate, here);
            return;
        }
        int[][] rooms = gate.rooms();
        int[] last = rooms[rooms.length - 1];
        // nobody dares it against a large army of shadows
        if (shadows(player) >= 4) return;
        switch (squad.getInteger("Way")) {
            case ABANDON:
                if (!gate.cleared && gate.stage == rooms.length - 1 && gate.spawned && player.posZ > last[0] + 3) {
                    say(player, false_.get(0), "necrocraft.merc.abandon");
                    seal(player.world, gate.id, last[0] - 1);
                    for (EntityMercenary hunter : false_) gone(squad, hunter);
                    squad.setInteger("Traitors", 0);
                }
                break;
            case AMBUSH:
                if (gate.cleared) {
                    int wait = squad.getInteger("Wait") + 1;
                    squad.setInteger("Wait", wait);
                    // at once on a wounded leader, after a few breaths on a fresh one
                    if (player.getHealth() < player.getMaxHealth() * .6F || wait > 10) {
                        squad.setBoolean("Turned", true);
                        say(player, false_.get(0), "necrocraft.merc.ambush");
                        player.world.playSound(null, player.getPosition(), SoundEvents.ITEM_ARMOR_EQUIP_IRON, SoundCategory.HOSTILE, 1F, .7F);
                        for (EntityMercenary hunter : false_) hunter.turnTraitor(player);
                    }
                }
                break;
            default:
                if (gate.cleared) {
                    int[] room = rooms[rooms.length - 1];
                    NBTTagList loot = empty(player.world, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, (room[0] + room[1]) / 2), 5);
                    BlockPos way = GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, 2);
                    squad.setBoolean("Turned", true);
                    say(player, false_.get(0), "necrocraft.merc.loot");
                    false_.get(0).rob(loot, way);
                    for (int i = 1; i < false_.size(); i++) false_.get(i).rob(new NBTTagList(), way);
                    for (EntityMercenary hunter : false_) gone(squad, hunter);
                }
        }
    }

    /** The loyal take their share out of the chest, a stack each, and leave at least half. */
    private static void pay(EntityPlayerMP player, NBTTagCompound squad, GateData.Gate gate, List<EntityMercenary> here) {
        squad.setBoolean("Paid", true);
        int[][] rooms = gate.rooms();
        int[] room = rooms[rooms.length - 1];
        List<EntityMercenary> loyal = new ArrayList<>();
        for (EntityMercenary hunter : here) if (hunter.state() == EntityMercenary.HIRED) loyal.add(hunter);
        if (loyal.isEmpty()) return;
        empty(player.world, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, (room[0] + room[1]) / 2), loyal.size());
        say(player, loyal.get(0), "necrocraft.merc.share");
    }

    /** Takes up to {@code most} stacks, never more than half of them, out of the chest at {@code pos}. */
    private static NBTTagList empty(World world, BlockPos pos, int most) {
        NBTTagList taken = new NBTTagList();
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof IInventory)) return taken;
        IInventory chest = (IInventory) tile;
        List<Integer> full = new ArrayList<>();
        for (int i = 0; i < chest.getSizeInventory(); i++) if (!chest.getStackInSlot(i).isEmpty()) full.add(i);
        Collections.shuffle(full, world.rand);
        for (int i = 0; i < Math.min(most, full.size() / 2); i++) {
            ItemStack stack = chest.removeStackFromSlot(full.get(i));
            taken.appendTag(stack.writeToNBT(new NBTTagCompound()));
        }
        chest.markDirty();
        return taken;
    }

    /** Bars the way back out of the last hall. */
    private static void seal(World world, int id, int z) {
        for (int x = -3; x <= 3; x++)
            for (int y = GateRules.FLOOR + 1; y <= GateRules.FLOOR + 6; y++) {
                BlockPos at = GateDungeon.at(id, x, y, z);
                if (world.isAirBlock(at)) world.setBlockState(at, net.minecraft.init.Blocks.IRON_BARS.getDefaultState(), 3);
            }
        world.playSound(null, GateDungeon.at(id, 0, GateRules.FLOOR + 2, z), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1F, .6F);
    }

    /** Small signs: what one with treason in mind lets slip, among the ordinary talk of the rest. */
    private static void chatter(EntityPlayerMP player, NBTTagCompound squad, List<EntityMercenary> here) {
        int wait = squad.getInteger("Talk") - 10;
        if (wait > 0 || squad.getBoolean("Turned") || here.isEmpty()) {
            squad.setInteger("Talk", Math.max(0, wait));
            return;
        }
        squad.setInteger("Talk", 500 + player.getRNG().nextInt(600));
        EntityMercenary one = here.get(player.getRNG().nextInt(here.size()));
        boolean sly = (squad.getInteger("Traitors") & 1 << one.slot()) != 0 && player.getRNG().nextInt(3) != 0;
        say(player, one, (sly ? "necrocraft.merc.sly" : "necrocraft.merc.talk") + player.getRNG().nextInt(4));
    }

    private static void gone(NBTTagCompound squad, EntityMercenary hunter) {
        squad.getTagList("Members", 10).getCompoundTagAt(hunter.slot()).setBoolean("Gone", true);
        if (hunter.state() == EntityMercenary.HIRED) hunter.setDead();
    }

    private static void dismiss(EntityPlayerMP player) {
        for (net.minecraft.world.WorldServer world : player.getServer().worlds)
            for (EntityMercenary hunter : bodies(world, player.getUniqueID())) hunter.setDead();
        forget(player);
    }

    /** The leader's own blows: a suspicion tried. A traitor shows itself; an honest hand walks off at the third. */
    static void struck(EntityMercenary hunter, EntityPlayerMP leader, int times) {
        NBTTagCompound squad = record(leader);
        if (squad == null) return;
        int traitors = squad.getInteger("Traitors");
        if ((traitors & 1 << hunter.slot()) != 0 && times >= 2) {
            squad.setBoolean("Turned", true);
            say(leader, hunter, "necrocraft.merc.caught");
            for (EntityMercenary other : bodies(leader.world, leader.getUniqueID()))
                if ((traitors & 1 << other.slot()) != 0) other.turnTraitor(leader);
        } else if (times >= 3 && (traitors & 1 << hunter.slot()) == 0) {
            say(leader, hunter, "necrocraft.merc.quit");
            gone(squad, hunter);
        } else say(leader, hunter, "necrocraft.merc.hey");
    }

    static void fell(EntityMercenary hunter) {
        if (hunter.leader() == null || hunter.slot() < 0 || Servants.ownerOf(hunter) != null) return;
        EntityPlayerMP leader = (EntityPlayerMP) hunter.world.getPlayerEntityByUUID(hunter.leader());
        NBTTagCompound squad = leader == null ? null : record(leader);
        if (squad != null) squad.getTagList("Members", 10).getCompoundTagAt(hunter.slot()).setBoolean("Gone", true);
    }

    static void escaped(EntityMercenary hunter) {
        if (hunter.leader() == null) return;
        EntityPlayerMP leader = (EntityPlayerMP) hunter.world.getPlayerEntityByUUID(hunter.leader());
        if (leader != null) leader.sendStatusMessage(new TextComponentTranslation("necrocraft.merc.escaped", hunter.getName()), false);
    }

    // ------------------------------------------------------------------------------------------------ the command

    static final class Command extends CommandBase {
        @Override public String getName() { return "necro_merc"; }

        @Override public String getUsage(ICommandSender sender) { return "/necro_merc accept|refuse|squad|betray <abandon|ambush|loot>"; }

        @Override public int getRequiredPermissionLevel() { return 0; }

        @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

        @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
            EntityPlayerMP player = getCommandSenderAsPlayer(sender);
            if (args.length == 0) throw new WrongUsageException(getUsage(sender));
            if (args[0].equals("accept")) accept(player);
            else if (args[0].equals("refuse")) refuse(player);
            else if (!sender.canUseCommand(2, "necro_merc")) throw new CommandException("commands.generic.permission");
            else if (args[0].equals("squad")) {
                // for trying things out: a squad right here, whether or not there is a gate
                dismiss(player);
                EnumFacing ahead = player.getHorizontalFacing();
                BestiaryProgress progress = BestiaryProgress.get(player);
                if (progress != null) progress.system.setInteger(ASKED, 0);
                gather(player, player.getPosition().offset(ahead, 5), 1);
            } else if (args[0].equals("betray") && args.length > 1) {
                NBTTagCompound squad = record(player);
                int way = java.util.Arrays.asList(WAYS).indexOf(args[1]);
                if (squad == null || way < 0) throw new WrongUsageException(getUsage(sender));
                squad.setInteger("Way", way);
                squad.setInteger("Traitors", 3);
                if (way == AMBUSH && player.dimension != GateSystem.ID) {
                    squad.setBoolean("Turned", true);
                    for (EntityMercenary hunter : bodies(player.world, player.getUniqueID()))
                        if (hunter.slot() < 2) hunter.turnTraitor(player);
                }
            } else throw new WrongUsageException(getUsage(sender));
        }

        @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
            if (args.length == 1) return getListOfStringsMatchingLastWord(args, "accept", "refuse", "squad", "betray");
            return args.length == 2 ? getListOfStringsMatchingLastWord(args, WAYS) : Collections.<String>emptyList();
        }
    }
}
