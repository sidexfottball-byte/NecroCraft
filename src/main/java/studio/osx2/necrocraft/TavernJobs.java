package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The notice board of the Copper Mug. Every real day of the world it offers three jobs, the same for everyone who reads
 * that board: to cut down some monsters or to bring some goods. One job at a time, kept in the player's own data.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class TavernJobs {
    private static final String KEY = "NecroTavernJob";
    private static final String[] HUNT = {"zombie", "skeleton", "spider", "creeper", "witch", "slime", "enderman", "goblin", "queen"};
    private static final Class<?>[] HUNT_CLASSES = {EntityZombie.class, EntitySkeleton.class, EntitySpider.class, EntityCreeper.class,
            EntityWitch.class, EntitySlime.class, EntityEnderman.class, EntityGoblin.class, EntitySpiderQueen.class};
    private static final Item[] GOODS = {Items.BONE, Items.STRING, Items.ROTTEN_FLESH, Items.GUNPOWDER, Items.IRON_INGOT, Items.LEATHER, Items.COAL, Items.SPIDER_EYE, Items.SLIME_BALL,
            Items.GOLD_INGOT, Items.ENDER_PEARL, Items.BLAZE_ROD, Items.DIAMOND, Items.EMERALD};
    private static final int[] GOODS_AMOUNT = {12, 10, 16, 8, 6, 10, 16, 4, 5, 5, 3, 3, 2, 8};
    // The second set of notices (slots 5 to 9): far hunts, the mobs of the gates, trophies and the master of a gate.
    // Their own lists, so that the first four notices never change.
    private static final String[] HUNT2 = {"husk", "stray", "vindicator", "blaze", "wither_skeleton", "wolf", "idol", "elf",
            "dark_elf", "goblin_king", "hollow_moon", "stone_watcher", "rail_asp", "elf_king"};
    private static final Class<?>[] HUNT2_CLASSES = {EntityHusk.class, EntityStray.class, EntityVindicator.class, EntityBlaze.class,
            EntityWitherSkeleton.class, EntityTrailFang.class, EntityStoneIdol.class, EntityElf.Archer.class, EntityElf.Dark.class,
            EntityGoblinKing.class, EntityHollowMoon.class, EntityStoneWatcher.class, EntityRailAsp.class, EntityElf.King.class};
    private static final Item[] GOODS2 = {Items.QUARTZ, Items.GLOWSTONE_DUST, Items.NETHER_WART, Items.REDSTONE, Items.GHAST_TEAR,
            Items.ENDER_PEARL, Items.DIAMOND, Items.GOLD_INGOT};
    private static final int[] GOODS2_AMOUNT = {24, 24, 16, 32, 4, 8, 6, 16};
    /** What a notice pays on top of emeralds and levels. */
    static final int PRIZE_NONE = 0, PRIZE_APPLE = 1, PRIZE_PEARLS = 2, PRIZE_BOTTLES = 3, PRIZE_ARROWS = 4, PRIZE_AMETHYST = 5, PRIZE_DRINK = 6, PRIZE_INSERT = 7, PRIZE_DIAMOND = 8;

    static ItemStack prizeStack(int prize, int arg) {
        switch (prize) {
            case PRIZE_APPLE: return new ItemStack(Items.GOLDEN_APPLE, Math.max(1, arg));
            case PRIZE_PEARLS: return new ItemStack(Items.ENDER_PEARL, Math.max(1, arg));
            case PRIZE_BOTTLES: return new ItemStack(Items.EXPERIENCE_BOTTLE, Math.max(1, arg));
            case PRIZE_ARROWS: return new ItemStack(Items.ARROW, Math.max(1, arg));
            case PRIZE_AMETHYST: return new ItemStack(RuneAmethyst.ITEM, Math.max(1, arg));
            case PRIZE_DRINK: return TavernDrinkItem.mug(Math.max(0, Math.min(3, arg)));
            case PRIZE_INSERT: return new ItemStack(RuneInserts.ITEM, 1, Math.max(0, Math.min(RuneInserts.KINDS.length - 1, arg)));
            case PRIZE_DIAMOND: return new ItemStack(Items.DIAMOND, Math.max(1, arg));
            default: return ItemStack.EMPTY;
        }
    }

    private TavernJobs() {}

    /** Notices on the board: four jobs and the rescue of a lost squad. */
    public static final int SLOTS = 10;

    public static String cardTitle(BlockPos board, long day, int slot) {
        if (slot == 4) return new TextComponentTranslation("necrocraft.tavern.job.rescue").getUnformattedText();
        return offer(board, day, slot).title().getUnformattedText();
    }

    public static String cardPay(BlockPos board, long day, int slot) {
        if (slot == 4) return new TextComponentTranslation("necrocraft.tavern.job.rescue.pay", TavernRescue.PAY, TavernRep.RESCUE).getUnformattedText();
        Job job = offer(board, day, slot);
        String text = new TextComponentTranslation("necrocraft.board.pay", job.emeralds, job.levels, repFor(slot)).getUnformattedText();
        ItemStack prize = prizeStack(job.prize, job.arg);
        if (!prize.isEmpty()) text += " + " + prize.getDisplayName() + (prize.getCount() > 1 ? " x" + prize.getCount() : "");
        return job.rune ? text + " " + new TextComponentTranslation("necrocraft.tavern.job.rune").getUnformattedText() : text;
    }

    static int repFor(int slot) { return slot == 3 || slot == 9 ? TavernRep.QUEEN_JOB : slot == 2 || slot == 7 || slot == 8 ? TavernRep.HARD_JOB : TavernRep.JOB; }

    /** The job in hand, as one line for the board screen. */
    public static String activeLine(NBTTagCompound a, EntityPlayer player) {
        if (a.getBoolean("Rescue")) return new TextComponentTranslation("necrocraft.tavern.job.rescue").getUnformattedText();
        Job job = jobOf(a);
        int have = job.hunt ? a.getInteger("Have") : count(player, job.good());
        return job.title().getUnformattedText() + " (" + Math.min(have, job.need) + "/" + job.need + ")";
    }

    /** One offer on the board. */
    static final class Job {
        final boolean hunt;
        final int what, need, emeralds, levels;
        /** A rune on top of the pay: the hard and the Queen jobs. */
        final boolean rune;
        /** The set of notices it belongs to (0 first, 1 second) and the extra prize. */
        final int pool, prize, arg;

        Job(boolean hunt, int what, int need, int emeralds, int levels, boolean rune) { this(hunt, what, need, emeralds, levels, rune, 0, 0, 0); }

        Job(boolean hunt, int what, int need, int emeralds, int levels, boolean rune, int pool, int prize, int arg) {
            this.hunt = hunt;
            this.rune = rune;
            this.pool = pool;
            this.prize = prize;
            this.arg = arg;
            this.what = what;
            this.need = need;
            this.emeralds = emeralds;
            this.levels = levels;
        }

        ITextComponent title() {
            return hunt ? new TextComponentTranslation("necrocraft.tavern.job.hunt", need, new TextComponentTranslation("necrocraft.tavern.job.mob." + (pool == 1 ? HUNT2 : HUNT)[what]))
                    : new TextComponentTranslation("necrocraft.tavern.job.bring", need, new TextComponentTranslation(good().getUnlocalizedName() + ".name"));
        }

        Item good() { return (pool == 1 ? GOODS2 : GOODS)[what]; }
    }

    /** Slot 0 is easy, 1 is a mix, 2 is hard (more of a rarer mob or goods, with a rune), 3 is a Queen of the lairs. */
    static Job offer(BlockPos board, long day, int slot) {
        Random r = new Random(board.toLong() * 31 + day * 7919 + slot * 104729L);
        if (slot >= 5) return second(r, slot);
        if (slot == 3) return new Job(true, 8, 1, 30, 10, true);
        boolean hunt = slot == 0 || slot == 2 && r.nextBoolean() || slot == 1 && r.nextInt(3) == 0;
        boolean hard = slot == 2;
        if (hunt) {
            int what = hard ? 4 + r.nextInt(HUNT.length - 5) : r.nextInt(HUNT.length - 5 + (r.nextInt(3) == 0 ? 3 : 0));
            if (what == 7 && !hard) what = r.nextInt(4);
            int need = hard ? 14 + r.nextInt(8) : 6 + r.nextInt(6);
            if (what == 7) need = hard ? 10 : 6;
            return new Job(true, what, need, hard ? 12 : 3 + r.nextInt(4), hard ? 5 : 2, hard);
        }
        int what = r.nextInt(GOODS.length - (hard ? 0 : 5));
        int need = GOODS_AMOUNT[what] * (hard ? 2 : 1);
        return new Job(false, what, need, hard ? 12 : 3 + r.nextInt(4), hard ? 5 : 2, hard);
    }

    /** The second set: 5 a far hunt, 6 an order of rare goods, 7 the mobs of the gates, 8 a trophy, 9 the master of a gate. */
    private static Job second(Random r, int slot) {
        switch (slot) {
            case 5: {
                int prize = new int[]{PRIZE_APPLE, PRIZE_PEARLS, PRIZE_BOTTLES, PRIZE_ARROWS}[r.nextInt(4)];
                int arg = prize == PRIZE_APPLE ? 2 : prize == PRIZE_PEARLS ? 3 : prize == PRIZE_BOTTLES ? 8 : 32;
                return new Job(true, r.nextInt(5), 8 + r.nextInt(7), 6 + r.nextInt(4), 3, false, 1, prize, arg);
            }
            case 6: {
                int what = r.nextInt(4);
                return new Job(false, what, GOODS2_AMOUNT[what], 7, 3, false, 1, PRIZE_AMETHYST, 2 + r.nextInt(2));
            }
            case 7:
                return new Job(true, 5 + r.nextInt(3), 6 + r.nextInt(5), 10, 4, false, 1, PRIZE_DRINK, 1 + r.nextInt(3));
            case 8: {
                int what = 4 + r.nextInt(4);
                return new Job(false, what, GOODS2_AMOUNT[what], 12, 5, false, 1, PRIZE_INSERT, r.nextInt(RuneInserts.KINDS.length));
            }
            default:
                return new Job(true, 8 + r.nextInt(6), 1, 30, 12, true, 1, PRIZE_AMETHYST, 6);
        }
    }

    private static NBTTagCompound book(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

    private static NBTTagCompound active(EntityPlayer player) {
        NBTTagCompound b = book(player);
        return b.hasKey(KEY) ? b.getCompoundTag(KEY) : null;
    }

    private static Job jobOf(NBTTagCompound a) {
        return new Job(a.getBoolean("Hunt"), a.getInteger("What"), a.getInteger("Need"), a.getInteger("Emeralds"), a.getInteger("Levels"), a.getBoolean("Rune"),
                a.getInteger("Pool"), a.getInteger("Prize"), a.getInteger("PrizeArg"));
    }

    /** Right-click on the board. */
    static void board(World world, BlockPos pos, EntityPlayer player) {
        if (world.isRemote) return;
        NBTTagCompound a = active(player);
        if (a != null && !a.getBoolean("Rescue")) {
            Job job = jobOf(a);
            if (job.hunt ? a.getInteger("Have") >= job.need : count(player, job.good()) >= job.need) {
                finish(world, pos, player, a, job);
                return;
            }
        }
        TavernBoardNet.open(player, pos, a);
    }

    private static int count(EntityPlayer player, Item item) {
        int total = 0;
        for (ItemStack stack : player.inventory.mainInventory) if (stack.getItem() == item) total += stack.getCount();
        return total;
    }

    private static void finish(World world, BlockPos pos, EntityPlayer player, NBTTagCompound a, Job job) {
        if (!job.hunt) {
            int left = job.need;
            for (ItemStack stack : player.inventory.mainInventory) {
                if (stack.getItem() != job.good() || left == 0) continue;
                int used = Math.min(left, stack.getCount());
                stack.shrink(used);
                left -= used;
            }
        }
        book(player).removeTag(KEY);
        TavernRep.add(player, a.getInteger("Rep"));
        int emeralds = job.emeralds * (TavernFestival.on(world) ? 2 : 1);
        ItemStack pay = new ItemStack(Items.EMERALD, emeralds);
        if (!player.inventory.addItemStackToInventory(pay)) player.dropItem(pay, false);
        player.addExperienceLevel(job.levels);
        ItemStack extra = prizeStack(job.prize, job.arg);
        if (!extra.isEmpty() && !player.inventory.addItemStackToInventory(extra)) player.dropItem(extra, false);
        if (job.rune) {
            java.util.List<Integer> kinds = new java.util.ArrayList<Integer>();
            // Preserve the old roll; if a retired rune was rolled, don't substitute another prize.
            for (int k = 0; k < RuneItem.KINDS.length; k++)
                if (RuneItem.active(k) || RuneItem.decommissioned(k)) kinds.add(k);
            int kind = kinds.get(world.rand.nextInt(kinds.size()));
            if (RuneItem.decommissioned(kind))
                player.sendMessage(new TextComponentTranslation("necrocraft.rune.source_retired"));
            else {
                ItemStack rune = new ItemStack(RuneItem.ITEM, 1, kind);
                if (!player.inventory.addItemStackToInventory(rune)) player.dropItem(rune, false);
                player.sendMessage(new TextComponentTranslation("necrocraft.tavern.job.rune.got", rune.getTextComponent()).setStyle(new Style().setColor(TextFormatting.GOLD)));
            }
        }
        world.playSound(null, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, .8F, 1.1F);
        player.sendMessage(new TextComponentTranslation("necrocraft.tavern.job.done", emeralds, job.levels).setStyle(new Style().setColor(TextFormatting.GREEN)));
    }

    /** The command behind the buttons on the board. */
    static final class JobCommand extends CommandBase {
        @Override public String getName() { return "necro_job"; }

        @Override public String getUsage(ICommandSender sender) { return "/necro_job accept <slot> <x> <y> <z> | abandon"; }

        @Override public int getRequiredPermissionLevel() { return 0; }

        @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

        @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
            EntityPlayerMP player = getCommandSenderAsPlayer(sender);
            if (args.length == 1 && args[0].equals("abandon")) {
                book(player).removeTag(KEY);
                TavernRescue.forget(player);
                player.sendMessage(new TextComponentTranslation("necrocraft.tavern.job.dropped"));
                return;
            }
            if (args.length != 5 || !args[0].equals("accept")) throw new CommandException("commands.generic.usage", getUsage(sender));
            if (active(player) != null) throw new CommandException("necrocraft.tavern.job.busy");
            int slot = parseInt(args[1], 0, SLOTS - 1);
            BlockPos at = new BlockPos(parseInt(args[2]), parseInt(args[3]), parseInt(args[4]));
            if (player.getDistanceSq(at) > 12 * 12 || !(player.world.getBlockState(at).getBlock() == TavernFurniture.QUEST_BOARD))
                throw new CommandException("necrocraft.tavern.job.far");
            if (slot == 4) {
                if (!TavernRescue.take(player, at)) throw new CommandException("necrocraft.tavern.job.rescue.no");
                NBTTagCompound r = new NBTTagCompound();
                r.setBoolean("Rescue", true);
                book(player).setTag(KEY, r);
                return;
            }
            Job job = offer(at, player.world.getTotalWorldTime() / 24000, slot);
            NBTTagCompound a = new NBTTagCompound();
            a.setInteger("Rep", repFor(slot));
            a.setBoolean("Hunt", job.hunt);
            a.setInteger("What", job.what);
            a.setInteger("Need", job.need);
            a.setInteger("Emeralds", job.emeralds);
            a.setInteger("Levels", job.levels);
            a.setBoolean("Rune", job.rune);
            a.setInteger("Pool", job.pool);
            a.setInteger("Prize", job.prize);
            a.setInteger("PrizeArg", job.arg);
            a.setInteger("Have", 0);
            book(player).setTag(KEY, a);
            player.sendMessage(new TextComponentTranslation("necrocraft.tavern.job.taken", job.title()).setStyle(new Style().setColor(TextFormatting.GREEN)));
        }
    }

    /** Called by the rescue when it is over, one way or the other. */
    static void rescueOver(EntityPlayer player) {
        NBTTagCompound a = active(player);
        if (a != null && a.getBoolean("Rescue")) book(player).removeTag(KEY);
    }

    /** Counts the kills of a hunt job, by the player or by a servant of theirs. */
    @SubscribeEvent
    public static void kills(LivingDeathEvent event) {
        if (event.getEntity().world.isRemote || !(event.getEntityLiving() instanceof EntityLiving) || event.getEntity().getEntityData().getBoolean(TavernArena.FOE)) return;
        Entity source = event.getSource().getTrueSource();
        EntityPlayerMP player = null;
        if (source instanceof EntityPlayerMP) player = (EntityPlayerMP) source;
        else if (source != null && source.getServer() != null) {
            java.util.UUID owner = Servants.ownerOf(source);
            if (owner != null) player = source.getServer().getPlayerList().getPlayerByUUID(owner);
        }
        if (player == null) return;
        NBTTagCompound a = active(player);
        if (a == null || !a.getBoolean("Hunt")) return;
        int what = a.getInteger("What");
        Class<?>[] classes = a.getInteger("Pool") == 1 ? HUNT2_CLASSES : HUNT_CLASSES;
        if (what < 0 || what >= classes.length || !classes[what].isInstance(event.getEntityLiving())) return;
        int have = Math.min(a.getInteger("Need"), a.getInteger("Have") + 1);
        a.setInteger("Have", have);
        book(player).setTag(KEY, a);
        player.sendStatusMessage(new TextComponentTranslation(have >= a.getInteger("Need") ? "necrocraft.tavern.job.ready" : "necrocraft.tavern.job.progress", have, a.getInteger("Need")), true);
    }
}
