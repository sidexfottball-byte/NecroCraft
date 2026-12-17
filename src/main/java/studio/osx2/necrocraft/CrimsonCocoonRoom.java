package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The third Crimson room is a traversal encounter, not a kill wave. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class CrimsonCocoonRoom {
    private static final int ORIGINAL_COUNT = 36;
    // Keep all original indices stable for existing worlds. Fill the gaps between
    // those rows: now every two blocks, three cocoons at different heights.
    private static final int[] EXTRA_ROWS = {3,7,9,13,15,19,21,25,27,31,33,37,39,
            43,45,49,51,55,57,61,63,67,69,73,75,77};
    private static final int INNER_COUNT = ORIGINAL_COUNT + EXTRA_ROWS.length * 3;
    // Two additional flank cocoons per row, close to eye level.
    static final int COUNT = INNER_COUNT + 38 * 2;
    private static final int[] EXTRA_HEIGHTS = {1,4,8,2,7,1,6,10,3,5,2};
    static final String BROOD = "NecroCraftCrimsonPassageBrood";
    private static final int[] HEIGHTS = {2, 7, 4, 9, 3, 6, 10, 2, 5};
    private final Set<UUID> supplied = new HashSet<>();
    private final Map<UUID, Movement> movement = new HashMap<>();
    private final Map<Integer, Hatch> chain = new HashMap<>();
    private static final int CHAIN_HOPS = 3, CHAIN_DELAY = 6;
    private static final double CHAIN_DISTANCE_SQ = 4.8 * 4.8;
    private static final class Hatch {
        final long due;
        final int hops;
        Hatch(long due, int hops) { this.due = due; this.hops = hops; }
    }
    private BitSet opened = new BitSet(COUNT), restore = new BitSet(COUNT), installed = new BitSet(COUNT);
    private int alarm, expedition;
    private transient long nextRuptureCue;
    private boolean cleared;

    static int x(int i) {
        if (i < ORIGINAL_COUNT) {
            int row = i / 3;
            return i % 3 == 0 ? -9 + row % 3 : i % 3 == 1 ? 8 - row % 3 : (row % 2 == 0 ? -3 : 3);
        }
        if (i >= INNER_COUNT) return (i - INNER_COUNT) % 2 == 0 ? -12 : 11;
        int row = (i - ORIGINAL_COUNT) / 3;
        return i % 3 == 0 ? -7 + row % 3 : i % 3 == 1 ? 7 - row % 3 : (row % 2 == 0 ? -1 : 2);
    }
    static int depth(int i) {
        if (i >= INNER_COUNT) return 3 + 2 * ((i - INNER_COUNT) / 2);
        return i < ORIGINAL_COUNT ? 5 + 6 * (i / 3) : EXTRA_ROWS[(i - ORIGINAL_COUNT) / 3];
    }
    static int height(int i) {
        if (i >= INNER_COUNT) return 1 + (i - INNER_COUNT) % 4;
        return i < ORIGINAL_COUNT ? HEIGHTS[(i + i / 3) % HEIGHTS.length]
                : EXTRA_HEIGHTS[(i - ORIGINAL_COUNT) % EXTRA_HEIGHTS.length];
    }

    private static final class Movement {
        int running;
        boolean swinging;
        int previousSwing;
        long lastNoise = Long.MIN_VALUE, lastStep;
    }

    boolean isCleared() { return cleared; }

    void newSite() {
        reset();
        restore.clear();
        installed.clear();
    }

    void reset() {
        restore.or(opened);
        opened.clear();
        alarm = 0;
        cleared = false;
        supplied.clear();
        movement.clear();
        chain.clear();
        expedition++;
    }

    void read(NBTTagCompound tag) {
        opened = tag.hasKey("OpenedBits") ? BitSet.valueOf(tag.getByteArray("OpenedBits"))
                : BitSet.valueOf(new long[]{tag.getLong("Opened")});
        restore = tag.hasKey("RestoreBits") ? BitSet.valueOf(tag.getByteArray("RestoreBits"))
                : BitSet.valueOf(new long[]{tag.getLong("Restore")});
        installed = BitSet.valueOf(tag.getByteArray("InstalledBits"));
        installed.set(0, ORIGINAL_COUNT);
        alarm = Math.max(0, Math.min(2, tag.getInteger("Alarm")));
        expedition = tag.getInteger("Expedition");
        cleared = tag.getBoolean("Cleared");
        supplied.clear();
        movement.clear();
        chain.clear();
        NBTTagList pending = tag.getTagList("Chain", 10);
        for (int i = 0; i < pending.tagCount(); i++) {
            NBTTagCompound row = pending.getCompoundTagAt(i);
            int index = row.getInteger("Index");
            if (index >= 0 && index < COUNT && !opened.get(index))
                chain.put(index, new Hatch(row.getLong("Due"), Math.max(0, Math.min(CHAIN_HOPS, row.getInteger("Hops")))));
        }
        NBTTagList list = tag.getTagList("Supplied", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            if (row.hasUniqueId("Player")) supplied.add(row.getUniqueId("Player"));
        }
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setByteArray("OpenedBits", opened.toByteArray());
        tag.setByteArray("RestoreBits", restore.toByteArray());
        tag.setByteArray("InstalledBits", installed.toByteArray());
        tag.setInteger("Alarm", alarm);
        tag.setInteger("Expedition", expedition);
        tag.setBoolean("Cleared", cleared);
        NBTTagList pending = new NBTTagList();
        for (Map.Entry<Integer, Hatch> entry : chain.entrySet()) {
            NBTTagCompound row = new NBTTagCompound();
            row.setInteger("Index", entry.getKey());
            row.setLong("Due", entry.getValue().due);
            row.setInteger("Hops", entry.getValue().hops);
            pending.appendTag(row);
        }
        tag.setTag("Chain", pending);
        NBTTagList list = new NBTTagList();
        for (UUID id : supplied) {
            NBTTagCompound row = new NBTTagCompound();
            row.setUniqueId("Player", id);
            list.appendTag(row);
        }
        tag.setTag("Supplied", list);
        return tag;
    }

    private static LairEntranceData data(World world) {
        if (!(world instanceof WorldServer)) return null;
        LairEntranceData d = LairEntranceData.find((WorldServer) world);
        return d != null && d.entrance != null && d.layout == SpiderLairLayout.COCOON_VAULT ? d : null;
    }

    private static AxisAlignedBB bounds(LairEntranceData d) {
        return d.layout.rooms[2].bounds(d).union(d.layout.passages[2].bounds(d));
    }

    private static BlockPos cocoon(LairEntranceData d, int i) {
        return SpiderLairLayout.at(d, x(i), height(i), d.layout.rooms[2].start + depth(i));
    }

    static boolean managed(World world, BlockPos pos) {
        LairEntranceData d = data(world);
        return d != null && bounds(d).contains(new net.minecraft.util.math.Vec3d(pos).addVector(.5, .5, .5));
    }

    private static boolean visitor(LairEntranceData d, EntityPlayer player) {
        return player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                && bounds(d).contains(player.getPositionVector());
    }

    void tick(WorldServer world, LairEntranceData d) {
        long now = world.getTotalWorldTime();
        if (now % 10 == 0) {
            CocoonVisibility.refresh(world, d);
            installExtra(world, d);
        }
        if (cleared) return;
        if (world.getDifficulty() != EnumDifficulty.PEACEFUL) advanceChain(world, d, now);
        if (now % 40 == 0) {
            for (Entity mob : world.getEntitiesWithinAABB(EntityLiving.class, bounds(d).grow(8),
                    e -> e.getEntityData().hasKey(BROOD) && e.getEntityData().getInteger(BROOD) != expedition
                            && Servants.ownerOf(e) == null)) mob.setDead();
        }
        // Restore only previously burst, authored cocoons, never overwrite player blocks.
        if (!restore.isEmpty() && now % 20 == 0) {
            for (int i = restore.nextSetBit(0); i >= 0 && i < COUNT; i = restore.nextSetBit(i + 1)) {
                BlockPos pos = cocoon(d, i);
                if (!world.isBlockLoaded(pos)) continue;
                net.minecraft.block.Block block = world.getBlockState(pos).getBlock();
                if (block == SwampCocoons.BROOD || block == Blocks.AIR
                        && world.setBlockState(pos, SwampCocoons.BROOD.getDefaultState(), 3)) {
                    restore.clear(i);
                    d.markDirty();
                }
            }
        }
        movement.keySet().removeIf(id -> {
            EntityPlayer p = world.getPlayerEntityByUUID(id);
            return p == null || !visitor(d, p);
        });
        for (EntityPlayer player : world.playerEntities) {
            if (!visitor(d, player)) continue;
            if (supplied.add(player.getUniqueID())) {
                ItemStack torch = new ItemStack(Blocks.TORCH);
                player.inventory.addItemStackToInventory(torch);
                if (!torch.isEmpty()) player.dropItem(torch, false);
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.cocoon.guide"), true);
                world.playSound(null, player.getPosition(), SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, .7F, .65F);
                d.markDirty();
            }
            if (world.getDifficulty() == EnumDifficulty.PEACEFUL) continue;
            touchCocoons(world, d, player);
            Movement m = movement.computeIfAbsent(player.getUniqueID(), id -> new Movement());
            // Vanilla sends CPacketAnimation even for a miss in the air. Observe the
            // server arm animation once per cycle; also catch a restarted swing.
            boolean swing = player.isSwingInProgress;
            int frame = player.swingProgressInt;
            if (swing && (!m.swinging || frame < m.previousSwing)) loud(world, d, player);
            m.swinging = swing;
            m.previousSwing = frame;

            double step = Math.hypot(player.posX - player.prevPosX, player.posZ - player.prevPosZ);
            if (player.onGround && player.isSprinting() && !player.isSneaking() && step > .08) {
                if (++m.running >= 20) {
                    m.running = 0;
                    loud(world, d, player);
                }
            } else m.running = 0;
            if (player.onGround && !player.isSneaking() && !player.isSprinting()
                    && !GoblinBrews.softWalk(player) && step > .035 && now - m.lastStep >= 20) {
                m.lastStep = now;
                int closest = nearest(world, d, player, 9);
                if (closest >= 0) SwampCocoons.passageWarning(world, cocoon(d, closest), 2);
            }
        }
    }

    private void installExtra(WorldServer world, LairEntranceData d) {
        if (installed.nextClearBit(ORIGINAL_COUNT) >= COUNT) return;
        boolean changed = false;
        for (int i = installed.nextClearBit(ORIGINAL_COUNT); i < COUNT; i = installed.nextClearBit(i + 1)) {
            BlockPos pos = cocoon(d, i);
            if (!world.isBlockLoaded(pos)) continue;
            if (opened.get(i) || world.getBlockState(pos).getBlock() == SwampCocoons.BROOD) {
                installed.set(i);
                changed = true;
                continue;
            }
            int roof = d.entrance.getY() + d.layout.rooms[2].roof - 1;
            boolean free = true;
            for (int y = pos.getY(); y < roof; y++) {
                BlockPos cell = new BlockPos(pos.getX(), y, pos.getZ());
                net.minecraft.block.Block b = world.getBlockState(cell).getBlock();
                if (d.playerBlocks.contains(cell.toLong()) || (b != Blocks.AIR && b != SwampCocoons.SILK)) {
                    free = false;
                    break;
                }
            }
            if (!free) continue;
            for (int y = roof - 1; y > pos.getY(); y--)
                world.setBlockState(new BlockPos(pos.getX(), y, pos.getZ()), SwampCocoons.SILK.getDefaultState(), 2);
            if (world.setBlockState(pos, SwampCocoons.BROOD.getDefaultState(), 3)) {
                installed.set(i);
                changed = true;
            }
        }
        if (changed) d.markDirty();
    }

    private void advanceChain(WorldServer world, LairEntranceData d, long now) {
        for (Map.Entry<Integer, Hatch> entry : new java.util.ArrayList<>(chain.entrySet())) {
            int i = entry.getKey();
            Hatch hatch = entry.getValue();
            if (hatch.due > now || !world.isBlockLoaded(cocoon(d, i))) continue;
            chain.remove(i);
            burst(world, d, i, hatch.hops);
            d.markDirty();
        }
    }

    private void touchCocoons(WorldServer world, LairEntranceData d, EntityPlayer player) {
        AxisAlignedBB body = player.getEntityBoundingBox();
        for (int i = 0; i < COUNT; i++) {
            if (opened.get(i)) continue;
            BlockPos pos = cocoon(d, i);
            if (!body.intersects(new AxisAlignedBB(pos)) || !world.isBlockLoaded(pos)) continue;
            net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
            if (state.getBlock() != SwampCocoons.BROOD || !body.intersects(state.getBoundingBox(world, pos).offset(pos))) continue;
            if (burst(world, d, i, CHAIN_HOPS)) {
                alarm = 0;
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.cocoon.burst"), true);
                d.markDirty();
            }
        }
    }

    private boolean burst(WorldServer world, LairEntranceData d, int index, int hops) {
        if (opened.get(index)) return false;
        BlockPos origin = cocoon(d, index);
        if (SwampCocoons.burstPassage(world, origin, expedition) == null) return false;
        opened.set(index);
        // Only a successful hatch gets an accent; cascades share the cooldown.
        long now = world.getTotalWorldTime();
        if (now >= nextRuptureCue) {
            nextRuptureCue = now + 60;
            world.playSound(null, origin, LairSoundscape.Scene.CRIMSON_COCOONS.cue(),
                    net.minecraft.util.SoundCategory.AMBIENT, .58F, 1F);
        }
        chain.remove(index);
        // Every rupture shakes its two nearest connected neighbours. A short
        // local cascade is dangerous but never spawns all 190 mobs at once.
        for (int branch = 0; branch < 2 && hops > 0; branch++) {
            int nearest = -1;
            double best = CHAIN_DISTANCE_SQ;
            for (int i = 0; i < COUNT; i++) {
                if (opened.get(i) || chain.containsKey(i)) continue;
                BlockPos candidate = cocoon(d, i);
                double dist = candidate.distanceSq(origin);
                if (dist > best || !world.isBlockLoaded(candidate)
                        || world.getBlockState(candidate).getBlock() != SwampCocoons.BROOD) continue;
                best = dist;
                nearest = i;
            }
            if (nearest < 0) break;
            chain.put(nearest, new Hatch(world.getTotalWorldTime() + CHAIN_DELAY + branch * 2, hops - 1));
            SwampCocoons.passageWarning(world, cocoon(d, nearest), 9);
        }
        d.markDirty();
        return true;
    }

    private int nearest(WorldServer world, LairEntranceData d, EntityPlayer player, double radius) {
        int selected = -1;
        double best = radius * radius;
        for (int i = 0; i < COUNT; i++) {
            if (opened.get(i)) continue;
            BlockPos pos = cocoon(d, i);
            double distance = pos.distanceSq(player.posX, player.posY + 1, player.posZ);
            if (distance > best || !world.isBlockLoaded(pos)
                    || world.getBlockState(pos).getBlock() != SwampCocoons.BROOD) continue;
            best = distance;
            selected = i;
        }
        return selected;
    }

    private void loud(WorldServer world, LairEntranceData d, EntityPlayer player) {
        if (cleared || !visitor(d, player) || world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
        Movement m = movement.computeIfAbsent(player.getUniqueID(), id -> new Movement());
        long now = world.getTotalWorldTime();
        // A placed block/attack also swings the hand. Count the action, not both callbacks.
        if (m.lastNoise != Long.MIN_VALUE && now - m.lastNoise <= 2) return;
        m.lastNoise = now;
        int next = nearest(world, d, player, Double.POSITIVE_INFINITY);
        if (next < 0) return;
        BlockPos pos = cocoon(d, next);
        if (++alarm < 3) {
            SwampCocoons.passageWarning(world, pos, 3 * alarm + 1);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.cocoon.noise", alarm), true);
        } else {
            alarm = 0;
            if (burst(world, d, next, CHAIN_HOPS)) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.cocoon.burst"), true);
            }
        }
        d.markDirty();
    }

    @SubscribeEvent
    public static void jump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer) event.getEntityLiving();
            LairEntranceData d = data(p.world);
            if (d != null) d.cocoonRoom.loud((WorldServer) p.world, d, p);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void place(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof EntityPlayer)) return;
        EntityPlayer p = (EntityPlayer) event.getEntity();
        LairEntranceData d = data(p.world);
        if (d != null) d.cocoonRoom.loud((WorldServer) p.world, d, p);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void breakBlock(BlockEvent.BreakEvent event) {
        EntityPlayer p = event.getPlayer();
        LairEntranceData d = data(p.world);
        if (d != null) d.cocoonRoom.loud((WorldServer) p.world, d, p);
    }

    @SubscribeEvent
    public static void exitButton(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer p = event.getEntityPlayer();
        LairEntranceData d = data(p.world);
        if (d == null || p.isSpectator() || !event.getPos().equals(SpiderLairLayout.at(d, 3, 1, d.layout.gates[2] - 1))
                || p.world.getBlockState(event.getPos()).getBlock() != Blocks.STONE_BUTTON) return;
        // Leave vanilla button activation intact so it visibly presses.
        BlockPos root = SpiderLairLayout.at(d, SpiderLairLayout.gateX(false), 0, d.layout.gates[2]);
        SpiderGateTile gate = SpiderGate.tile(p.world, root);
        if (gate != null) gate.openFor(p);
    }

    static void onExit(WorldServer world, BlockPos gate, EntityPlayer player) {
        LairEntranceData d = data(world);
        if (d == null || d.cocoonRoom.cleared || !gate.equals(SpiderLairLayout.at(d,
                SpiderLairLayout.gateX(false), 0, d.layout.gates[2]))) return;
        d.cocoonRoom.cleared = true;
        d.cocoonRoom.alarm = 0;
        d.cocoonRoom.movement.clear();
        d.cocoonRoom.chain.clear();
        d.wavesStarted |= 1 << 2;
        d.markDirty();
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.cocoon.escaped"), true);
        // The exit is the objective. Do not require killing awakened spiders.
        for (Entity mob : new java.util.ArrayList<>(world.loadedEntityList))
            if (mob instanceof EntityLiving && mob.getEntityData().hasKey(BROOD) && Servants.ownerOf(mob) == null) mob.setDead();
    }

    @javax.annotation.Nullable
    static java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> retaliationRoom(EntityLiving mob) {
        if (!(mob.world instanceof WorldServer) || Servants.ownerOf(mob) != null
                || !mob.getEntityData().hasKey(BROOD)) return null;
        LairEntranceData data = data(mob.world);
        if (data == null || data.cocoonRoom.cleared ||
                mob.getEntityData().getInteger(BROOD) != data.cocoonRoom.expedition) return null;
        AxisAlignedBB bounds = data.layout.rooms[2].bounds(data);
        return bounds.contains(mob.getPositionVector())
                ? target -> target.world == mob.world && bounds.contains(target.getPositionVector()) : null;
    }

    static void tagBrood(EntityLiving mob, int expedition) {
        mob.getEntityData().setInteger(BROOD, expedition);
        mob.enablePersistence();
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent event) {
        Entity e = event.getEntity();
        if (!e.getEntityData().hasKey(BROOD) || !(e.world instanceof WorldServer) || Servants.ownerOf(e) != null) return;
        LairEntranceData d = data(e.world);
        if (d == null || d.cocoonRoom.cleared || e.getEntityData().getInteger(BROOD) != d.cocoonRoom.expedition)
            event.setCanceled(true);
    }
}
