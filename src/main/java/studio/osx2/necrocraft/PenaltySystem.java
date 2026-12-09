package studio.osx2.necrocraft;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * What the System does when the order of the day is let go. Each failure in a row is harsher: first a debt (half the
 * mana until it is worked off), then a hunter that comes at night, then the penalty zone. Carrying out an order starts
 * the ladder over.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PenaltySystem {
    static final int DEBT_KILLS = 20, STAGES = 3;
    private static final String HUNTER_TAG = "NecroCraftHunter";

    private static final class Hunt {
        EntityWitherSkeleton hunter;
        BossInfoServer bar;
    }

    private static final Map<UUID, Hunt> HUNTS = new HashMap<>();

    private PenaltySystem() {}

    /** The next step of the ladder after {@code offence} earlier failures. */
    static int stage(int offence, int missed) { return Math.max(1, Math.min(STAGES, offence + missed)); }

    static void punish(EntityPlayerMP player, NBTTagCompound book, int missed) {
        int stage = stage(book.getInteger("Offence"), missed);
        book.setInteger("Offence", stage);
        apply(player, book, stage);
    }

    static void apply(EntityPlayerMP player, NBTTagCompound book, int stage) {
        if (stage == 1) {
            book.setInteger("Debt", DEBT_KILLS);
            BestiaryProgress progress = BestiaryProgress.get(player);
            if (progress != null) progress.changeMana(0);
        } else if (stage == 2) {
            book.setBoolean("Hunter", true);
        } else {
            PenaltyZone.sentence(book);
        }
        announce(player, "necrocraft.penalty.stage" + stage, DEBT_KILLS);
        player.world.playSound(null, player.getPosition(), SoundEvents.ENTITY_WITHER_HURT, SoundCategory.PLAYERS, .6F, 1.2F);
    }

    /** The System's animated window, and the same line kept in chat. Its heading is the key with ".title". */
    static void announce(EntityPlayerMP player, String key, Object... args) {
        int kind = tone(key);
        TextComponentTranslation line = new TextComponentTranslation(key, args);
        line.getStyle().setColor(kind == 1 ? TextFormatting.RED : kind == 2 ? TextFormatting.GREEN
                : kind == 3 ? TextFormatting.LIGHT_PURPLE : TextFormatting.AQUA);
        BestiaryProgressNetwork.sendNotice(player, kind, new TextComponentTranslation(key + ".title", args), line);
        player.sendMessage(line);
    }

    /** 0 news, 1 danger, 2 victory, 3 the Monarch and the named shadows. */
    static int tone(String key) {
        if (key.startsWith("necrocraft.monarch.") || key.startsWith("necrocraft.bellion.") || key.startsWith("necrocraft.named.")) return 3;
        if (key.endsWith("debt_paid") || key.endsWith("hunter_slain") || key.endsWith("zone_survived") || key.endsWith("zone_freed") || key.endsWith("worm_killed") || key.endsWith("heart_stopped") || key.endsWith("gate.cleared") || key.endsWith("deserter.saved"))
            return 2;
        if (key.startsWith("necrocraft.penalty.") || key.endsWith("gate.break") || key.endsWith("gate.defeated") || key.endsWith("deserter.caught") || key.endsWith("deserter.escaped")) return 1;
        return 0;
    }

    static void clear(EntityPlayerMP player, NBTTagCompound book) {
        book.setInteger("Offence", 0);
        book.setInteger("Debt", 0);
        book.setBoolean("Hunter", false);
        dismiss(player.getUniqueID());
        PenaltyZone.pardon(player, book);
    }

    /** A monster slain by the player or the player's servants works off the debt. */
    static void kill(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        int debt = progress.system.getInteger("Debt");
        if (debt <= 0) return;
        progress.system.setInteger("Debt", debt - 1);
        if (debt == 1) {
            announce(player, "necrocraft.penalty.debt_paid");
            BestiaryProgressNetwork.sendProgress(player);
        } else {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.penalty.debt_left", debt - 1), true);
        }
    }

    // ------------------------------------------------------------------------------------------------ the hunter

    private static boolean night(WorldServer world) {
        long time = world.getWorldTime() % 24000L;
        return time >= 13000 && time < 23000;
    }

    private static void dismiss(UUID owner) {
        Hunt hunt = HUNTS.remove(owner);
        if (hunt == null) return;
        if (hunt.bar != null) for (EntityPlayerMP viewer : new java.util.ArrayList<>(hunt.bar.getPlayers())) hunt.bar.removePlayer(viewer);
        if (hunt.hunter != null) hunt.hunter.setDead();
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        Hunt hunt = HUNTS.get(player.getUniqueID());
        WorldServer world = player.getServerWorld();
        boolean due = progress.system.getBoolean("Hunter") && world.provider.getDimension() == 0 && night(world)
                && player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                && world.getDifficulty() != EnumDifficulty.PEACEFUL && !SystemQuests.inDungeon(player);
        if (!due) {
            if (hunt != null) dismiss(player.getUniqueID());
            return;
        }
        if (hunt == null || !hunt.hunter.isEntityAlive() || hunt.hunter.world != world) {
            if (player.ticksExisted % 60 == 0) summonHunter(player, world);
            return;
        }
        hunt.hunter.setAttackTarget(player);
        hunt.bar.setPercent(hunt.hunter.getHealth() / hunt.hunter.getMaxHealth());
        // It cannot be outrun: left far behind, it steps out of the dark close by.
        if (player.ticksExisted % 100 == 0 && hunt.hunter.getDistanceSq(player) > 14 * 14) {
            BlockPos near = footing(world, player, 5, 8);
            if (near != null) {
                smoke(world, hunt.hunter);
                hunt.hunter.setPositionAndUpdate(near.getX() + .5, near.getY(), near.getZ() + .5);
                smoke(world, hunt.hunter);
                hunt.hunter.playSound(SoundEvents.ENTITY_ENDERMEN_TELEPORT, 1F, .6F);
            }
        }
    }

    private static void smoke(WorldServer world, Entity at) {
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, at.posX, at.posY + 1, at.posZ, 30, .3, .8, .3, .02);
    }

    /** A free spot on solid ground around the player, in a ring of the given radii. */
    private static BlockPos footing(WorldServer world, EntityPlayerMP player, int from, int to) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2, range = from + world.rand.nextDouble() * (to - from);
            BlockPos column = new BlockPos(player.posX + Math.cos(angle) * range, player.posY, player.posZ + Math.sin(angle) * range);
            for (int dy = 6; dy >= -6; dy--) {
                BlockPos pos = column.up(dy);
                if (!world.isBlockLoaded(pos) || !world.getBlockState(pos.down()).getMaterial().isSolid()) continue;
                boolean room = true;
                for (int y = 0; y < 3; y++) room &= world.isAirBlock(pos.up(y));
                if (room) return pos;
            }
        }
        return null;
    }

    private static void summonHunter(EntityPlayerMP player, WorldServer world) {
        BlockPos pos = footing(world, player, 12, 20);
        if (pos == null) pos = footing(world, player, 4, 11);
        if (pos == null) return;
        dismiss(player.getUniqueID());
        EntityWitherSkeleton hunter = new EntityWitherSkeleton(world);
        hunter.setLocationAndAngles(pos.getX() + .5, pos.getY(), pos.getZ() + .5, world.rand.nextFloat() * 360F, 0);
        hunter.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        hunter.setDropChance(EntityEquipmentSlot.MAINHAND, 0);
        hunter.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(80);
        hunter.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(7);
        hunter.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.31);
        hunter.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
        hunter.setHealth(80);
        hunter.setGlowing(true);
        hunter.enablePersistence();
        TextComponentTranslation name = new TextComponentTranslation("necrocraft.penalty.hunter");
        hunter.setCustomNameTag(name.getUnformattedText());
        hunter.getEntityData().setString(HUNTER_TAG, player.getUniqueID().toString());
        Hunt hunt = new Hunt();
        hunt.hunter = hunter;
        // Registered before spawning, so that the join check below knows this one is the real one.
        HUNTS.put(player.getUniqueID(), hunt);
        hunt.bar = new BossInfoServer(name, BossInfo.Color.PURPLE, BossInfo.Overlay.NOTCHED_10);
        if (!world.spawnEntity(hunter)) {
            HUNTS.remove(player.getUniqueID());
            return;
        }
        hunt.bar.addPlayer(player);
        smoke(world, hunter);
        world.playSound(null, player.getPosition(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, .4F, 1.6F);
        announce(player, "necrocraft.penalty.hunter_came");
    }

    /** A hunter saved with a chunk is stale: only the one being tracked may live. */
    @SubscribeEvent
    public static void join(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote || !event.getEntity().getEntityData().hasKey(HUNTER_TAG)) return;
        for (Hunt hunt : HUNTS.values()) if (hunt.hunter == event.getEntity()) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void slain(LivingDeathEvent event) {
        Entity dead = event.getEntity();
        if (dead.world.isRemote || !dead.getEntityData().hasKey(HUNTER_TAG) || dead.getServer() == null) return;
        for (Map.Entry<UUID, Hunt> entry : HUNTS.entrySet()) {
            if (entry.getValue().hunter != dead) continue;
            EntityPlayerMP player = dead.getServer().getPlayerList().getPlayerByUUID(entry.getKey());
            BestiaryProgress progress = player == null ? null : BestiaryProgress.get(player);
            if (progress != null) {
                progress.system.setBoolean("Hunter", false);
                progress.gainPlayerExperience(40);
                announce(player, "necrocraft.penalty.hunter_slain");
                BestiaryProgressNetwork.sendProgress(player);
            }
            entry.getValue().hunter = null;
            dismiss(entry.getKey());
            return;
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { dismiss(event.player.getUniqueID()); }
}
