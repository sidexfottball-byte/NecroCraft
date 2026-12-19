package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The change of class. Four conditions open the trial: a gate of its own with the Keeper of the throne inside. Whoever
 * brings the Keeper down becomes the Monarch of Shadows.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ShadowMonarch {
    public static final int LEVEL = 25, GATES = 3, SHADOWS = 3;
    /** What the class gives. */
    public static final int POWER_PERCENT = 25, MANA_PERCENT = 50, EXTRACTION_BONUS = 20;
    private static final String KEY = "Monarch";
    /** The Keeper's trial gate is shut for now (set back to true to open it again). Bellion's hall is not affected. */
    static final boolean TRIAL_OPEN = false;

    private ShadowMonarch() {}

    static boolean is(NBTTagCompound book) { return book.getBoolean(KEY); }

    /** The Monarch calls shadows for half the mana. */
    public static int cost(boolean monarch, int cost) { return monarch ? (cost + 1) / 2 : cost; }

    static int gatesClosed(NBTTagCompound book) {
        int closed = 0;
        for (int rank = 0; rank < GateRules.COUNT; rank++) closed += book.getInteger("GatesCleared" + rank);
        return closed;
    }

    /** Shadows that have grown to the Elite rank or higher. */
    static int eliteShadows(BestiaryProgress progress) {
        int elites = 0;
        for (ServantType type : ServantType.values())
            if (type.isEnabled() && progress.hasUnlocked(type.id) && ShadowArmy.grade(progress.soul(type.id).level()) >= ShadowArmy.ELITE) elites++;
        return elites;
    }

    /** No debt to the System and no failed order that still stands. */
    static boolean clean(NBTTagCompound book) {
        return book.getInteger("Offence") <= 0 && book.getInteger("Debt") <= 0 && book.getInteger("ZoneTicks") <= 0;
    }

    private static boolean ready(BestiaryProgress progress) {
        return PlayerExperience.levelAt(progress.playerExperience()) >= LEVEL && gatesClosed(progress.system) >= GATES
                && eliteShadows(progress) >= SHADOWS;
    }

    /** Opens the trial gate before the player. */
    static void begin(EntityPlayerMP player) { begin(player, false); }

    /** "forced" is the operator's way to try the fight without meeting the conditions. */
    static void begin(EntityPlayerMP player, boolean forced) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || is(progress.system)) return;
        if (!TRIAL_OPEN) {
            tell(player, "closed");
            return;
        }
        if (!forced && !ready(progress)) {
            tell(player, "not_ready");
            return;
        }
        WorldServer world = player.getServerWorld();
        if (player.dimension != 0 || world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            tell(player, "bad_place");
            return;
        }
        GateData data = GateData.get(world);
        if (already(player, data)) return;
        BlockPos pos = before(player, world);
        if (pos == null) {
            tell(player, "bad_place");
            return;
        }
        GateData.Gate gate = data.open(pos, GateRules.COUNT - 1, world.getTotalWorldTime());
        gate.trial = true;
        gate.owner = player.getUniqueID();
        data.markDirty();
        PenaltySystem.announce(player, "necrocraft.monarch.trial_open");
        world.playSound(null, pos, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.PLAYERS, .8F, .5F);
    }

    private static void tell(EntityPlayerMP player, String key) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.monarch." + key), true);
    }

    static void crown(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || is(progress.system)) return;
        progress.system.setBoolean(KEY, true);
        PenaltySystem.announce(player, "necrocraft.monarch.crowned");
        WorldServer world = player.getServerWorld();
        world.playSound(null, player.getPosition(), SoundEvents.ENTITY_ENDERDRAGON_DEATH, SoundCategory.PLAYERS, .6F, 1.3F);
        world.spawnParticle(EnumParticleTypes.DRAGON_BREATH, player.posX, player.posY + 1, player.posZ, 200, .8, 1.2, .8, .05D);
        BestiaryProgressNetwork.sendProgress(player);
        if (!progress.hasUnlocked(ServantType.BELLION.id)) PenaltySystem.announce(player, "necrocraft.bellion.awaits");
    }

    /** Ticks after a victory before the hall of the Grand Marshal opens again. */
    private static final int REST = 24000;

    static void beaten(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null) progress.system.setLong("MarshalRest", player.getServer().getWorld(0).getTotalWorldTime() + REST);
    }

    /** The way to Bellion's hall, for a Monarch; "forced" is the operator's way to try it. */
    static void challenge(EntityPlayerMP player, boolean forced) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !forced && !is(progress.system)) return;
        WorldServer world = player.getServerWorld();
        if (player.dimension != 0 || world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            tell(player, "bad_place");
            return;
        }
        long wait = progress.system.getLong("MarshalRest") - world.getTotalWorldTime();
        if (!forced && wait > 0) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.bellion.rest", (wait + 1199) / 1200), true);
            return;
        }
        GateData data = GateData.get(world);
        if (already(player, data)) return;
        BlockPos pos = before(player, world);
        if (pos == null) {
            tell(player, "bad_place");
            return;
        }
        GateData.Gate gate = data.open(pos, GateRules.COUNT - 1, world.getTotalWorldTime());
        gate.marshal = true;
        gate.owner = player.getUniqueID();
        data.markDirty();
        PenaltySystem.announce(player, "necrocraft.bellion.open");
        world.playSound(null, pos, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.PLAYERS, .8F, .4F);
    }

    /** Whether this player's own gate is still standing; says where. */
    private static boolean already(EntityPlayerMP player, GateData data) {
        for (GateData.Gate gate : data.gates.values())
            if (gate.private_() && !gate.cleared && player.getUniqueID().equals(gate.owner)) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.monarch.open_already",
                        gate.pos.getX(), gate.pos.getY(), gate.pos.getZ()), true);
                return true;
            }
        return false;
    }

    /** Free ground a few steps before the player, or null. */
    private static BlockPos before(EntityPlayerMP player, WorldServer world) {
        Vec3d look = player.getLookVec();
        double length = Math.max(.01, Math.sqrt(look.x * look.x + look.z * look.z));
        BlockPos pos = null;
        for (int range = 7; range >= 4 && pos == null; range--)
            pos = GateSystem.ground(world, (int) Math.floor(player.posX + look.x / length * range),
                    (int) Math.floor(player.posZ + look.z / length * range), (int) player.posY);
        return pos;
    }

    /**
     * Bellion used to kneel to every Monarch unasked. Now he is won in battle, so a shadow given that way is taken back,
     * once for each player; one raised after the fight is never touched.
     */
    private static void reclaim(EntityPlayerMP player, BestiaryProgress progress) {
        if (progress.system.getBoolean("MarshalByBattle") || !player.isEntityAlive() || player.isSpectator()) return;
        progress.system.setBoolean("MarshalByBattle", true);
        if (!progress.hasUnlocked(ServantType.BELLION.id)) return;
        for (net.minecraft.entity.EntityLiving pet : new java.util.ArrayList<>(Servants.servantsOf(player)))
            if (ServantType.of(pet) == ServantType.BELLION) Servants.recallOne(player, pet.getUniqueID());
        progress.forget(ServantType.BELLION.id);
        PenaltySystem.announce(player, "necrocraft.bellion.reclaimed");
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** A thin trail of darkness behind the Monarch. */
    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 8 != 0) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        reclaim(player, progress);
        if (!is(progress.system) || !player.isEntityAlive() || player.isSpectator()) return;
        if (player.isInvisible()) return;
        player.getServerWorld().spawnParticle(EnumParticleTypes.SPELL_WITCH, player.posX, player.posY + .05, player.posZ,
                2, .3, .02, .3, 0D);
    }
}
