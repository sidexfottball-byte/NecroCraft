package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The people of the Copper Mug live: they take a seat, drink, talk among themselves and with the guest.
 * Residents are the tavern's mercenaries; the host is left to {@link NaturalTavern} and the raids.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class TavernLife {
    private static final int CHATS = 12, TIPS = 5;

    private TavernLife() {}

    static boolean resident(Entity e) {
        return e instanceof EntityMercenary && e.getEntityData().getBoolean("TavernResident") && !e.getEntityData().getBoolean("TavernHost");
    }

    /** True while the resident is walking to a seat or sitting, so that it is not sent strolling. */
    static boolean busy(EntityMercenary m) {
        return m.isRiding() || m.getEntityData().getInteger("TLState") != 0;
    }

    /** Called every ten ticks for each resident. */
    static void live(EntityMercenary m) {
        World w = m.world;
        NBTTagCompound d = m.getEntityData();
        long now = w.getTotalWorldTime();
        if (d.getBoolean("TavernBard")) bard(m, now);
        if (m.isRiding()) {
            Entity mount = m.getRidingEntity();
            if (!(mount instanceof EntityTavernSeat)) return;
            if (now >= d.getLong("TLUntil") || !mount.isEntityAlive()) {
                m.dismountRidingEntity();
                d.setInteger("TLState", 0);
                d.setLong("TLNext", now + 200 + m.getRNG().nextInt(400));
                return;
            }
            if (m.getRNG().nextInt(4) == 0) drink(m);
            if (m.getRNG().nextInt(18) == 0) chatter(m);
            return;
        }
        if (d.getInteger("TLState") == 1) {
            BlockPos seat = BlockPos.fromLong(d.getLong("TLSeat"));
            if (now > d.getLong("TLUntil") || !TavernFurniture.isSeat(w.getBlockState(seat).getBlock()) || taken(w, seat)) {
                d.setInteger("TLState", 0);
                return;
            }
            if (m.getDistanceSq(seat.getX() + .5, seat.getY(), seat.getZ() + .5) < 3.2) {
                sitDown(m, seat);
                return;
            }
            if (m.getNavigator().noPath() && !m.getNavigator().tryMoveToXYZ(seat.getX() + .5, seat.getY(), seat.getZ() + .5, .62)) d.setInteger("TLState", 0);
            return;
        }
        if (now < d.getLong("TLNext")) return;
        d.setLong("TLNext", now + 100 + m.getRNG().nextInt(300));
        if (m.getRNG().nextInt(3) == 0) {
            BlockPos seat = findSeat(m);
            if (seat != null && m.getNavigator().tryMoveToXYZ(seat.getX() + .5, seat.getY(), seat.getZ() + .5, .62)) {
                d.setInteger("TLState", 1);
                d.setLong("TLSeat", seat.toLong());
                d.setLong("TLUntil", now + 500);
            }
        } else if (m.getRNG().nextInt(3) == 0) chatter(m);
    }

    /** A pentatonic tune in semitones over F sharp; -1 is a rest. Two bars of eight and a long breath after them. */
    private static final int[] TUNE = {12, 14, 16, 19, 16, 14, 12, -1, 14, 16, 19, 21, 19, 16, 14, -1, 16, 19, 21, 24, 21, 19, 16, -1, 19, 16, 14, 12, 14, 16, 12, -1};

    /** The tavern's bard plays the lute for whoever is within hearing, then rests. Called every ten ticks. */
    private static void bard(EntityMercenary m, long now) {
        if (m.world.getEntitiesWithinAABB(EntityPlayer.class, m.getEntityBoundingBox().grow(18, 6, 18)).isEmpty()) return;
        long beat = now / 10;
        boolean feast = TavernFestival.on(m.world);
        int phase = (int) (beat % (feast ? TUNE.length : 56));
        if (phase >= TUNE.length) return;
        int note = TUNE[phase];
        if (note < 0) return;
        float pitch = (float) Math.pow(2, (note - 12) / 12.0 - 1);
        m.world.playSound(null, m.getPosition(), SoundEvents.BLOCK_NOTE_GUITAR, SoundCategory.RECORDS, 1.4F, pitch);
        if (phase % 4 == 0) m.swingArm(EnumHand.MAIN_HAND);
        // the regulars clap in time and turn to the bard; at the feast they leap as well
        for (EntityMercenary r : m.world.getEntitiesWithinAABB(EntityMercenary.class, m.getEntityBoundingBox().grow(12, 3, 12))) {
            if (r == m || !resident(r) || r.isRiding()) continue;
            r.getLookHelper().setLookPositionWithEntity(m, 30, 30);
            if (phase % 4 == 2) r.swingArm(EnumHand.MAIN_HAND);
            if (feast && phase % 8 == 3 && r.onGround) { r.motionY = .32; r.isAirBorne = true; }
        }
        if (m.world instanceof net.minecraft.world.WorldServer)
            ((net.minecraft.world.WorldServer) m.world).spawnParticle(net.minecraft.util.EnumParticleTypes.NOTE, m.posX, m.posY + 2.2, m.posZ, 1, .3, 0, .3, note / 24.0);
    }

    private static boolean taken(World w, BlockPos seat) {
        return !w.getEntitiesWithinAABB(EntityTavernSeat.class, new AxisAlignedBB(seat)).isEmpty();
    }

    private static BlockPos findSeat(EntityMercenary m) {
        World w = m.world;
        BlockPos at = m.getPosition();
        List<BlockPos> seats = new ArrayList<BlockPos>();
        for (BlockPos p : BlockPos.getAllInBox(at.add(-9, -2, -9), at.add(9, 2, 9))) {
            if (!TavernFurniture.isSeat(w.getBlockState(p).getBlock()) || taken(w, p) || claimed(w, p, m)) continue;
            seats.add(p.toImmutable());
            if (seats.size() >= 24) break;
        }
        return seats.isEmpty() ? null : seats.get(m.getRNG().nextInt(seats.size()));
    }

    /** Another resident already on its way to this seat. */
    private static boolean claimed(World w, BlockPos p, EntityMercenary me) {
        for (EntityMercenary other : w.getEntitiesWithinAABB(EntityMercenary.class, new AxisAlignedBB(p).grow(14, 4, 14)))
            if (other != me && other.getEntityData().getInteger("TLState") == 1 && other.getEntityData().getLong("TLSeat") == p.toLong()) return true;
        return false;
    }

    private static void sitDown(EntityMercenary m, BlockPos seat) {
        Block block = m.world.getBlockState(seat).getBlock();
        getNavigatorStop(m);
        EntityTavernSeat s = new EntityTavernSeat(m.world, seat, seat.getX() + .5, seat.getY() + TavernFurniture.seatHeight(block) - .1, seat.getZ() + .5);
        m.world.spawnEntity(s);
        m.startRiding(s, true);
        NBTTagCompound d = m.getEntityData();
        d.setInteger("TLState", 2);
        d.setLong("TLUntil", m.world.getTotalWorldTime() + 700 + m.getRNG().nextInt(1500));
    }

    private static void getNavigatorStop(EntityMercenary m) { m.getNavigator().clearPath(); }

    private static void drink(EntityMercenary m) {
        m.swingArm(EnumHand.MAIN_HAND);
        m.world.playSound(null, m.getPosition(), SoundEvents.ENTITY_GENERIC_DRINK, SoundCategory.NEUTRAL, .5F, .9F + m.getRNG().nextFloat() * .2F);
    }

    /** A line of talk, heard by whoever is within earshot. Nobody near, nothing said. */
    static void chatter(EntityMercenary m) {
        long now = m.world.getTotalWorldTime();
        if (now < m.getEntityData().getLong("TLChat")) return;
        List<EntityPlayer> near = m.world.getEntitiesWithinAABB(EntityPlayer.class, m.getEntityBoundingBox().grow(12, 4, 12));
        if (near.isEmpty()) return;
        m.getEntityData().setLong("TLChat", now + 500 + m.getRNG().nextInt(500));
        ITextComponent line = new TextComponentString("<" + m.getCustomNameTag() + "> ");
        line.appendSibling(new TextComponentTranslation("necrocraft.tavern.chat." + m.getRNG().nextInt(CHATS)));
        line.setStyle(new Style().setColor(TextFormatting.GRAY));
        for (EntityPlayer p : near) p.sendMessage(line);
    }

    @SubscribeEvent
    public static void talk(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != EnumHand.MAIN_HAND || !(e.getEntityPlayer() instanceof EntityPlayerMP) || !resident(e.getTarget())) return;
        e.setCancellationResult(EnumActionResult.SUCCESS);
        e.setCanceled(true);
        EntityPlayerMP p = (EntityPlayerMP) e.getEntityPlayer();
        EntityMercenary m = (EntityMercenary) e.getTarget();
        int id = m.getEntityId();
        p.sendMessage(new TextComponentString("<" + m.getCustomNameTag() + ">").setStyle(new Style().setColor(TextFormatting.GOLD).setBold(true)));
        if (TavernRep.rank(p) > 0) p.sendMessage(new TextComponentTranslation("necrocraft.rep.hello." + TavernRep.rank(p), p.getName()).setStyle(new Style().setColor(TextFormatting.AQUA)));
        ITextComponent menu = option("necrocraft.tavern.talk.chat", "/necro_talk " + id + " talk", TextFormatting.AQUA);
        menu.appendText("  ");
        menu.appendSibling(option("necrocraft.tavern.talk.treat", "/necro_talk " + id + " treat", TextFormatting.GREEN));
        menu.appendText("  ");
        menu.appendSibling(option("necrocraft.tavern.talk.work", "/necro_talk " + id + " work", TextFormatting.YELLOW));
        menu.appendText("  ");
        menu.appendSibling(option("necrocraft.tavern.talk.hire", "/necro_talk " + id + " hire", TextFormatting.LIGHT_PURPLE));
        p.sendMessage(menu);
    }

    private static ITextComponent option(String key, String command, TextFormatting color) {
        return new TextComponentTranslation(key).setStyle(new Style().setColor(color).setBold(true).setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    /** The command behind the dialogue buttons. */
    static final class TalkCommand extends CommandBase {
        @Override public String getName() { return "necro_talk"; }

        @Override public String getUsage(ICommandSender sender) { return "/necro_talk <id> talk|treat|work|hire"; }

        @Override public int getRequiredPermissionLevel() { return 0; }

        @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

        @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
            EntityPlayerMP player = getCommandSenderAsPlayer(sender);
            if (args.length != 2) throw new CommandException("commands.generic.usage", getUsage(sender));
            Entity e = player.world.getEntityByID(parseInt(args[0]));
            if (!resident(e) || player.getDistanceSq(e) > 64) throw new CommandException("necrocraft.tavern.talk.far");
            EntityMercenary m = (EntityMercenary) e;
            String name = m.getCustomNameTag();
            switch (args[1]) {
                case "talk": say(player, name, new TextComponentTranslation("necrocraft.tavern.rumor." + player.getRNG().nextInt(8))); break;
                case "hire": {
                    int result = MercenaryCompany.hireResident(player, m, TavernRep.hireCost(player));
                    say(player, name, new TextComponentTranslation(result == 0 ? "necrocraft.tavern.hire.done" : result == 1 ? "necrocraft.tavern.hire.have"
                            : result == 2 ? "necrocraft.tavern.hire.pending" : "necrocraft.tavern.hire.poor", TavernRep.hireCost(player)));
                    break;
                }
                case "work":
                    say(player, name, new TextComponentTranslation(TavernRaid.underRaid(m.world, m) ? "necrocraft.tavern.talk.raid" : "necrocraft.tavern.talk.board"));
                    break;
                case "treat": {
                    boolean free = TavernFestival.on(player.world);
                    int slot = -1;
                    for (int i = 0; i < player.inventory.mainInventory.size() && !free; i++)
                        if (player.inventory.mainInventory.get(i).getItem() == Items.EMERALD) { slot = i; break; }
                    if (slot < 0 && !free) { say(player, name, new TextComponentTranslation("necrocraft.tavern.talk.poor")); break; }
                    if (!free) player.inventory.mainInventory.get(slot).shrink(1);
                    drink(m);
                    m.getLookHelper().setLookPositionWithEntity(player, 30, 30);
                    player.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, free ? 900 : 300, 0));
                    int treats = m.getEntityData().getInteger("TLTreats") + 1;
                    m.getEntityData().setInteger("TLTreats", treats);
                    say(player, name, new TextComponentTranslation("necrocraft.tavern.talk.thanks"));
                    if (treats % 3 == 0) say(player, name, new TextComponentTranslation("necrocraft.tavern.tip." + (treats / 3 - 1) % TIPS));
                    break;
                }
                default: throw new CommandException("commands.generic.usage", getUsage(sender));
            }
        }

        private static void say(EntityPlayerMP player, String name, ITextComponent text) {
            ITextComponent line = new TextComponentString("<" + name + "> ");
            line.appendSibling(text);
            player.sendMessage(line);
        }
    }

}
