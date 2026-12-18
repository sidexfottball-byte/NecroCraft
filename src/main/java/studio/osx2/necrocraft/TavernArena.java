package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The shadow arena under the Copper Mug. The bookmaker's stone (gold on lapis on emerald) takes a bet; three kinds of
 * strangers' shadows come out against whatever shadows the player has raised beside it. The player only watches.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class TavernArena {
    static final String FOE = "NecroArenaFoe";
    private static final int[] BETS = {5, 15, 30};
    private static final int LIMIT = 20 * 180;
    private static final Map<UUID, Match> MATCHES = new HashMap<>();

    private TavernArena() {}

    private static final class Match {
        final BlockPos stone;
        final int bet, dimension;
        final List<EntityLiving> foes = new ArrayList<>();
        int age;

        Match(BlockPos stone, int bet, int dimension) {
            this.stone = stone;
            this.bet = bet;
            this.dimension = dimension;
        }
    }

    /** Digs the arena under a hall whose floor origin is {@code o}, with a stair down in the east corner under the gallery. */
    static void build(WorldServer w, BlockPos o) {
        net.minecraft.block.state.IBlockState brick = Blocks.STONEBRICK.getDefaultState();
        for (int x = -11; x <= 11; x++) for (int z = -5; z <= 11; z++) for (int y = -8; y <= -1; y++) {
            boolean shell = x == -11 || x == 11 || z == -5 || z == 11 || y == -8 || y == -7 || y == -1;
            boolean ring = y == -7 && Math.abs(x) <= 7 && z >= 0 && z <= 9;
            boolean rim = ring && (Math.abs(x) == 7 || z == 0 || z == 9);
            w.setBlockState(o.add(x, y, z), rim ? Blocks.NETHER_BRICK.getDefaultState()
                    : ring ? Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(15) : shell ? brick : Blocks.AIR.getDefaultState(), 2);
        }
        for (int x : new int[]{-10, 10}) for (int z : new int[]{-3, 2, 7, 10})
            w.setBlockState(o.add(x, -6, z), TavernFurniture.place("floor_lamp", net.minecraft.util.EnumFacing.NORTH, true), 2);
        for (int x : new int[]{-5, 0, 5}) for (int z : new int[]{2, 7})
            w.setBlockState(o.add(x, -2, z), TavernFurniture.place("hanging_lantern", net.minecraft.util.EnumFacing.NORTH, true), 2);
        for (int x : new int[]{-9, -8, 8, 9})
            w.setBlockState(o.add(x, -6, 10), TavernFurniture.place("bench", net.minecraft.util.EnumFacing.SOUTH, true), 2);
        // the bookmaker's stone
        w.setBlockState(o.add(0, -8, -2), Blocks.EMERALD_BLOCK.getDefaultState(), 2);
        w.setBlockState(o.add(0, -7, -2), Blocks.LAPIS_BLOCK.getDefaultState(), 2);
        w.setBlockState(o.add(0, -6, -2), Blocks.GOLD_BLOCK.getDefaultState(), 2);
        // the stair: it starts in the east corner of the hall, under the gallery, away from the aisle, runs west and comes out
        // in the arena through its east wall
        net.minecraft.block.state.IBlockState step = Blocks.STONE_BRICK_STAIRS.getDefaultState()
                .withProperty(net.minecraft.block.BlockStairs.FACING, net.minecraft.util.EnumFacing.EAST);
        for (int z = 4; z <= 5; z++) for (int i = 0; i <= 6; i++) {
            int x = 16 - i, y = -i;
            for (int up = y + 1; up <= y + 3; up++) w.setBlockState(o.add(x, up, z), Blocks.AIR.getDefaultState(), 2);
            w.setBlockState(o.add(x, y, z), step, 2);
            for (int down = y - 1; down >= -7; down--) w.setBlockState(o.add(x, down, z), brick, 2);
        }
        gate(w, o, brick);
    }

    /**
     * The mouth of the stair in the hall floor: paving, two posts with a lintel and two lanterns under it, and a rail along
     * both sides of the opening, so that the way down reads as a doorway and not as a hole.
     */
    private static void gate(WorldServer w, BlockPos o, net.minecraft.block.state.IBlockState brick) {
        net.minecraft.block.state.IBlockState fence = Blocks.DARK_OAK_FENCE.getDefaultState();
        net.minecraft.block.state.IBlockState dark = Blocks.STONEBRICK.getStateFromMeta(1); // mossy
        // paving in front of the top of the stair
        for (int x = 16; x <= 18; x++) for (int z = 3; z <= 6; z++) if (!(x == 16 && (z == 4 || z == 5))) w.setBlockState(o.add(x, 0, z), brick, 2);
        // the doorway at the head of the stair: clear what the hall put there, then posts and a lintel
        for (int z = 3; z <= 6; z++) for (int y = 1; y <= 4; y++) w.setBlockState(o.add(16, y, z), Blocks.AIR.getDefaultState(), 2);
        for (int y = 1; y <= 3; y++) { w.setBlockState(o.add(16, y, 3), dark, 2); w.setBlockState(o.add(16, y, 6), dark, 2); }
        for (int z = 3; z <= 6; z++) w.setBlockState(o.add(16, 4, z), brick, 2);
        for (int z : new int[]{4, 5}) w.setBlockState(o.add(16, 3, z), TavernFurniture.place("hanging_lantern", net.minecraft.util.EnumFacing.NORTH, true), 2);
        // the opening in the floor is fenced along both long sides
        for (int x = 13; x <= 15; x++) for (int z : new int[]{3, 6}) {
            w.setBlockState(o.add(x, 1, z), fence, 2);
            w.setBlockState(o.add(x, 0, z), brick, 2);
        }
    }

    private static boolean stone(net.minecraft.world.World w, BlockPos p) {
        return w.getBlockState(p).getBlock() == Blocks.GOLD_BLOCK && w.getBlockState(p.down()).getBlock() == Blocks.LAPIS_BLOCK
                && w.getBlockState(p.down(2)).getBlock() == Blocks.EMERALD_BLOCK;
    }

    @SubscribeEvent
    public static void touch(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != EnumHand.MAIN_HAND || !stone(event.getWorld(), event.getPos()) || event.getEntityPlayer().isSneaking()) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);
        if (event.getWorld().isRemote) return;
        EntityPlayer player = event.getEntityPlayer();
        if (MATCHES.containsKey(player.getUniqueID())) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.arena.running"), true);
            return;
        }
        player.sendMessage(new TextComponentTranslation("necrocraft.arena.header").setStyle(new Style().setColor(TextFormatting.DARK_PURPLE).setBold(true)));
        BlockPos p = event.getPos();
        for (int i = 0; i < BETS.length; i++) {
            ITextComponent line = new TextComponentTranslation("necrocraft.arena.tier." + i, BETS[i], BETS[i] * 2);
            line.setStyle(new Style().setColor(i == 0 ? TextFormatting.GREEN : i == 1 ? TextFormatting.GOLD : TextFormatting.RED)
                    .setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/necro_arena " + i + " " + p.getX() + " " + p.getY() + " " + p.getZ())));
            player.sendMessage(line);
        }
    }

    private static List<EntityLiving> shadows(WorldServer w, BlockPos stone, UUID owner) {
        List<EntityLiving> mine = new ArrayList<>();
        for (EntityLiving e : w.getEntitiesWithinAABB(EntityLiving.class, new AxisAlignedBB(stone).grow(16, 8, 18)))
            if (e.isEntityAlive() && owner.equals(Servants.ownerOf(e))) mine.add(e);
        return mine;
    }

    private static EntityLiving[] lineup(WorldServer w, int tier) {
        if (tier == 0) return new EntityLiving[]{new EntityZombie(w), new EntityZombie(w), new EntitySkeleton(w)};
        if (tier == 1) return new EntityLiving[]{new EntityHusk(w), new EntityHusk(w), new EntityStray(w), new EntityVindicator(w)};
        return new EntityLiving[]{new EntityWitherSkeleton(w), new EntityWitherSkeleton(w), new EntityVindicator(w), new EntityVindicator(w), new EntityStray(w)};
    }

    static void start(EntityPlayerMP player, int tier, BlockPos at) throws CommandException {
        WorldServer w = player.getServerWorld();
        if (player.getDistanceSq(at) > 100 || !stone(w, at)) throw new CommandException("necrocraft.arena.far");
        if (MATCHES.containsKey(player.getUniqueID())) throw new CommandException("necrocraft.arena.running");
        if (shadows(w, at, player.getUniqueID()).isEmpty()) throw new CommandException("necrocraft.arena.no_shadows");
        int bet = BETS[tier], have = 0;
        for (ItemStack s : player.inventory.mainInventory) if (s.getItem() == Items.EMERALD) have += s.getCount();
        if (have < bet) throw new CommandException("necrocraft.arena.poor", bet);
        int left = bet;
        for (ItemStack s : player.inventory.mainInventory) {
            if (s.getItem() != Items.EMERALD || left == 0) continue;
            int used = Math.min(left, s.getCount());
            s.shrink(used);
            left -= used;
        }
        Match match = new Match(at.toImmutable(), bet, player.dimension);
        EntityLiving[] foes = lineup(w, tier);
        for (int i = 0; i < foes.length; i++) {
            EntityLiving foe = foes[i];
            foe.setLocationAndAngles(at.getX() + .5 + (i - (foes.length - 1) / 2D) * 2.2, at.getY(), at.getZ() + 10.5, 180, 0);
            foe.onInitialSpawn(w.getDifficultyForLocation(at), null);
            if (foe instanceof EntityZombie) ((EntityZombie) foe).setChild(false);
            if (foe instanceof EntityVindicator) foe.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            foe.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(new int[]{36, 70, 130}[tier]);
            foe.setHealth(foe.getMaxHealth());
            foe.enablePersistence();
            foe.setCanPickUpLoot(false);
            foe.setCustomNameTag(new TextComponentTranslation("necrocraft.arena.foe").getUnformattedText());
            foe.addPotionEffect(new PotionEffect(MobEffects.GLOWING, LIMIT + 200, 0, false, false));
            foe.getEntityData().setBoolean(FOE, true);
            match.foes.add(foe);
        }
        MATCHES.put(player.getUniqueID(), match);
        for (EntityLiving foe : match.foes) w.spawnEntity(foe);
        w.playSound(null, at, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, .35F, 1.4F);
        player.sendMessage(new TextComponentTranslation("necrocraft.arena.begin", bet).setStyle(new Style().setColor(TextFormatting.LIGHT_PURPLE)));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || MATCHES.isEmpty()) return;
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) return;
        Iterator<Map.Entry<UUID, Match>> it = MATCHES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Match> entry = it.next();
            Match match = entry.getValue();
            if (++match.age % 10 != 0) continue;
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(entry.getKey());
            WorldServer w = server.getWorld(match.dimension);
            match.foes.removeIf(foe -> !foe.isEntityAlive());
            String outcome = null;
            if (match.foes.isEmpty()) outcome = "won";
            else if (player == null || player.dimension != match.dimension || !player.isEntityAlive()
                    || player.getDistanceSq(match.stone) > 40 * 40) outcome = "left";
            else if (match.age > LIMIT) outcome = "time";
            else {
                List<EntityLiving> mine = shadows(w, match.stone, entry.getKey());
                if (mine.isEmpty()) outcome = "lost";
                else for (EntityLiving foe : match.foes) {
                    EntityLivingBase target = foe.getAttackTarget();
                    if (target == null || !target.isEntityAlive() || target instanceof EntityPlayer) foe.setAttackTarget(nearest(foe, mine));
                    for (EntityLiving shadow : mine) {
                        EntityLivingBase his = shadow.getAttackTarget();
                        if (his == null || !his.isEntityAlive()) shadow.setAttackTarget(nearest(shadow, match.foes));
                    }
                }
            }
            if (outcome == null) continue;
            for (EntityLiving foe : match.foes) foe.setDead();
            it.remove();
            if (player == null) continue;
            boolean won = outcome.equals("won");
            if (won) {
                int prize = match.bet * 2;
                while (prize > 0) {
                    ItemStack pay = new ItemStack(Items.EMERALD, Math.min(64, prize));
                    prize -= pay.getCount();
                    if (!player.inventory.addItemStackToInventory(pay)) player.dropItem(pay, false);
                }
                TavernRep.add(player, TavernRep.ARENA);
            }
            player.sendMessage(new TextComponentTranslation("necrocraft.arena." + outcome, match.bet * 2).setStyle(new Style().setColor(won ? TextFormatting.GREEN : TextFormatting.RED)));
            player.world.playSound(null, player.getPosition(), won ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.PLAYERS, .9F, 1F);
        }
    }

    private static EntityLivingBase nearest(EntityLiving from, List<EntityLiving> among) {
        EntityLiving best = null;
        for (EntityLiving e : among) if (e.isEntityAlive() && (best == null || from.getDistanceSq(e) < from.getDistanceSq(best))) best = e;
        return best;
    }

    /** It is a fight between shadows: the player cannot touch the strangers, nor they the player. */
    @SubscribeEvent
    public static void hands(LivingAttackEvent event) {
        Entity from = event.getSource().getTrueSource();
        if (from == null) return;
        if (event.getEntity().getEntityData().getBoolean(FOE) && from instanceof EntityPlayer && !((EntityPlayer) from).isCreative()) {
            event.setCanceled(true);
            if (!from.world.isRemote) ((EntityPlayer) from).sendStatusMessage(new TextComponentTranslation("necrocraft.arena.hands"), true);
        } else if (event.getEntity() instanceof EntityPlayer && from.getEntityData().getBoolean(FOE)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (event.getEntity().getEntityData().getBoolean(FOE)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void experience(LivingExperienceDropEvent event) {
        if (event.getEntity().getEntityData().getBoolean(FOE)) event.setCanceled(true);
    }

    /** A stranger left over from before a restart has no match to belong to. */
    @SubscribeEvent
    public static void stray(EntityJoinWorldEvent event) {
        Entity e = event.getEntity();
        if (event.getWorld().isRemote || !(e instanceof EntityLiving) || !e.getEntityData().getBoolean(FOE)) return;
        for (Match match : MATCHES.values()) if (match.foes.contains(e)) return;
        event.setCanceled(true);
    }

    static final class ArenaCommand extends CommandBase {
        @Override public String getName() { return "necro_arena"; }

        @Override public String getUsage(ICommandSender sender) { return "/necro_arena <tier> <x> <y> <z>"; }

        @Override public int getRequiredPermissionLevel() { return 0; }

        @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

        @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
            if (args.length != 4) throw new CommandException("commands.generic.usage", getUsage(sender));
            EntityPlayerMP player = getCommandSenderAsPlayer(sender);
            start(player, parseInt(args[0], 0, BETS.length - 1), new BlockPos(parseInt(args[1]), parseInt(args[2]), parseInt(args[3])));
        }
    }
}
