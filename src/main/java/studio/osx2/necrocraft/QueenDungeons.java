package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class QueenDungeons extends WorldSavedData {
    private static final String DATA = "necrocraft_queen_dungeons";
    private static final String REMATCH = "necrocraft.dungeon.rematch.";
    private final Map<BlockPos, Site> byHome = new LinkedHashMap<>();
    private final Map<BlockPos, Site> byRematch = new LinkedHashMap<>();
    private final Set<Long> playerBlocks = new HashSet<>();

    public QueenDungeons(String name) { super(name); }

    private static QueenDungeons get(WorldServer world) {
        QueenDungeons data = (QueenDungeons) world.getPerWorldStorage().getOrLoadData(QueenDungeons.class, DATA);
        if (data == null) {
            data = new QueenDungeons(DATA);
            world.getPerWorldStorage().setData(DATA, data);
        }
        return data;
    }

    static void record(WorldServer world, QueenDungeonBuilder.Plan plan) {
        QueenDungeons data = get(world);
        data.insert(new Site(plan.variant, plan.entry, plan.home, plan.rematch, plan.bounds, plan.arena));
        data.markDirty();
    }

    private void insert(Site site) {
        byHome.put(site.home, site);
        byRematch.put(site.rematch, site);
    }

    static Iterable<Site> sites(WorldServer world) {
        return get(world).byHome.values();
    }

    static boolean intersectsExisting(WorldServer world, AxisAlignedBB bounds) {
        return LairEntranceData.intersectsExisting(world, bounds) || intersectsThemed(world, bounds);
    }

    static boolean intersectsThemed(WorldServer world, AxisAlignedBB bounds) {
        for (Site site : sites(world)) if (site.bounds.intersects(bounds)) return true;
        return false;
    }

    static boolean contains(WorldServer world, BlockPos pos) { return get(world).contains(pos); }

    private boolean contains(BlockPos pos) {
        for (Site site : byHome.values()) {
            AxisAlignedBB box = site.bounds;
            if (pos.getX() >= box.minX && pos.getX() < box.maxX && pos.getY() >= box.minY && pos.getY() < box.maxY
                    && pos.getZ() >= box.minZ && pos.getZ() < box.maxZ) return true;
        }
        return false;
    }

    static boolean protectedAt(WorldServer world, BlockPos pos) {
        QueenDungeons data = get(world);
        return data.contains(pos) && !data.playerBlocks.contains(pos.toLong());
    }

    static void trackPlacement(WorldServer world, BlockPos pos) {
        QueenDungeons data = get(world);
        if (data.contains(pos) && data.playerBlocks.add(pos.toLong())) data.markDirty();
    }

    static void forgetPlacement(WorldServer world, BlockPos pos) {
        QueenDungeons data = get(world);
        if (data.playerBlocks.remove(pos.toLong())) data.markDirty();
    }

    @Nullable
    static AxisAlignedBB arena(WorldServer world, BlockPos home) {
        Site site = get(world).byHome.get(home);
        return site == null ? null : site.arena;
    }

    static boolean defeated(WorldServer world, BlockPos home, UUID queen) {
        QueenDungeons data = get(world);
        Site site = data.byHome.get(home);
        if (site == null || site.defeated || !queen.equals(site.queen)) return false;
        site.defeated = true;
        site.queen = null;
        data.markDirty();
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.playerEntities.isEmpty() || event.world.getTotalWorldTime() % 20 != 0
                || event.world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
        WorldServer world = (WorldServer) event.world;
        QueenDungeons data = get(world);
        for (Site site : data.byHome.values()) {
            if (site.defeated || site.queen != null && world.getEntityFromUuid(site.queen) != null) continue;
            for (Entity player : world.playerEntities) {
                if (player instanceof EntityPlayerMP && canFight((EntityPlayerMP) player) && contains(site.arena, player)) {
                    data.spawn(world, site);
                    break;
                }
            }
        }
    }

    private boolean spawn(WorldServer world, Site site) {
        BlockPos home = site.home;
        if (!world.isAreaLoaded(home.add(-3, -1, -3), home.add(3, 4, 3))
                || !ServantAi.safeGround(world, home)
                || site.queen != null && world.getEntityFromUuid(site.queen) != null) return false;
        EntitySpiderQueen queen = new EntitySpiderQueen(world);
        queen.setDungeonHome(home, site.variant);
        if (!Servants.hasRoom(queen, world, queen.getEntityBoundingBox()) || !world.spawnEntity(queen)) return false;
        site.queen = queen.getUniqueID();
        site.defeated = false;
        markDirty();
        return true;
    }

    @SubscribeEvent
    public static void rematch(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || event.getHand() != EnumHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || event.getWorld().getBlockState(event.getPos()).getBlock() != Blocks.GLOWSTONE) return;
        WorldServer world = (WorldServer) event.getWorld();
        QueenDungeons data = get(world);
        Site site = data.byRematch.get(event.getPos());
        if (site == null || !site.defeated) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (!canFight(player) || world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            tell(player, "survival");
        } else if (!LairPortals.loadExistingArea(world, site.home, 4) || !data.spawn(world, site)) {
            tell(player, "blocked");
        } else {
            BlockPos marker = event.getPos();
            world.spawnParticle(EnumParticleTypes.SPELL_WITCH, marker.getX() + .5, marker.getY() + 1.25,
                    marker.getZ() + .5, 24, .45, .35, .45, .05);
            world.playSound(null, marker, SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.BLOCKS, 1, .8F);
            tell(player, "started");
        }
    }

    private static boolean canFight(EntityPlayerMP player) {
        return player.isEntityAlive() && !player.isCreative() && !player.isSpectator();
    }

    private static boolean contains(AxisAlignedBB box, Entity entity) {
        return entity.posX >= box.minX && entity.posX < box.maxX && entity.posY >= box.minY && entity.posY < box.maxY
                && entity.posZ >= box.minZ && entity.posZ < box.maxZ;
    }

    private static void tell(EntityPlayerMP player, String key) {
        player.sendStatusMessage(new TextComponentTranslation(REMATCH + key), true);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        byHome.clear();
        byRematch.clear();
        playerBlocks.clear();
        NBTTagList cover = nbt.getTagList("PlayerBlocks", Constants.NBT.TAG_LONG);
        for (int i = 0; i < cover.tagCount(); i++) playerBlocks.add(((NBTTagLong) cover.get(i)).getLong());
        NBTTagList list = nbt.getTagList("Sites", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            QueenVariant variant = QueenVariant.byId(row.getString("Variant"));
            if (variant == null) continue;
            AxisAlignedBB bounds = box(row.getCompoundTag("Bounds"));
            AxisAlignedBB arena = box(row.getCompoundTag("Arena"));
            if (bounds == null || arena == null) continue;
            Site site = new Site(variant, BlockPos.fromLong(row.getLong("Entry")), BlockPos.fromLong(row.getLong("Home")),
                    BlockPos.fromLong(row.getLong("Rematch")), bounds, arena);
            site.defeated = row.getBoolean("Defeated");
            if (!site.defeated && row.hasUniqueId("Queen")) site.queen = row.getUniqueId("Queen");
            insert(site);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (Site site : byHome.values()) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("Variant", site.variant.id);
            row.setLong("Entry", site.entry.toLong());
            row.setLong("Home", site.home.toLong());
            row.setLong("Rematch", site.rematch.toLong());
            row.setTag("Bounds", box(site.bounds));
            row.setTag("Arena", box(site.arena));
            row.setBoolean("Defeated", site.defeated);
            if (site.queen != null) row.setUniqueId("Queen", site.queen);
            list.appendTag(row);
        }
        NBTTagList cover = new NBTTagList();
        for (long pos : playerBlocks) cover.appendTag(new NBTTagLong(pos));
        nbt.setTag("PlayerBlocks", cover);
        nbt.setTag("Sites", list);
        return nbt;
    }

    @Nullable
    private static AxisAlignedBB box(NBTTagCompound nbt) {
        double x0 = nbt.getDouble("X0"), y0 = nbt.getDouble("Y0"), z0 = nbt.getDouble("Z0");
        double x1 = nbt.getDouble("X1"), y1 = nbt.getDouble("Y1"), z1 = nbt.getDouble("Z1");
        return x0 < x1 && y0 < y1 && z0 < z1 ? new AxisAlignedBB(x0, y0, z0, x1, y1, z1) : null;
    }

    private static NBTTagCompound box(AxisAlignedBB box) {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setDouble("X0", box.minX);
        nbt.setDouble("Y0", box.minY);
        nbt.setDouble("Z0", box.minZ);
        nbt.setDouble("X1", box.maxX);
        nbt.setDouble("Y1", box.maxY);
        nbt.setDouble("Z1", box.maxZ);
        return nbt;
    }

    static final class Site {
        final QueenVariant variant;
        final BlockPos entry, home, rematch;
        final AxisAlignedBB bounds, arena;
        @Nullable UUID queen;
        boolean defeated;

        Site(QueenVariant variant, BlockPos entry, BlockPos home, BlockPos rematch, AxisAlignedBB bounds, AxisAlignedBB arena) {
            this.variant = variant;
            this.entry = entry;
            this.home = home;
            this.rematch = rematch;
            this.bounds = bounds;
            this.arena = arena;
        }
    }
}
