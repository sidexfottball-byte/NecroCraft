package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.item.ItemStack;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The third penalty: the player is taken alone to the red desert, where the great worm hunts them. Ten minutes alive,
 * or the worm dead, and the way home opens. A swallowed player has one more chance: to reach its heart from inside
 * before the acid fills the gut. Dying there costs levels, not the inventory.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PenaltyZone {
    static final int ID = 7741;
    static final int SURVIVE = 20 * 600, WARNING = 20 * 10, LEASH = 64;
    private static final String MOB_TAG = "NecroCraftPenaltyMob";
    private static final DamageSource ACID = new DamageSource("necrocraft.worm_acid").setDamageBypassesArmor();
    static DimensionType type;

    private static final class Run {
        BossInfoServer bar;
        EntitySandWorm worm;
        boolean gutReady;
        int portalFor;
        EntityGate portal;
        /** Ticks until the player's position can be trusted again after being moved. */
        int settle = 100;
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private PenaltyZone() {}

    static void register() {
        type = DimensionType.register("necro_penalty", "_penalty", ID, PenaltyDimension.class, false);
        DimensionManager.registerDimension(ID, type);
    }

    static void sentence(NBTTagCompound book) {
        book.setInteger("ZoneTicks", SURVIVE);
        book.setInteger("ZoneWarn", WARNING);
        book.setBoolean("ZoneFailed", false);
        forget(book);
    }

    private static void forget(NBTTagCompound book) {
        book.setInteger("Gut", 0);
        book.setBoolean("GutOpen", false);
        book.setBoolean("WormSlain", false);
        book.setFloat("WormHealth", 0);
    }

    static void pardon(EntityPlayerMP player, NBTTagCompound book) {
        book.setInteger("ZoneTicks", 0);
        if (player.dimension == ID) release(player, book);
        forget(book);
    }

    private static int centerX(EntityPlayerMP player) { return Math.floorMod(player.getUniqueID().hashCode(), 1024) * 512 + 8; }
    static void move(EntityPlayerMP player, int dimension, double x, double y, double z) {
        player.dismountRidingEntity();
        if (player.dimension != dimension) {
            player.changeDimension(dimension, (world, entity, yaw) -> entity.setLocationAndAngles(x, y, z, yaw, 0));
        }
        player.setPositionAndUpdate(x, y, z);
        player.fallDistance = 0;
        // Forge leaves the client's level and effects stale after a custom dimension change.
        player.addExperienceLevel(0);
    }

    private static void enter(EntityPlayerMP player, NBTTagCompound book) {
        if (player.dimension != ID) {
            book.setInteger("ReturnDim", player.dimension);
            book.setDouble("ReturnX", player.posX);
            book.setDouble("ReturnY", player.posY);
            book.setDouble("ReturnZ", player.posZ);
        }
        int x = centerX(player);
        move(player, ID, x + .5, PenaltyDimension.surface(x, 8) + 1, 8.5);
        PenaltySystem.announce(player, "necrocraft.penalty.zone_enter", SURVIVE / 1200);
        player.world.playSound(null, player.getPosition(), SoundEvents.ENTITY_ENDERDRAGON_GROWL, SoundCategory.HOSTILE, .5F, .5F);
    }

    private static void release(EntityPlayerMP player, NBTTagCompound book) {
        close(player);
        int dimension = book.hasKey("ReturnDim") ? book.getInteger("ReturnDim") : 0;
        if (book.hasKey("ReturnY")) {
            move(player, dimension, book.getDouble("ReturnX"), book.getDouble("ReturnY"), book.getDouble("ReturnZ"));
        } else {
            net.minecraft.util.math.BlockPos spawn = player.getServer().getWorld(0).getSpawnPoint();
            move(player, 0, spawn.getX() + .5, spawn.getY() + 1, spawn.getZ() + .5);
        }
    }

    /** Takes the bar away, removes the worm, the gut and whatever was built for cover (the blocks go back). */
    private static void close(EntityPlayerMP player) {
        Run run = RUNS.remove(player.getUniqueID());
        if (run != null) {
            run.bar.removePlayer(player);
            if (run.worm != null) run.worm.setDead();
        }
        WorldServer zone = DimensionManager.getWorld(ID);
        if (zone == null) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null) reclaim(player, zone, progress.system);
        if (run != null && run.gutReady) WormStomach.clear(zone, centerX(player));
        String owner = player.getUniqueID().toString();
        for (Entity entity : new ArrayList<>(zone.loadedEntityList))
            if (owner.equals(entity.getEntityData().getString(MOB_TAG))) entity.setDead();
    }

    private static void reclaim(EntityPlayerMP player, WorldServer zone, NBTTagCompound book) {
        NBTTagList built = book.getTagList("ZoneBuilt", 4);
        for (int i = 0; i < built.tagCount(); i++) {
            BlockPos pos = BlockPos.fromLong(((NBTTagLong) built.get(i)).getLong());
            IBlockState state = zone.getBlockState(pos);
            if (state.getBlock() == Blocks.AIR) continue;
            ItemStack stack = new ItemStack(state.getBlock(), 1, state.getBlock().damageDropped(state));
            zone.setBlockToAir(pos);
            if (!stack.isEmpty() && !player.inventory.addItemStackToInventory(stack)) player.dropItem(stack, false);
        }
        book.removeTag("ZoneBuilt");
    }

    /** Whether the block is one this player put down here as cover. */
    static boolean placed(EntityPlayerMP player, BlockPos pos) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return false;
        NBTTagList built = progress.system.getTagList("ZoneBuilt", 4);
        for (int i = 0; i < built.tagCount(); i++)
            if (((NBTTagLong) built.get(i)).getLong() == pos.toLong()) return true;
        return false;
    }

    static void swallow(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        Run run = RUNS.get(player.getUniqueID());
        if (progress == null || run == null || progress.system.getInteger("Gut") > 0) return;
        if (run.worm != null) {
            progress.system.setFloat("WormHealth", run.worm.getHealth());
            run.worm.setDead();
            run.worm = null;
        }
        progress.system.setInteger("Gut", 1);
        run.gutReady = false;
        PenaltySystem.announce(player, "necrocraft.penalty.swallowed");
    }

    static void wormSlain(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        progress.system.setBoolean("WormSlain", true);
        SystemShop.earn(player, SystemShop.WORM);
        progress.gainPlayerExperience(200);
        PenaltySystem.announce(player, "necrocraft.penalty.worm_killed");
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** For trying out: the next movement of the worm, at once. */
    static boolean command(EntityPlayerMP player, int attack) {
        Run run = RUNS.get(player.getUniqueID());
        if (run == null || run.worm == null) return false;
        run.worm.force(attack);
        return true;
    }

    static EntitySandWorm worm(EntityPlayerMP player) {
        Run run = RUNS.get(player.getUniqueID());
        return run == null ? null : run.worm;
    }
    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive() || player.isSpectator()) return;
        NBTTagCompound book = progress.system;
        int left = book.getInteger("ZoneTicks");
        if (left <= 0) {
            if (player.dimension == ID && !player.isCreative()) release(player, book);
            return;
        }
        if (book.getBoolean("ZoneFailed")) {
            book.setBoolean("ZoneFailed", false);
            book.setInteger("ZoneTicks", 0);
            release(player, book);
            forget(book);
            player.addExperienceLevel(-3);
            PenaltySystem.announce(player, "necrocraft.penalty.zone_failed");
            return;
        }
        if (player.dimension != ID) {
            int warn = book.getInteger("ZoneWarn");
            if (warn > 0) {
                book.setInteger("ZoneWarn", warn - 1);
                if (warn % 20 == 0) {
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.penalty.zone_warning", warn / 20), true);
                    player.world.playSound(null, player.getPosition(), SoundEvents.BLOCK_NOTE_BASS, SoundCategory.PLAYERS, 1F, .5F);
                }
                return;
            }
            enter(player, book);
            return;
        }
        survive(player, progress, left);
    }

    private static void survive(EntityPlayerMP player, BestiaryProgress progress, int left) {
        WorldServer world = player.getServerWorld();
        NBTTagCompound book = progress.system;
        Run run = RUNS.get(player.getUniqueID());
        if (run == null) {
            run = new Run();
            run.bar = new BossInfoServer(new TextComponentTranslation("necrocraft.penalty.zone_bar", left / 20),
                    BossInfo.Color.RED, BossInfo.Overlay.PROGRESS);
            run.bar.addPlayer(player);
            RUNS.put(player.getUniqueID(), run);
        }
        if (run.settle > 0) run.settle--;
        // Inside the worm the sentence stands still.
        if (book.getInteger("Gut") > 0) {
            gut(player, world, progress, run);
            return;
        }
        if (book.getBoolean("WormSlain")) {
            if (run.settle == 0) homeward(player, world, book, run);
            return;
        }
        left--;
        book.setInteger("ZoneTicks", left);
        if (left <= 0) {
            win(player, progress, "necrocraft.penalty.zone_survived", 80);
            SystemShop.earn(player, SystemShop.ZONE);
            return;
        }
        run.bar.setPercent(left / (float) SURVIVE);
        if (left % 20 == 0) run.bar.setName(new TextComponentTranslation("necrocraft.penalty.zone_bar", left / 20));

        // No running away from the arena.
        int x = centerX(player);
        double dx = player.posX - x, dz = player.posZ - 8;
        // The game keeps the old position for a moment after a move: acting on it would repeat the move.
        if (run.settle == 0 && (dx * dx + dz * dz > LEASH * LEASH || player.posY > 100)) {
            run.settle = 100;
            move(player, ID, x + .5, PenaltyDimension.surface(x, 8) + 1, 8.5);
            PenaltySystem.announce(player, "necrocraft.penalty.zone_leash");
        }
        if (SURVIVE - left >= 100) guard(player, world, book, run);
    }

    /** Keeps one worm hunting this player. */
    private static void guard(EntityPlayerMP player, WorldServer world, NBTTagCompound book, Run run) {
        if (run.worm != null && !run.worm.isDead) {
            book.setFloat("WormHealth", run.worm.getHealth());
            return;
        }
        EntitySandWorm worm = new EntitySandWorm(world);
        int y = PenaltyDimension.surface((int) player.posX, (int) player.posZ) + 1;
        worm.setPosition(player.posX, y, player.posZ);
        worm.getEntityData().setString(MOB_TAG, player.getUniqueID().toString());
        worm.hunt(player);
        worm.forceSpawn = true;
        if (book.getFloat("WormHealth") > 1) worm.setHealth(book.getFloat("WormHealth"));
        if (world.spawnEntity(worm)) run.worm = worm;
    }

    private static void win(EntityPlayerMP player, BestiaryProgress progress, String key, int experience) {
        progress.system.setInteger("ZoneTicks", 0);
        release(player, progress.system);
        forget(progress.system);
        progress.gainPlayerExperience(experience);
        PenaltySystem.announce(player, key);
        player.world.playSound(null, player.getPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1F, 1F);
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** The worm is dead: its portal stands open; walking in, or half a minute, takes the player home. */
    private static void homeward(EntityPlayerMP player, WorldServer world, NBTTagCompound book, Run run) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        run.bar.setName(new TextComponentTranslation("necrocraft.penalty.zone_portal"));
        run.bar.setPercent(Math.max(0, 1 - run.portalFor / 600F));
        EntitySandWorm worm = run.worm;
        if (worm == null || worm.isDead) {
            // After a relog or an escape from inside, the dead worm is laid out anew near the player.
            guard(player, world, book, run);
            if (run.worm != null) run.worm.slayQuietly(player);
            return;
        }
        if (!worm.portalOpen()) return;
        run.portalFor++;
        Vec3d portal = worm.portal();
        // The way home is a gate like those of the System, standing flat on the sand where the worm's portal was.
        if (run.portal == null || run.portal.isDead) {
            EntityGate gate = new EntityGate(world);
            gate.preparePenalty();
            gate.getEntityData().setString(MOB_TAG, player.getUniqueID().toString());
            gate.setPosition(portal.x, PenaltyDimension.surface((int) Math.floor(portal.x), (int) Math.floor(portal.z)) + 1, portal.z);
            if (world.spawnEntity(gate)) run.portal = gate;
        }
        world.spawnParticle(EnumParticleTypes.PORTAL, portal.x, player.posY + 1.5, portal.z, 12, .8, 1.4, .8, .3);
        if (run.portalFor > 600 || Math.hypot(player.posX - portal.x, player.posZ - portal.z) < 2.6) {
            win(player, progress, "necrocraft.penalty.zone_freed", 0);
        }
    }

    private static void gut(EntityPlayerMP player, WorldServer world, BestiaryProgress progress, Run run) {
        NBTTagCompound book = progress.system;
        int ox = centerX(player), age = book.getInteger("Gut");
        if (!run.gutReady) {
            // First entry, or coming back after a relog: the gut is made fresh.
            WormStomach.build(world, ox, player.getUniqueID().toString(), MOB_TAG);
            move(player, ID, ox + 2.5, WormStomach.Y + 3, WormStomach.Z + .5);
            player.rotationYaw = -90;
            player.connection.setPlayerLocation(ox + 2.5, WormStomach.Y + 3, WormStomach.Z + .5, -90, 0);
            run.gutReady = true;
            book.setBoolean("GutOpen", false);
            age = 1;
        }
        book.setInteger("Gut", ++age);
        boolean open = book.getBoolean("GutOpen");
        if (!open) {
            for (int level = 0; level < WormStomach.RISE.length; level++) {
                if (age == WormStomach.RISE[level] * 20) {
                    WormStomach.flood(world, ox, level);
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.penalty.acid_rising"), true);
                    world.playSound(null, player.getPosition(), SoundEvents.ITEM_BUCKET_EMPTY_LAVA, SoundCategory.HOSTILE, 2F, .6F);
                }
            }
            if (age % 20 == 0) {
                int next = 0;
                for (int second : WormStomach.RISE) if (second * 20 > age) { next = second - age / 20; break; }
                run.bar.setName(new TextComponentTranslation(next > 0 ? "necrocraft.penalty.gut_bar" : "necrocraft.penalty.gut_full", next));
                run.bar.setPercent(Math.max(0, 1 - age / (20F * WormStomach.RISE[WormStomach.RISE.length - 1])));
            }
            if (age > 40 && age % 10 == 0 && !WormStomach.heartBeats(world, ox)) {
                book.setBoolean("GutOpen", true);
                WormStomach.open(world, ox);
                run.bar.setName(new TextComponentTranslation("necrocraft.penalty.gut_open"));
                PenaltySystem.announce(player, "necrocraft.penalty.heart_stopped");
                world.playSound(null, player.getPosition(), SoundEvents.ENTITY_ENDERDRAGON_DEATH, SoundCategory.HOSTILE, 1F, .6F);
            }
        }
        // The acid burns the feet, and much worse over the head.
        if (age % 10 == 0) {
            if (world.getBlockState(new BlockPos(player.posX, player.posY + player.getEyeHeight(), player.posZ)).getBlock() == BlockWormAcid.BLOCK)
                player.attackEntityFrom(ACID, 4F);
            else if (world.getBlockState(new BlockPos(player.posX, player.posY + .2, player.posZ)).getBlock() == BlockWormAcid.BLOCK)
                player.attackEntityFrom(ACID, 1.5F);
        }
        // Fallen out of the gut somehow: back to its start.
        if (age > 100 && player.posY < WormStomach.Y - 6) player.connection.setPlayerLocation(ox + 2.5, WormStomach.Y + 1, WormStomach.Z + .5, -90, 0);
        if (open && player.posX > ox + WormStomach.LENGTH + .3) {
            book.setInteger("Gut", 0);
            book.setBoolean("GutOpen", false);
            int x = ox;
            move(player, ID, x + .5, PenaltyDimension.surface(x, 8) + 1, 8.5);
            WormStomach.clear(world, ox);
            run.gutReady = false;
            run.settle = 40;
            wormSlain(player);
        }
    }
    /** Somebody walked into the way home that opens when the worm is dead. */
    static void portalTouched(EntityPlayerMP player) {
        Run run = RUNS.get(player.getUniqueID());
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (run == null || progress == null || player.dimension != ID || !progress.system.getBoolean("WormSlain")
                || run.worm == null || !run.worm.portalOpen()) return;
        win(player, progress, "necrocraft.penalty.zone_freed", 0);
    }

    static boolean isZoneMob(Entity entity) { return entity.getEntityData().hasKey(MOB_TAG); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (player.dimension != ID || progress == null || progress.system.getInteger("ZoneTicks") <= 0) return;
        event.setCanceled(true);
        player.setHealth(player.getMaxHealth());
        player.extinguish();
        player.clearActivePotions();
        // The move home happens on the next tick, outside the damage code.
        progress.system.setBoolean("ZoneFailed", true);
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (isZoneMob(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void experience(LivingExperienceDropEvent event) {
        if (isZoneMob(event.getEntityLiving())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void breaking(BlockEvent.BreakEvent event) {
        if (event.getWorld().provider.getDimension() != ID || event.getPlayer().isCreative()) return;
        // Only one's own cover may be taken down again.
        if (!(event.getPlayer() instanceof EntityPlayerMP) || !placed((EntityPlayerMP) event.getPlayer(), event.getPos()))
            event.setCanceled(true);
    }

    /** Plain solid blocks may be put down on the sand as cover from the breath; they return afterwards. */
    @SubscribeEvent
    public static void placing(BlockEvent.PlaceEvent event) {
        if (event.getWorld().provider.getDimension() != ID || event.getPlayer().isCreative()) return;
        BestiaryProgress progress = event.getPlayer() instanceof EntityPlayerMP ? BestiaryProgress.get(event.getPlayer()) : null;
        IBlockState state = event.getPlacedBlock();
        if (progress == null || progress.system.getInteger("ZoneTicks") <= 0 || progress.system.getInteger("Gut") > 0
                || !state.isFullCube() || state.getBlock().hasTileEntity(state)) {
            event.setCanceled(true);
            return;
        }
        NBTTagList built = progress.system.getTagList("ZoneBuilt", 4);
        built.appendTag(new NBTTagLong(event.getPos().toLong()));
        progress.system.setTag("ZoneBuilt", built);
    }
    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) close((EntityPlayerMP) event.player);
    }
}
