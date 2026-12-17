package studio.osx2.necrocraft;
import net.minecraft.entity.EntityLiving;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class QueenDungeons extends WorldSavedData {
    // Keep both guardians available for command testing while their placements are undecided.
    static final boolean PLACE_NEW_SPIDERS = false;
    private static final String DATA = "necrocraft_queen_dungeons";
    private static final String REMATCH = "necrocraft.dungeon.rematch.";
    private static final String ROOM = "necrocraft.dungeon.room.";
    private static final String ABYSS_LIGHT = "necrocraft.abyss_light.";
    private static final String BOULDER = "necrocraft.abyss_boulder.";
    static final String ROOM_GATE = "NecroQueenDungeonRoomGate";
    static final String RETALIATION_HATCH = "NecroQueenDungeonFixtureHatch";
    private static final int ROOM_COUNT = 4;
    private static final int RETRIES = 5;
    private static final RoomEncounter[] NO_ROOMS = new RoomEncounter[0];
    private final Map<BlockPos, Site> byHome = new LinkedHashMap<>();
    private final Map<BlockPos, Site> byRematch = new LinkedHashMap<>();
    private final Map<BlockPos, Site> byGate = new LinkedHashMap<>();
    private final Set<Long> playerBlocks = new HashSet<>();
    private final Set<Long> abyssTorches = new HashSet<>();
    private final Map<UUID, Set<BlockPos>> hintedRooms = new LinkedHashMap<>();
    private final Map<UUID, Set<BlockPos>> readRiddles = new LinkedHashMap<>();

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
        RoomEncounter[] rooms = new RoomEncounter[plan.rooms.length];
        for (int i = 0; i < rooms.length; i++) {
            QueenDungeonBuilder.Room room = plan.rooms[i];
            rooms[i] = new RoomEncounter(i + 1, room.bounds, room.gate, room.spawns);
        }
        Site site = new Site(plan.variant, plan.entry, plan.home, plan.rematch,
                plan.lobbyBounds == null ? plan.bounds : plan.bounds.union(plan.lobbyBounds), plan.arena, rooms);
        site.lobby = plan.lobby;
        if (plan.voidFive) site.voidWing = new VoidWing(site.entry, site.facing(), null);
        site.echoEntry=plan.echoEntry;
        site.echoCenter=plan.echoCenter;
        site.pump = plan.pump;
        site.gallery = plan.gallery;
        site.ossuary = plan.ossuary;
        site.overflow = plan.overflow;
        site.respite = plan.respite;
        site.plagueArena = plan.plagueArena;
        if (site.variant == QueenVariant.ABYSS) {
            site.abyssLight = new AbyssLightRoom(site.finalRoom().gate, site.facing(), 0, site.wideAbyss());
            if (site.wideAbyss()) site.abyssLight.defense=new AbyssGeneratorDefense(site.abyssLight);
            int rock = Math.floorMod(Long.hashCode(world.getSeed() ^ site.home.toLong()), AbyssBoulderRoom.ROCKS.length);
            site.boulders = new AbyssBoulderRoom(site.boulderEncounter().gate, site.facing(), rock, 0, site.wideAbyss());
            if (plan.abyssFoyer != null) {
                site.abyssFoyer = new RoomEncounter(1, plan.abyssFoyer.bounds, plan.abyssFoyer.gate, plan.abyssFoyer.spawns);
                site.abyssFoyer.guardian = AbyssGuardian.HOOK;
                for (int i = 0; i < rooms.length; i++) rooms[i].guardian = ABYSS_ROOM_GUARDIANS[i];
                site.setupAbyssPuzzles();
            }
        }
        site.initWaves(null);
        data.insert(site);
        data.markDirty();
    }

    private void insert(Site site) {
        if (site.variant==QueenVariant.ABYSS && site.abyssLight!=null) site.arenaLights=new AbyssArenaLights(site);
        byHome.put(site.home, site);
        byRematch.put(site.rematch, site);
        for (RoomEncounter room : site.rooms) byGate.put(room.gate, site);
        if (site.abyssFoyer != null) byGate.put(site.abyssFoyer.gate, site);
        if (site.pump!=null) byGate.put(foyerGate(site),site);
    }

    static Iterable<Site> sites(WorldServer world) {
        return get(world).byHome.values();
    }

    @Nullable
    static Site nearest(WorldServer world, EntityPlayerMP player, QueenVariant variant) {
        return nearest(world, player, variant, false);
    }

    @Nullable
    static Site nearestExpanded(WorldServer world, EntityPlayerMP player, QueenVariant variant) {
        return nearest(world, player, variant, true);
    }

    static boolean hasRoomsAt(WorldServer world, BlockPos entry) {
        for (Site site : sites(world)) if (site.hasRoute() && site.arrival().equals(entry)) return true;
        return false;
    }

    @Nullable
    private static Site nearest(WorldServer world, EntityPlayerMP player, QueenVariant variant, boolean expandedOnly) {
        Site nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (Site site : sites(world)) {
            if (site.variant != variant || expandedOnly && !site.hasRoute()) continue;
            // New portals no longer lead to the old lairs that hang in the sky.
            if (expandedOnly && QueenDungeonBuilder.buries(world) && site.lobby == null) continue;
            double candidate = player.getDistanceSqToCenter(site.entry);
            if (candidate < distance) {
                distance = candidate;
                nearest = site;
            }
        }
        return nearest;
    }

    private static BlockPos foyerGate(Site site) {
        return site.pump.origin.offset(site.pump.forward.getOpposite())
                .offset(site.pump.forward.rotateY(),SpiderLairLayout.gateX(false)).up();
    }

    static boolean canPass(WorldServer world, BlockPos gateRoot, EntityPlayer player) {
        if (player.isSpectator()) return true;
        Site site = get(world).byGate.get(gateRoot);
        if (site == null) return true;
        if (site.abyssPuzzles!=null && site.abyssFoyer.gate.equals(gateRoot)
                && !site.abyssPuzzles.sealsReady() && !player.isCreative()) {
            AbyssRoomPuzzles.say(player,site.abyssPuzzles.expanded()?"foyer_hint_sequence":"foyer_hint");
            return false;
        }
        if (site.abyssFoyer != null && !player.isCreative() && world.getDifficulty() != EnumDifficulty.PEACEFUL) {
            if (!site.abyssFoyer.cleared) {
                player.sendStatusMessage(new TextComponentTranslation(ROOM + "blocked"), true);
                return false;
            }
            if (site.abyssFoyer.gate.equals(gateRoot)) return true;
        }
        if (site.abyssPuzzles!=null) {
            if (site.rooms[AbyssRoomPuzzles.MIRROR_HALL].gate.equals(gateRoot) && !site.abyssPuzzles.beamSolved) {
                AbyssRoomPuzzles.say(player,"beam_hint");
                return false;
            }
            if (site.boulderEncounter().gate.equals(gateRoot) && site.boulderEncounter().cleared && !site.abyssPuzzles.runeSolved()) {
                AbyssRoomPuzzles.say(player,"rune_hint");
                return false;
            }
        }
        if (site.pump!=null && foyerGate(site).equals(gateRoot)) {
            if (player.isCreative() || world.getDifficulty()==EnumDifficulty.PEACEFUL || site.waves==null || site.waves[0].done()) return true;
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.plague.wave_wait"),true);
            return false;
        }
        if (site.abyssLight != null && site.finalRoom().gate.equals(gateRoot) && !site.abyssLight.complete()) {
            AbyssGeneratorDefense defense=site.abyssLight.defense;
            if (defense!=null) {
                if (defense.running) defense.report(player,world.getTotalWorldTime());
                else defense.repairNotice(player);
                return false;
            }
            player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT + "locked",
                    site.abyssLight.running(), AbyssLightRoom.GENERATORS), true);
            return false;
        }
        if (site.boulders != null && site.boulderEncounter().gate.equals(gateRoot) && !site.boulderEncounter().cleared
                && !player.isCreative() && world.getDifficulty() != EnumDifficulty.PEACEFUL) {
            String hint = site.boulderEncounter().started ? "fight" : site.boulders.seen() ? "reveal" : "hint";
            player.sendStatusMessage(new TextComponentTranslation(BOULDER + hint), true);
            return false;
        }
        if (site.ossuary != null && site.rooms[2].gate.equals(gateRoot) && !site.ossuary.complete()) {
            if (get(world).readRiddles.computeIfAbsent(player.getUniqueID(),id->new HashSet<>()).add(gateRoot)) {
                BestiaryProgressNetwork.sendTale(player,"necrocraft.notice.inscription",site.ossuary.riddle());
            }
            return false;
        }
        if (site.overflow != null && site.rooms[3].gate.equals(gateRoot) && !site.overflow.complete()) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.overflow.hint"),true);
            return false;
        }
        if (player.isCreative()) return true;
        if (site.pump != null && !site.rooms[0].cleared) {
            player.sendStatusMessage(new TextComponentTranslation(site.puzzleDone(0)?"necrocraft.plague.wave_wait":
                    site.pump.branched?"necrocraft.pump.trace":"necrocraft.pump.locked"),true);
            return false;
        }
        if (site.ossuary != null && site.rooms[2].gate.equals(gateRoot) && !site.ossuary.cleared()) {
            if(site.rooms[1].cleared && world.getDifficulty()==EnumDifficulty.PEACEFUL && site.ossuary.tickFight(world)) {
                site.rooms[2].cleared=site.ossuary.cleared(); get(world).markDirty(); return site.rooms[2].cleared;
            }
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.guardian"),true);
            return false;
        }
        if (site.gallery != null && site.rooms[1].gate.equals(gateRoot) && !site.gallery.cleared()) {
            if(site.gallery.complete() && world.getDifficulty()==EnumDifficulty.PEACEFUL) {
                if(site.gallery.tickFight(world)) get(world).markDirty();
                site.rooms[1].cleared=site.gallery.cleared();
                return site.rooms[1].cleared;
            }
            player.sendStatusMessage(site.gallery.complete()?new TextComponentTranslation("necrocraft.gallery.parasites")
                    :new TextComponentTranslation("necrocraft.gallery.progress",site.gallery.progress(),site.gallery.lanes),true);
            return false;
        }
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) return true;
        for (RoomEncounter room : site.rooms) {
            if (!room.cleared) {
                player.sendStatusMessage(new TextComponentTranslation(ROOM + "blocked"), true);
                return false;
            }
            if (room.gate.equals(gateRoot)) return true;
        }
        return true;
    }

    static boolean puzzleGateOpen(WorldServer world, BlockPos pos) {
        Site site = get(world).byGate.get(pos);
        return site != null && (site.pump!=null && site.waves!=null && foyerGate(site).equals(pos) && site.waves[0].done()
                || site.abyssPuzzles!=null && site.rooms[AbyssRoomPuzzles.MIRROR_HALL].gate.equals(pos)
                        && site.abyssPuzzles.beamSolved && site.rooms[AbyssRoomPuzzles.MIRROR_HALL].cleared
                || site.abyssPuzzles!=null && site.boulderEncounter().gate.equals(pos)
                        && site.boulderEncounter().cleared && site.abyssPuzzles.runeSolved()
                || site.abyssLight != null && site.finalRoom().gate.equals(pos) && site.abyssLight.complete()
                || site.pump != null && site.rooms[0].gate.equals(pos) && site.rooms[0].cleared
                || site.gallery != null && site.rooms[1].gate.equals(pos) && site.rooms[1].cleared
                || site.ossuary != null && site.rooms[2].gate.equals(pos) && site.rooms[2].cleared
                || site.overflow != null && site.rooms[3].gate.equals(pos) && site.rooms[3].cleared);
    }

    static void useOverflow(WorldServer world, BlockPos pos, EntityPlayer player) {
        QueenDungeons data=get(world);
        for (Site site:data.byHome.values()) {
            PlagueOverflow room=site.overflow;
            if (room==null || !room.latch().equals(pos)) continue;
            if (!site.rooms[2].cleared) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.overflow.wait"),true);
                return;
            }
            if (!room.complete() && !room.canStop(world.getTotalWorldTime())) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.overflow.pressure"),true);
                return;
            }
            if (room.stop()) {
                site.rooms[3].cleared=site.waveDone(3);
                data.markDirty();
                world.playSound(null,pos,SoundEvents.BLOCK_IRON_DOOR_CLOSE,SoundCategory.BLOCKS,1,.8F);
                for (EntityPlayer nearby:world.playerEntities) if (contains(site.rooms[3].nearby,nearby))
                    nearby.sendStatusMessage(new TextComponentTranslation(site.waveDone(3)?"necrocraft.overflow.open":"necrocraft.plague.wave_wait"),true);
            }
            return;
        }
    }

    static boolean useOssuary(WorldServer world, BlockPos pos, EntityPlayer player) {
        QueenDungeons data=get(world);
        for (Site site:data.byHome.values()) {
            PlagueOssuary room=site.ossuary;
            if (room==null) continue;
            int i=room.index(pos);
            if (i<0) continue;
            if (!site.rooms[1].cleared) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.wait"),true);
                return true;
            }
            if (room.revealed(i) && !player.isSneaking()) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.reveal",room.progress()),true);
                return true;
            }
            switch (room.touch(i)) {
                case REVEALED:
                    data.markDirty();
                    room.apply(world);
                    world.playSound(null,pos,SoundEvents.BLOCK_STONE_BREAK,SoundCategory.BLOCKS,.8F,.7F);
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.reveal",room.progress()),true);
                    break;
                case MATCH:
                    site.rooms[2].cleared=room.cleared() && site.waveDone(2);
                    data.markDirty();
                    room.apply(world);
                    world.playSound(null,pos,SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,1,1);
                    for (EntityPlayer nearby:world.playerEntities) if (contains(site.rooms[2].bounds,nearby)) {
                        nearby.sendStatusMessage(new TextComponentTranslation(site.rooms[2].cleared ? "necrocraft.ossuary.open" :
                                room.complete() ? "necrocraft.ossuary.guardian" : "necrocraft.ossuary.progress",room.progress()),true);
                    }
                    break;
                case WRONG:
                    world.playSound(null,pos,SoundEvents.BLOCK_NOTE_BASS,SoundCategory.BLOCKS,.55F,.7F);
                    if (room.penalizeMistake()) {
                        room.apply(world);
                        data.markDirty();
                        player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.reset"),true);
                    } else player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.wrong",room.progress()),true);
                    break;
                default:
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.progress",room.progress()),true);
            }
            return true;
        }
        return false;
    }

    static void useGallery(WorldServer world, BlockPos pos, EntityPlayer player) {
        QueenDungeons data = get(world);
        for (Site site : data.byHome.values()) {
            PlagueGallery gallery = site.gallery;
            if (gallery == null) continue;
            int index = gallery.index(pos);
            if (index < 0) continue;
            PlagueGallery.Touch touch = !site.rooms[0].cleared || gallery.complete() ? PlagueGallery.Touch.IGNORED : gallery.touch(index);
            if (touch == PlagueGallery.Touch.IGNORED) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.progress",gallery.progress(),gallery.lanes),true);
                return;
            }
            if (touch == PlagueGallery.Touch.WRONG_ORDER) {
                // The tethers pull tight again and the cocoon bursts like a decoy.
                gallery.resetProgress();
                gallery.retighten(world);
                data.markDirty();
                boolean burst = site.waves != null && canFight(player)
                        && site.waves[PlagueSpiderWave.Kind.GALLERY.ordinal()].hatch(world, site.home, pos);
                world.playSound(null, pos, SoundEvents.BLOCK_TRIPWIRE_ATTACH, SoundCategory.BLOCKS, .9F, .6F);
                player.sendStatusMessage(new TextComponentTranslation(burst ? "necrocraft.gallery.order_hatched"
                        : "necrocraft.gallery.order_wrong"), true);
                return;
            }
            data.markDirty();
            boolean hatched=site.waves!=null && gallery.trap(index) && canFight(player)
                    && site.waves[PlagueSpiderWave.Kind.GALLERY.ordinal()].hatch(world,site.home,pos);
            world.playSound(null,pos,gallery.active(index) ? SoundEvents.BLOCK_TRIPWIRE_DETACH : SoundEvents.BLOCK_CLOTH_BREAK,
                    SoundCategory.BLOCKS,.8F,1.05F);
            if (gallery.active(index)) {
                gallery.released(world.getTotalWorldTime());
                for (EntityPlayer nearby : world.playerEntities) if (contains(site.rooms[1].bounds,nearby)) {
                    nearby.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.progress",gallery.progress(),gallery.lanes),true);
                }
            } else player.sendStatusMessage(new TextComponentTranslation(hatched?"necrocraft.gallery.hatched":"necrocraft.gallery.decoy"),true);
            gallery.apply(world);
            if (gallery.tickFight(world)) data.markDirty();
            site.rooms[1].cleared=gallery.cleared() && site.waveDone(1);
            if(gallery.complete() && !site.rooms[1].cleared) for(EntityPlayer nearby:world.playerEntities)
                if(gallery.inside(nearby)) nearby.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.parasites"),true);
            return;
        }
    }

    static boolean usePumpValve(WorldServer world, BlockPos pos, EntityPlayer player, PumpValveTile tile) {
        QueenDungeons data = get(world);
        for (Site site : data.byHome.values()) {
            if (site.pump == null) continue;
            PlaguePumpRoom pump = site.pump;
            int index = pump.valveAt(pos);
            if (index < 0) continue;
            if (pump.begin(index, world.getTotalWorldTime())) {
                tile.startTurn(pump.pendingPose(), pump.finish);
                data.markDirty();
            } else {
                String key = pump.pending >= 0 ? "turning" : pump.bank(index) > pump.stage
                        ? (pump.branched ? "trace" : "first") : "done";
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.pump." + key), true);
            }
            return true;
        }
        return false;
    }

    static void finishPump(WorldServer world, BlockPos pos) {
        QueenDungeons data = get(world);
        for (Site site : data.byHome.values()) {
            if (site.pump != null && site.pump.valveAt(pos) >= 0) data.updatePump(world, site);
        }
    }

    private void updatePump(WorldServer world, Site site) {
        PlaguePumpRoom pump = site.pump;
        int previous = pump.stage, turned = pump.pending;
        if (pump.advance(world.getTotalWorldTime())) {
            markDirty();
            BlockPos valve = pump.valve(turned);
            if (world.isBlockLoaded(valve)) world.playSound(null, valve, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, .7F, .53F);
            String key = pump.stage == previous ? (pump.isClosed(pump.target(previous) ^ 1) ? "relief" : "trace")
                    : pump.stage == PlaguePumpRoom.COMPLETE ? "open" : pump.branched ? "drained_branch" : "drained";
            for (EntityPlayer player : world.playerEntities) {
                if (!player.isSpectator() && contains(site.rooms[0].bounds, player)) {
                    player.sendStatusMessage(new TextComponentTranslation("open".equals(key) && !site.waveDone(0)
                            ? "necrocraft.plague.wave_wait" : "necrocraft.pump." + key), true);
                }
            }
        }
        for (BlockPos valve : pump.spurting(world.getTotalWorldTime())) {
            world.spawnParticle(EnumParticleTypes.SLIME, valve.getX() + .5, valve.getY() + .5, valve.getZ() + .5, 18, .5, .35, .5, .05);
            world.playSound(null, valve, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, .4F, 1.6F);
            for (EntityPlayer player : world.playerEntities) {
                if (player.isSpectator() || player.isCreative() || player.getDistanceSqToCenter(valve) > 9) continue;
                player.attackEntityFrom(DamageSource.MAGIC, 2F);
            }
        }
        if (pump.burst(world.getTotalWorldTime())) {
            markDirty();
            BlockPos valve = pump.valve(pump.lastBurstValve());
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, valve.getX() + .5, valve.getY() + .6, valve.getZ() + .5, 24, .5, .4, .5, .08);
            world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, valve.getX() + .5, valve.getY() + .6, valve.getZ() + .5, 16, .6, .4, .6, .2);
            world.playSound(null, valve, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, .6F, 1.4F);
            for (EntityPlayer player : world.playerEntities) {
                if (player.isSpectator() || !contains(site.rooms[0].bounds, player)) continue;
                if (!player.isCreative() && player.getDistanceSqToCenter(valve) < 49) player.attackEntityFrom(DamageSource.MAGIC, 3F);
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.pump.burst"), true);
            }
        }
        pump.apply(world);
        RoomEncounter room = site.rooms[0];
        if (pump.stage == PlaguePumpRoom.COMPLETE && site.waveDone(0) && !room.cleared) {
            room.cleared = true;
            markDirty();
            if (world.isBlockLoaded(room.gate)) world.playSound(null, room.gate, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1, .9F);
        }
    }

    static boolean intersectsExisting(WorldServer world, AxisAlignedBB bounds) {
        return LairEntranceData.intersectsExisting(world, bounds) || intersectsThemed(world, bounds);
    }

    static boolean intersectsThemed(WorldServer world, AxisAlignedBB bounds) {
        for (Site site : sites(world)) if (site.bounds.intersects(bounds)
                || site.selectionHall!=null && site.selectionHall.bounds().intersects(bounds)
                || site.mirrorHall!=null && site.mirrorHall.bounds().intersects(bounds)) return true;
        return false;
    }

    static boolean contains(WorldServer world, BlockPos pos) {
        return get(world).contains(pos);
    }

    static boolean insideAbyss(WorldServer world, BlockPos pos) {
        for (Site site : sites(world)) {
            if (site.variant == QueenVariant.ABYSS && site.bounds.contains(new net.minecraft.util.math.Vec3d(pos).addVector(.5,.5,.5)))
                return true;
        }
        return false;
    }

    /**
     * The Grey lair is lit everywhere. The black fog belongs to one place only, the generator hall until its generator
     * runs; the Queen's own power cuts during the fight bring it into the arena for as long as they last.
     */
    static boolean abyssDarkAt(WorldServer world, EntityPlayer player) {
        for (Site site : sites(world)) {
            if (site.variant != QueenVariant.ABYSS || site.defeated) continue;
            if (site.arenaLights != null && site.arenaLights.outage() && contains(site.arena, player)) return true;
            if (site.abyssLight != null && !site.abyssLight.complete() && site.rooms.length > 0
                    && contains(site.finalRoom().bounds, player)) return true;
        }
        return false;
    }

    static boolean isGreyOrGreen(WorldServer world, BlockPos home) {
        Site site=get(world).byHome.get(home);
        return site!=null && (site.variant==QueenVariant.ABYSS || site.variant==QueenVariant.PLAGUE);
    }

    static boolean hasCocoonSite(WorldServer world, BlockPos home) { return get(world).byHome.containsKey(home); }

    private boolean contains(BlockPos pos) {
        for (Site site : byHome.values()) {
            if (inTrialHall(site,pos)) return true;
            AxisAlignedBB box = site.bounds;
            if (pos.getX() >= box.minX && pos.getX() < box.maxX && pos.getY() >= box.minY && pos.getY() < box.maxY
                    && pos.getZ() >= box.minZ && pos.getZ() < box.maxZ) return true;
        }
        return false;
    }

    static boolean isPlayerBlock(WorldServer world,BlockPos pos) {return get(world).playerBlocks.contains(pos.toLong());}

    static boolean protectedAt(WorldServer world, BlockPos pos) {
        QueenDungeons data = get(world);
        return data.contains(pos) && !data.playerBlocks.contains(pos.toLong());
    }

    static boolean reservedEchoAir(WorldServer world, BlockPos pos) {
        for (Site site : sites(world)) if (inTrialHall(site,pos)
                || site.echoCenter!=null && site.echoEntry!=null && EntityEchoVault.reserved(site,pos)) return true;
        return false;
    }

    private static boolean inTrialHall(Site site,BlockPos pos) {
        return site.selectionHall!=null && site.selectionHall.contains(pos) || site.mirrorHall!=null && site.mirrorHall.contains(pos);
    }

    static void trackPlacement(WorldServer world, BlockPos pos) {
        QueenDungeons data = get(world);
        if (!data.contains(pos)) return;
        boolean changed = data.playerBlocks.add(pos.toLong());
        if (world.getBlockState(pos).getBlock() == Blocks.TORCH && insideAbyss(world, pos)) {
            HeldTorchLight.placedInAbyss(world, pos);
            changed |= data.abyssTorches.add(pos.toLong());
        }
        if (changed) data.markDirty();
    }

    static void forgetPlacement(WorldServer world, BlockPos pos) {
        QueenDungeons data = get(world);
        if (data.playerBlocks.remove(pos.toLong()) | data.abyssTorches.remove(pos.toLong())) data.markDirty();
    }

    static boolean nearAbyssTorch(WorldServer world, EntityPlayer player) {
        QueenDungeons data = get(world);
        for (Iterator<Long> it = data.abyssTorches.iterator(); it.hasNext();) {
            BlockPos torch = BlockPos.fromLong(it.next());
            if (player.getDistanceSqToCenter(torch) > 225 || !world.isBlockLoaded(torch, false)) continue;
            if (HeldTorchLight.isPlacedTorch(world.getBlockState(torch).getBlock())) {
                Vec3d flame = new Vec3d(torch).addVector(.5, .65, .5);
                if (world.rayTraceBlocks(player.getPositionEyes(1), flame, false, true, false) == null) return true;
                continue;
            }
            it.remove();
            data.markDirty();
        }
        return false;
    }

    @Nullable
    static AxisAlignedBB arena(WorldServer world, BlockPos home) {
        Site site = get(world).byHome.get(home);
        return site == null ? null : site.arena;
    }

    static PlagueArena plagueArena(WorldServer world, BlockPos home) {
        Site site=get(world).byHome.get(home);
        return site==null ? null : site.plagueArena;
    }

    static boolean plaguePit(WorldServer world,BlockPos pos) {
        for (Site site:sites(world)) if (site.plagueArena!=null && site.plagueArena.pit(pos)) return true;
        return false;
    }

    static boolean plagueOverflow(WorldServer world, BlockPos pos) {
        for (Site site : sites(world)) if (site.overflow != null && site.overflow.contains(pos)) return true;
        return false;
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

    static boolean completeMirror(WorldServer world, Site site) {
        if (!site.defeated || site.mirrorDone || site.variant != QueenVariant.VOID) return false;
        site.mirrorDone = true;
        get(world).markDirty();
        return true;
    }

    static void pressEcho(WorldServer world, Site site, EntityPlayerMP player, int seal) {
        int previous=site.echoStep;
        if (previous==EchoVaultSequence.COMPLETE) { EntityEchoVault.tell(player,"cleared"); return; }
        site.echoPrevious=previous;
        site.echoStep=EchoVaultSequence.press(previous,seal);
        site.echoPulse=world.getTotalWorldTime();
        get(world).markDirty();
        if (site.echoStep==EchoVaultSequence.COMPLETE) {
            EntityEchoVault.tell(player,"complete");
        } else if (site.echoStep>previous) EntityEchoVault.tell(player,"progress",site.echoStep,EchoVaultSequence.COMPLETE);
        else EntityEchoVault.tell(player,"wrong");
    }

    static void completeSelection(WorldServer world, Site site) {
        if(site.selectionDone) return;
        site.selectionDone=true;
        get(world).markDirty();
    }

    static void enterTrial(WorldServer w,Site site,EntityPlayerMP player,boolean mirror) {
        if(!TrialHall.eligible(player) || (mirror?!site.defeated:site.echoCenter==null || site.echoStep!=EchoVaultSequence.COMPLETE)) return;
        TrialHall hall=mirror?site.mirrorHall:site.selectionHall;
        if(hall==null) {
            hall=TrialHall.build(w,mirror?site.home:site.echoCenter,mirror);
            if(hall==null) {EntityEchoVault.tell(player,"trial_hall_blocked");return;}
            if(mirror) site.mirrorHall=hall; else site.selectionHall=hall;
            get(w).markDirty();
        }
        hall.enter(w,site,player);
    }

    static void completeExchange(WorldServer world,Site site) {
        site.exchangeDone=true;
        site.exchangePulse=world.getTotalWorldTime();
        get(world).markDirty();
    }

    static boolean tracksVoidGuardian(WorldServer world, EntityVoidGuardian guardian) {
        for (Site site : get(world).byHome.values())
            if (site.voidWing != null && contains(site.bounds, guardian)
                    && VoidGuardianEncounter.tracks(site.voidWing, guardian.getUniqueID())) return true;
        return false;
    }

    static boolean tracksQueen(WorldServer world, BlockPos home, UUID id) {
        Site site = get(world).byHome.get(home);
        return site != null && !site.defeated && id.equals(site.queen);
    }

    static void voidGuardianDead(WorldServer w,EntityVoidGuardian guardian){
        QueenDungeons data=get(w);
        for(Site site:data.byHome.values())
            if(site.voidWing!=null && VoidGuardianEncounter.defeated(site.voidWing,guardian.getUniqueID())){
                data.markDirty();
                break;
            }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void voidControl(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=EnumHand.MAIN_HAND || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || !(event.getWorld() instanceof WorldServer)) return;
        EntityPlayerMP player=(EntityPlayerMP)event.getEntityPlayer();
        if (!DungeonParty.online(player) || player.isSpectator() || player.getDistanceSqToCenter(event.getPos()) > 49) return;
        WorldServer w=(WorldServer)event.getWorld();
        QueenDungeons data=get(w);
        for (Site site:data.byHome.values()) {
            if (site.voidWing==null || !site.voidWing.use(w,player,event.getPos())) continue;
            data.markDirty();
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
    }

    @SubscribeEvent
    public static void restoreTrialExit(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent event) {
        if(!(event.player instanceof EntityPlayerMP) || !(event.player.world instanceof WorldServer)) return;
        EntityPlayerMP p=(EntityPlayerMP)event.player;
        WorldServer w=p.getServerWorld();
        for(Site s:sites(w)) for(TrialHall hall:new TrialHall[]{s.selectionHall,s.mirrorHall}) {
            if(hall==null) continue;
            int lane=hall.laneAt(p);
            if(lane>=0) {hall.exit(w,s,p,hall.lanes[lane]);return;}
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.playerEntities.isEmpty()) return;
        WorldServer world = (WorldServer) event.world;
        QueenDungeons data = get(world);
        for (Site site : data.byHome.values()) {
            if (site.overflow != null && world.playerEntities.stream().anyMatch(p -> contains(site.rooms[3].nearby,p))) {
                site.overflow.apply(world);
                site.overflow.installCrossings(world);
            }
            if (site.pump != null && world.playerEntities.stream().anyMatch(p -> contains(site.rooms[0].nearby,p)))
                site.pump.apply(world);
            if (site.arenaLights!=null) site.arenaLights.tick(world,site,site.abyssLight.complete());
            if (site.abyssLight!=null && site.abyssLight.defense!=null && world.getTotalWorldTime()%4==0
                    && world.playerEntities.stream().anyMatch(p->contains(site.finalRoom().bounds,p)))
                site.abyssLight.defense.signal(world,world.getTotalWorldTime());
        }
        // Offset wave arrivals from the tick that updates puzzles and creates special guardians.
        long tick = world.getTotalWorldTime();
        if (tick % 2 == 0) for (Site site : data.byHome.values())
            if (site.voidWing != null && site.voidWing.tick(world,site.bounds)) data.markDirty();
        if (tick % 4 == 1) data.spawnNextWaveMember(world);
        if (tick % 20 != 0) return;
        data.showPuzzleHints(world);
        for (Site site : data.byHome.values()) {
            if (site.overflow != null && world.playerEntities.stream().anyMatch(p -> contains(site.rooms[3].nearby,p)))
                site.overflow.installPendulums(world);
            if (site.pump != null) {
                data.updatePump(world, site);
                if (world.playerEntities.stream().anyMatch(p -> p.getDistanceSqToCenter(foyerGate(site))<32*32)) installFoyerGate(world,site);
            }
            if (site.gallery != null) {
                if (site.gallery.expire(world.getTotalWorldTime())) {
                    site.gallery.retighten(world);
                    data.markDirty();
                    for (EntityPlayer player : world.playerEntities) if (contains(site.rooms[1].bounds, player))
                        player.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.timeout"), true);
                }
                site.gallery.apply(world);
                if(site.rooms[0].cleared && site.gallery.tickFight(world)) data.markDirty();
                site.rooms[1].cleared=site.gallery.cleared() && site.waveDone(1);
            }
            if (site.ossuary != null) {
                if(world.playerEntities.stream().anyMatch(p -> contains(site.rooms[2].nearby,p))) {
                    if(site.ossuary.fade(world.getTotalWorldTime())) data.markDirty();
                    site.ossuary.apply(world);
                }
                if(site.rooms[1].cleared && site.ossuary.tickFight(world)) data.markDirty();
                site.rooms[2].cleared=site.ossuary.cleared() && site.waveDone(2);
            }
            if (site.abyssLight != null && world.playerEntities.stream().anyMatch(p -> contains(site.finalRoom().nearby,p))) {
                site.abyssLight.apply(world);
                AbyssGeneratorDefense defense=site.abyssLight.defense;
                if (defense!=null) {
                    defense.install(world);
                    if (defense.running && !site.abyssLight.complete())
                        site.finalRoom().tickDefense(world,data,site.abyssLight);
                }
            }
            if (site.boulders != null && world.playerEntities.stream().anyMatch(p -> contains(site.boulderEncounter().nearby,p))) {
                data.observeBoulders(world, site);
                if (site.abyssPuzzles!=null) site.abyssPuzzles.applyRunes(world,site.boulderEncounter().cleared,site.boulders.dark());
            }
            if (site.abyssPuzzles!=null && !site.abyssFoyer.cleared
                    && world.playerEntities.stream().anyMatch(p->contains(site.abyssFoyer.nearby,p)))
                site.abyssPuzzles.applyFoyer(world);
            if (site.abyssPuzzles!=null && site.abyssPuzzles.hasLamps()
                    && world.playerEntities.stream().anyMatch(p->contains(site.rooms[AbyssRoomPuzzles.LAMP_HALL].nearby,p)))
                site.abyssPuzzles.applyLamps(world);
            data.tickWaves(world,site);
            ambienceAtRespite(world,site);
            if(site.selectionHall!=null) site.selectionHall.tick(world,site);
            if(site.mirrorHall!=null) site.mirrorHall.tick(world,site);
            if (site.echoEntry != null && site.echoCenter != null
                    && (site.voidWing != null || site.voidInterim || site.rooms.length>0 && site.rooms[0].cleared)
                    && world.playerEntities.stream().anyMatch(p -> !p.isSpectator() && (p.getDistanceSqToCenter(site.echoEntry)<625
                            || p.getDistanceSqToCenter(site.echoCenter)<625))) {
                EntityEchoVault.ensure(world,site);
            }
            if (site.variant == QueenVariant.VOID && site.defeated
                    && (site.mirror == null || site.mirror.isDead || world.getEntityByID(site.mirror.getEntityId()) != site.mirror)
                    && world.playerEntities.stream().anyMatch(p -> canFight(p) && contains(site.arena,p))) {
                site.mirror = EntityMirrorTrial.place(world, site);
            }
            if (site.voidWing == null && !site.voidInterim && site.cocoons != 3 && world.playerEntities.stream().anyMatch(p -> !p.isSpectator() && contains(site.bounds,p))) {
                int placed = site.cocoons;
                EnumFacing dir = site.facing();
                BlockPos origin = site.hasRooms() ? site.entry : site.home;
                for (int kind = 0; kind < 2; kind++) {
                    int bit = 1 << kind;
                    if ((site.cocoons & bit) != 0) continue;
                    EnumFacing side = kind == 0 ? dir.rotateY() : dir.rotateYCCW();
                    if (DungeonCocoons.install(world,site.home,origin,dir,side,site.bounds,true,kind==0,
                            site.variant == QueenVariant.PLAGUE,site.hasRooms() ? 1 : -4)) site.cocoons |= bit;
                }
                if (placed != site.cocoons) data.markDirty();
            }
            if (world.getDifficulty() == EnumDifficulty.PEACEFUL) continue;
            RoomEncounter room = site.nextRoom();
            if (room != null) {
                if (!room.cleared && (site.pump == null || room != site.rooms[0]) && (site.gallery == null || room != site.rooms[1])
                        && (site.ossuary == null || room != site.rooms[2])
                        && (site.overflow == null || room != site.rooms[3])
                        && (site.abyssLight == null || room != site.finalRoom()
                                || site.abyssLight.defense==null && room.guardian != null)
                        && (site.boulders == null || room != site.boulderEncounter() || room.started)
                        && (site.abyssPuzzles==null || room!=site.rooms[AbyssRoomPuzzles.MIRROR_HALL] || site.abyssPuzzles.beamSolved)
                        && (site.abyssPuzzles==null || room!=site.abyssFoyer || site.abyssPuzzles.sealsReady()))
                    room.tick(world, data, site.variant);
                continue;
            }
            if (site.defeated || site.queen != null && world.getEntityFromUuid(site.queen) != null) continue;
            for (EntityPlayer player : world.playerEntities) {
                // Bosses are met in creative too, so that they can be tried out.
                if (player instanceof EntityPlayerMP && player.isEntityAlive() && !player.isSpectator() && contains(site.arena, player)) {
                    data.spawn(world, site);
                    break;
                }
            }
        }
    }

    private void showPuzzleHints(WorldServer world) {
        Set<UUID> connected = new HashSet<>();
        for (EntityPlayer entity : world.playerEntities) {
            if (!(entity instanceof EntityPlayerMP) || !entity.isEntityAlive() || entity.isSpectator()) continue;
            EntityPlayerMP player = (EntityPlayerMP) entity;
            UUID id = player.getUniqueID();
            connected.add(id);
            for (Site site : byHome.values()) {
                if (!contains(site.bounds, player)) continue;
                if (site.abyssPuzzles!=null && !site.abyssPuzzles.sealsReady() && contains(site.abyssFoyer.bounds,player)) {
                    if (hintedRooms.computeIfAbsent(id,key->new HashSet<>()).add(site.abyssFoyer.gate))
                        BestiaryProgressNetwork.puzzleHint(player,"abyss_seals",false);
                    break;
                }
                for (int i = 0; i < site.rooms.length; i++) {
                    RoomEncounter room = site.rooms[i];
                    if (room.cleared || !contains(room.bounds, player)) continue;
                    String puzzle = site.puzzleHint(i);
                    if (puzzle == null) continue;
                    if (hintedRooms.computeIfAbsent(id,key->new HashSet<>()).add(room.gate)) {
                        BestiaryProgressNetwork.puzzleHint(player,puzzle,site.variant==QueenVariant.PLAGUE);
                        if ("ossuary".equals(puzzle) && readRiddles.computeIfAbsent(id,key->new HashSet<>()).add(room.gate))
                            BestiaryProgressNetwork.sendTale(player,"necrocraft.notice.inscription",site.ossuary.riddle());
                    }
                    break;
                }
                break;
            }
        }
        hintedRooms.keySet().retainAll(connected);
        readRiddles.keySet().retainAll(connected);
    }

    private static void ambienceAtRespite(WorldServer world, Site site) {
        BlockPos source=site.respite;
        long now=world.getTotalWorldTime();
        if (source==null || site.defeated || now<site.nextRespiteSound || !world.isBlockLoaded(source)
                || site.queen!=null && world.getEntityFromUuid(site.queen)!=null) return;
        EnumFacing facing=site.facing();
        for (EntityPlayer player:world.playerEntities) {
            if (canFight(player) && contains(site.bounds,player) && !contains(site.arena,player)
                    && player.getDistanceSqToCenter(source)<196
                    && respiteDepth(source,facing,player.posX,player.posZ)>0) {
                world.playSound(null,source,SoundEvents.BLOCK_GRAVEL_BREAK,SoundCategory.AMBIENT,.75F,.53F);
                site.nextRespiteSound=now+240+20*world.rand.nextInt(7);
                return;
            }
        }
    }

    static double respiteDepth(BlockPos source, EnumFacing facing, double x, double z) {
        return (source.getX()+.5-x)*facing.getFrontOffsetX()+(source.getZ()+.5-z)*facing.getFrontOffsetZ();
    }

    private boolean spawn(WorldServer world, Site site) {
        BlockPos home = site.home;
        if (site.voidWing != null && !site.voidWing.done()) return false;
        if (site.nextRoom() != null || !world.isAreaLoaded(home.add(-3, -1, -3), home.add(3, 4, 3))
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

    private static void installFoyerGate(WorldServer world,Site site) {
        BlockPos root=foyerGate(site);
        if (!world.isBlockLoaded(root,false)) return;
        SpiderGateTile anchor=SpiderGate.tile(world,root);
        if (anchor!=null && anchor.linked()) return;
        EnumFacing forward=site.pump.forward;
        List<BlockPos> cells=SpiderGate.cells(root,forward);
        for (BlockPos part:cells) {
            if (!world.isBlockLoaded(part,false)) return;
            if (world.getBlockState(part).getBlock()!=SpiderGate.BLOCK
                    && (!world.isAirBlock(part) || !world.checkNoEntityCollision(new AxisAlignedBB(part)))) return;
        }
        for (BlockPos part:cells) if (world.getBlockState(part).getBlock()!=SpiderGate.BLOCK)
            world.setBlockState(part,SpiderGate.BLOCK.getDefaultState(),2);
        try {
            SpiderLairCommand.linkGate(world,root,forward,QueenDungeonBuilder.gateDesign(QueenVariant.PLAGUE),false,false,false);
        } catch (net.minecraft.command.CommandException incomplete) {
            // Retry once the entire arch has its tile entities.
        }
    }

    private void spawnNextWaveMember(WorldServer world) {
        for (Site site : byHome.values()) {
            if (site.waves==null) continue;
            if (site.waves[0].spawnNext(world,site.home,true,true)) {
                markDirty();
                return;
            }
            for (int i=0;i<site.rooms.length;i++) {
                boolean unlocked=i==0 || site.rooms[i-1].cleared;
                if (site.waves[i+1].spawnNext(world,site.home,unlocked,site.puzzleDone(i))) {
                    markDirty();
                    return;
                }
            }
        }
    }

    private void tickWaves(WorldServer world,Site site) {
        if(site.waves==null) return;
        if(site.waves[0].tick(world,true,true)) markDirty();
        for(int i=0;i<site.rooms.length;i++) {
            boolean unlocked=i==0 || site.rooms[i-1].cleared;
            boolean puzzle=site.puzzleDone(i);
            if(puzzle) {
                BlockPos lamp=puzzleLamp(site.rooms[i].gate,site.pump.forward,i==3);
                if(world.isBlockLoaded(lamp,false)) {
                    IBlockState state=world.getBlockState(lamp);
                    if(state.getBlock()==LairDecor.RED_TORCH && !state.getValue(LairDecor.LIT))
                        world.setBlockState(lamp,state.withProperty(LairDecor.LIT,true),3);
                }
            }
            if(site.waves[i+1].tick(world,unlocked,puzzle)) markDirty();
            boolean cleared=puzzle && site.waveDone(i);
            if(cleared!=site.rooms[i].cleared) {
                site.rooms[i].cleared=cleared;markDirty();
                if(cleared && world.isBlockLoaded(site.rooms[i].gate))
                    world.playSound(null,site.rooms[i].gate,SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,1,.95F);
            }
        }
    }

    static BlockPos puzzleLamp(BlockPos gate,EnumFacing forward,boolean grand) {
        return gate.up(grand?SpiderGate.BOSS_HEIGHT:SpiderGate.HEIGHT)
                .offset(forward.rotateY(),grand?3:1).offset(forward.getOpposite());
    }

    @Nullable
    static java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> retaliationRoom(EntityLiving mob) {
        if (!(mob.world instanceof WorldServer) || Servants.ownerOf(mob) != null) return null;
        WorldServer w=(WorldServer)mob.world;
        QueenDungeons data = get(w);
        if (mob.getEntityData().hasKey(RETALIATION_HATCH, Constants.NBT.TAG_LONG)) {
            BlockPos origin=BlockPos.fromLong(mob.getEntityData().getLong(RETALIATION_HATCH));
            Site site=data.byHome.get(origin);
            if(site!=null) {
                for(RoomEncounter piece:site.rooms) if(contains(piece.bounds,mob))
                    return target->target.world==w && contains(piece.bounds,target);
                if(contains(site.arena,mob))return target->target.world==w && contains(site.arena,target);
            }
            LairEntranceData lair=LairEntranceData.find(w);
            if(lair!=null && origin.equals(lair.entrance)) {
                for(SpiderLairLayout.Section piece:lair.layout.rooms) {
                    AxisAlignedBB box=piece.bounds(lair);
                    if(contains(box,mob))return target->target.world==w && contains(box,target);
                }
            }
        }
        PlagueSpiderWave wave = data.trackedWave(mob);
        if (wave != null && wave.tracks(mob.getUniqueID()) && contains(wave.bounds, mob))
            return target -> target.world == mob.world && contains(wave.bounds, target);
        if (mob.getEntityData().hasKey(ROOM_GATE, Constants.NBT.TAG_LONG)) {
            RoomEncounter room = data.encounter(mob);
            if (room != null && !room.cleared && room.enemies.containsKey(mob.getUniqueID()) && contains(room.bounds, mob))
                return target -> target.world == mob.world && contains(room.bounds, target);
        }
        return null;
    }

    private PlagueSpiderWave trackedWave(Entity mob) {
        if(!mob.getEntityData().hasKey(PlagueSpiderWave.SITE,Constants.NBT.TAG_LONG)) return null;
        Site site=byHome.get(BlockPos.fromLong(mob.getEntityData().getLong(PlagueSpiderWave.SITE)));
        int index=mob.getEntityData().getInteger(PlagueSpiderWave.INDEX);
        return site==null || site.waves==null || index<0 || index>=site.waves.length?null:site.waves[index];
    }

    @Nullable
    private RoomEncounter encounter(Entity mob) {
        BlockPos gate = BlockPos.fromLong(mob.getEntityData().getLong(ROOM_GATE));
        Site site = byGate.get(gate);
        if (site != null && site.abyssFoyer != null && site.abyssFoyer.gate.equals(gate)) return site.abyssFoyer;
        if (site != null) for (RoomEncounter room : site.rooms) if (room.gate.equals(gate)) return room;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRoomDeath(LivingDeathEvent event) {
        Entity mob = event.getEntity();
        if(mob.world instanceof WorldServer && mob.getEntityData().hasKey(PlagueSpiderWave.SITE,Constants.NBT.TAG_LONG)) {
            QueenDungeons data=get((WorldServer)mob.world);
            PlagueSpiderWave wave=data.trackedWave(mob);
            if(wave!=null && wave.defeat(mob.getUniqueID())) data.markDirty();
            return;
        }
        if (!(mob instanceof EntitySpider) || !(mob.world instanceof WorldServer)
                || !mob.getEntityData().hasKey(ROOM_GATE, Constants.NBT.TAG_LONG)) return;
        WorldServer world = (WorldServer) mob.world;
        QueenDungeons data = get(world);
        RoomEncounter room = data.encounter(mob);
        if (room == null || !room.started || room.enemies.remove(mob.getUniqueID()) == null) return;
        data.markDirty();
        if (room.enemies.isEmpty()) {
            Site site = data.byGate.get(room.gate);
            if (site.abyssLight!=null && site.finalRoom()==room && site.abyssLight.defense!=null) return;
            if (room.hasPendingAbyssSpiders(site.variant)) room.nextAbyssArrival = world.getTotalWorldTime() + 20;
            else room.clear(world, data);
        }
    }

    static void hitAbyssGenerator(EntityDrillSpider spider,BlockPos generator) {
        if (!(spider.world instanceof WorldServer)) return;
        WorldServer world=(WorldServer)spider.world;
        QueenDungeons data=get(world);
        RoomEncounter room=data.encounter(spider);
        if (room==null || !room.enemies.containsKey(spider.getUniqueID())) return;
        Site site=data.byGate.get(room.gate);
        if (site==null || site.abyssLight==null || site.finalRoom()!=room || site.abyssLight.complete()) return;
        AbyssGeneratorDefense defense=site.abyssLight.defense;
        if (defense!=null && defense.running && defense.generator().equals(generator)) {
            defense.strike(world);
            data.markDirty();
        }
    }

    @SubscribeEvent
    public static void onRoomJoin(EntityJoinWorldEvent event) {
        Entity mob = event.getEntity();
        if(event.getWorld() instanceof WorldServer && (mob.getEntityData().getBoolean("necrocraft_spider_trials")
                || mob.getEntityData().hasKey(PlagueSpiderWave.SITE,Constants.NBT.TAG_LONG))) {
            PlagueSpiderWave wave=get((WorldServer)event.getWorld()).trackedWave(mob);
            if(wave==null || !wave.tracks(mob.getUniqueID())) {
                mob.setDead();event.setCanceled(true);
            }
            return;
        }
        if (!(mob instanceof EntitySpider) || !(event.getWorld() instanceof WorldServer)
                || !mob.getEntityData().hasKey(ROOM_GATE, Constants.NBT.TAG_LONG)) return;
        RoomEncounter room = get((WorldServer) event.getWorld()).encounter(mob);
        if (room == null || !room.enemies.containsKey(mob.getUniqueID())) {
            // A stale chunk can still contain a spider whose wave was resolved in saved data.
            mob.setDead();
            event.setCanceled(true);
            return;
        }
        EntitySpider spider = (EntitySpider) mob;
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.targetTasks.taskEntries)) {
            spider.targetTasks.removeTask(task.action);
        }
        if (spider instanceof EntityBoulderSpider || spider instanceof EntityHammerSpider
                || spider instanceof EntityShieldbearerSpider || spider instanceof EntityHookSpider
                || spider instanceof EntityDrillSpider) return;
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.tasks.taskEntries)) {
            if (task.action instanceof EntityAIAttackMelee) spider.tasks.removeTask(task.action);
        }
        spider.tasks.addTask(4, new EntityAIAttackMelee(spider, 1, true));
    }

    static void breakHammerSlab(WorldServer world, EntityHammerSpider hammer, BlockPos struck) {
        if (!hammer.getEntityData().hasKey(ROOM_GATE, Constants.NBT.TAG_LONG)) return;
        BlockPos gate = BlockPos.fromLong(hammer.getEntityData().getLong(ROOM_GATE));
        Site site = get(world).byGate.get(gate);
        if (site == null || site.variant != QueenVariant.ABYSS || site.rooms.length <= AbyssHammerAlcove.STAGE) return;
        RoomEncounter room = site.rooms[AbyssHammerAlcove.STAGE];
        if (!room.gate.equals(gate) || !room.enemies.containsKey(hammer.getUniqueID())) return;
        EnumFacing facing = site.facing();
        double width = facing.getAxis() == EnumFacing.Axis.X
                ? room.bounds.maxZ - room.bounds.minZ : room.bounds.maxX - room.bounds.minX;
        int edge = ((int) width + 1) / 2;
        AbyssHammerAlcove.open(world, AbyssHammerAlcove.slabAt(gate, facing, edge), struck);
    }

    @SubscribeEvent
    public static void onRoomBite(LivingDamageEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (source instanceof EntityCaveSpider && !source.world.isRemote && event.getAmount() > 0
                && source.world.getDifficulty() == EnumDifficulty.EASY
                && source.getEntityData().hasKey(ROOM_GATE, Constants.NBT.TAG_LONG)) {
            event.getEntityLiving().addPotionEffect(new PotionEffect(MobEffects.POISON, 100));
        }
    }

    @SubscribeEvent
    public static void useAbyssPuzzles(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHand()!=EnumHand.MAIN_HAND) return;
        WorldServer world=(WorldServer)event.getWorld();
        BlockPos at=event.getPos();
        Block block=world.getBlockState(at).getBlock();
        if (!AbyssPuzzleFixtures.interactive(block)) return;
        QueenDungeons data=get(world);
        EntityPlayer player=event.getEntityPlayer();
        for (Site site:data.byHome.values()) {
            AbyssRoomPuzzles puzzle=site.abyssPuzzles;
            if (puzzle==null) continue;
            int mirror=block==AbyssPuzzleFixtures.MIRROR?puzzle.mirrorAt(at):-1;
            int rune=block==AbyssPuzzleFixtures.RUNE?puzzle.keyAt(at):-1;
            int clue=block==AbyssPuzzleFixtures.RUNE?puzzle.clueAt(at):-1;
            int seal=block==AbyssPuzzleFixtures.RUNE?puzzle.sealAt(at):-1;
            boolean tablet=block==AbyssPuzzleFixtures.RUNE && puzzle.tabletAt(at);
            boolean foyerTablet=block==AbyssPuzzleFixtures.RUNE && puzzle.foyerTabletAt(at);
            if (mirror<0 && rune<0 && clue<0 && seal<0 && !tablet && !foyerTablet) continue;
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
            if (player.isSpectator()) return;
            if (foyerTablet) {
                puzzle.useFoyerTablet(player);
            } else if (seal>=0) {
                if (puzzle.pressSeal(world,player,at,seal)) {
                    if (puzzle.sealsReady() && world.getDifficulty()==EnumDifficulty.PEACEFUL)
                        site.abyssFoyer.clear(world,data);
                    data.markDirty();
                }
            } else if (mirror>=0) {
                if (!site.abyssFoyer.cleared && !player.isCreative() && world.getDifficulty()!=EnumDifficulty.PEACEFUL) {
                    AbyssRoomPuzzles.say(player,"guards");
                    return;
                }
                // The gallery remembers when this hunter first touched a mirror here.
                BestiaryProgress hunter=BestiaryProgress.get(player);
                String began="Mirrors"+site.rooms[AbyssRoomPuzzles.MIRROR_HALL].gate.toLong();
                if (hunter!=null && !hunter.system.hasKey(began)) hunter.system.setLong(began,world.getTotalWorldTime());
                boolean unsolved=!puzzle.beamSolved;
                if (puzzle.turn(world,player,at)) {
                    if (unsolved && puzzle.beamSolved && hunter!=null && player instanceof EntityPlayerMP
                            && world.getTotalWorldTime()-hunter.system.getLong(began)<=3600)
                        SystemQuests.hidden((EntityPlayerMP)player,SystemQuests.Quest.SHARP_EYE);
                    if (puzzle.beamSolved && world.getDifficulty()==EnumDifficulty.PEACEFUL)
                        site.rooms[AbyssRoomPuzzles.MIRROR_HALL].clear(world,data);
                    data.markDirty();
                }
            } else if (tablet) {
                puzzle.readCipher(player);
            } else if (!site.boulderEncounter().cleared) {
                AbyssRoomPuzzles.say(player,"rune_wait");
            } else if (clue>=0) {
                if (puzzle.discoverRune(player,clue,site.boulders.dark())) data.markDirty();
            } else if (puzzle.enterRune(world,player,at,rune,site.boulders.dark())) {
                puzzle.applyRunes(world,true,site.boulders.dark());
                data.markDirty();
            }
            return;
        }
    }

    /** A hammer slam knocks over the lamp nearest to the impact. */
    static void hammerShock(WorldServer world, EntityHammerSpider hammer, Vec3d impact) {
        if (!hammer.getEntityData().hasKey(ROOM_GATE, Constants.NBT.TAG_LONG)) return;
        Site site = get(world).byGate.get(BlockPos.fromLong(hammer.getEntityData().getLong(ROOM_GATE)));
        if (site == null || site.abyssPuzzles == null || !site.abyssPuzzles.hasLamps()
                || site.rooms.length <= AbyssRoomPuzzles.LAMP_HALL) return;
        int lamp = site.abyssPuzzles.shock(impact, world.getTotalWorldTime());
        if (lamp < 0) return;
        site.abyssPuzzles.applyLamps(world);
        BlockPos pos = site.abyssPuzzles.lampPos(lamp);
        world.playSound(null, pos, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, .8F, .6F);
        world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 14, .45, .3, .45, .12);
        for (EntityPlayer player : world.playerEntities)
            if (contains(site.rooms[AbyssRoomPuzzles.LAMP_HALL].bounds, player))
                AbyssRoomPuzzles.say(player, "lamps_shock", site.abyssPuzzles.litLamps(), AbyssRoomPuzzles.LAMPS.length);
        get(world).markDirty();
    }

    @SubscribeEvent
    public static void useAbyssLamps(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHand() != EnumHand.MAIN_HAND) return;
        WorldServer world = (WorldServer) event.getWorld();
        BlockPos at = event.getPos();
        Block block = world.getBlockState(at).getBlock();
        if (block != LairDecor.GREY_CAGE && block != AbyssPuzzleFixtures.RUNE) return;
        QueenDungeons data = get(world);
        EntityPlayer player = event.getEntityPlayer();
        for (Site site : data.byHome.values()) {
            AbyssRoomPuzzles puzzle = site.abyssPuzzles;
            if (puzzle == null || !puzzle.hasLamps() || site.rooms.length <= AbyssRoomPuzzles.LAMP_HALL) continue;
            int lamp = block == LairDecor.GREY_CAGE ? puzzle.lampAt(at) : -1;
            boolean tablet = block == AbyssPuzzleFixtures.RUNE && puzzle.lampTabletAt(at);
            if (lamp < 0 && !tablet) continue;
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
            if (player.isSpectator()) return;
            if (tablet) {
                int next = puzzle.nextLamp();
                if (player.isSneaking() || next < 0) {
                    AbyssRoomPuzzles.say(player, "lamps_hint");
                } else {
                    // The slab shows the lamp to press with a column of white sparks over it.
                    BlockPos lampPos = puzzle.lampPos(next);
                    world.spawnParticle(net.minecraft.util.EnumParticleTypes.END_ROD, lampPos.getX() + .5, lampPos.getY() + .6, lampPos.getZ() + .5, 40, .15, .2, .15, .06);
                    world.playSound(null, at, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, .6F, 1.6F);
                    AbyssRoomPuzzles.say(player, "lamps_next");
                }
                return;
            }
            RoomEncounter room = site.rooms[AbyssRoomPuzzles.LAMP_HALL];
            if (puzzle.lampsDone()) {
                AbyssRoomPuzzles.say(player, "lamps_done");
                return;
            }
            puzzle.pressLamp(lamp);
            puzzle.applyLamps(world);
            world.playSound(null, at, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, .7F, .6F + puzzle.litLamps() * .04F);
            if (puzzle.lampsDone()) {
                world.playSound(null, at, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1F, 1.4F);
                AbyssRoomPuzzles.say(player, "lamps_lit");
                if (room.started && room.enemies.isEmpty() && !room.hasPendingAbyssSpiders(site.variant)) room.clear(world, data);
            } else {
                AbyssRoomPuzzles.say(player, "lamps_progress", puzzle.litLamps(), AbyssRoomPuzzles.LAMPS.length);
            }
            data.markDirty();
            return;
        }
    }

    @SubscribeEvent
    public static void powerAbyss(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getHand() != EnumHand.MAIN_HAND) return;
        WorldServer world = (WorldServer) event.getWorld();
        Block block = world.getBlockState(event.getPos()).getBlock();
        if (!AbyssControls.isControl(block) && block!=AbyssControls.CABLE && block!=Blocks.DROPPER
                && block!=Blocks.COAL_BLOCK && block!=Blocks.IRON_TRAPDOOR) return;
        QueenDungeons data = get(world);
        EntityPlayer player = event.getEntityPlayer();
        for (Site site : data.byHome.values()) {
            if (site.arenaLights!=null && block==AbyssControls.GENERATOR && player instanceof EntityPlayerMP
                    && site.arenaLights.use(world,site,event.getPos(),(EntityPlayerMP)player)) {
                event.setCancellationResult(EnumActionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            AbyssBoulderRoom boulders = site.boulders;
            if (boulders != null && (block == AbyssControls.SWITCH && boulders.switchPosition().equals(event.getPos())
                    || boulders.oldSwitch().equals(event.getPos()) && AbyssControls.isLegacy(world, event.getPos()))) {
                event.setCancellationResult(EnumActionResult.SUCCESS);
                event.setCanceled(true);
                if (player.isSpectator()) return;
                if (world.getDifficulty() != EnumDifficulty.PEACEFUL && !player.isCreative()
                        && !site.rooms[AbyssBoulderRoom.STAGE - 1].cleared) {
                    player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT + "wait"), true);
                    return;
                }
                boulders.toggle();
                data.markDirty();
                boulders.apply(world, site.boulderEncounter().started);
                if (site.arenaLights!=null) site.arenaLights.boulderSwitch(world, site);
                if (site.abyssPuzzles==null) boulders.switchFixtures(world,site.boulderEncounter().bounds);
                else site.abyssPuzzles.applyRunes(world,site.boulderEncounter().cleared,boulders.dark());
                world.playSound(null, event.getPos(), SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.8F,
                        boulders.dark() ? 0.55F : 0.75F);
                if (!site.boulderEncounter().started && boulders.dark())
                    player.sendStatusMessage(new TextComponentTranslation(BOULDER + "dark"), true);
                if (!boulders.dark()) data.unfoldBoulder(world, site, player);
                return;
            }
            AbyssLightRoom lights = site.abyssLight;
            if (lights == null) continue;
            if (lights.defense!=null && lights.defense.handles(event.getPos(),block)) {
                event.setCancellationResult(EnumActionResult.SUCCESS);
                event.setCanceled(true);
                if (player.isSpectator()) return;
                if (world.getDifficulty()!=EnumDifficulty.PEACEFUL && !player.isCreative()
                        && !site.rooms[site.rooms.length-2].cleared) {
                    player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT+"wait"),true);
                } else if (lights.defense.use(world,player,event.getPos(),block)) {
                    lights.defense.install(world);
                    lights.apply(world);
                    data.markDirty();
                }
                return;
            }
            int generator = lights.generatorAt(event.getPos(), block);
            if (generator < 0) continue;
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
            if (player.isSpectator()) return;
            if (world.getDifficulty() != EnumDifficulty.PEACEFUL && !player.isCreative()
                    && !site.rooms[site.rooms.length - 2].cleared) {
                player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT + "wait"), true);
                return;
            }
            if (player.isSneaking()) {
                BestiaryProgressNetwork.sendTale(player,"necrocraft.notice.engraving",new TextComponentTranslation(lights.engraving(generator)));
                return;
            }
            if (site.finalRoom().guardian != null && !site.finalRoom().cleared
                    && world.getDifficulty() != EnumDifficulty.PEACEFUL) {
                player.sendStatusMessage(new TextComponentTranslation(ROOM + "blocked"), true);
                return;
            }
            long now=world.getTotalWorldTime();
            if (now<lights.overloadedUntil) {
                player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT+"overloaded"),true);
                return;
            }
            AbyssLightRoom.Start result = lights.start(generator);
            if (result == AbyssLightRoom.Start.ALREADY) {
                player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT + "running",
                        lights.running(), AbyssLightRoom.GENERATORS), true);
                return;
            }
            if (result == AbyssLightRoom.Start.WRONG) {
                lights.overloadedUntil=now+60;
                data.markDirty();
                lights.apply(world);
                world.playSound(null, event.getPos(), SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 1, .6F);
                player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT + "wrong"), true);
                return;
            }
            if (lights.complete()) site.finalRoom().cleared = true;
            data.markDirty();
            lights.apply(world);
            world.playSound(null, event.getPos(), SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.8F, 0.65F);
            if (lights.complete()) {
                world.playSound(null, site.finalRoom().gate, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1, 0.8F);
                player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT + "complete"), true);
            } else {
                player.sendStatusMessage(new TextComponentTranslation(ABYSS_LIGHT + "progress",
                        lights.running(), AbyssLightRoom.GENERATORS), true);
            }
            return;
        }
    }

    private void observeBoulders(WorldServer world, Site site) {
        AbyssBoulderRoom boulders = site.boulders;
        RoomEncounter room = site.boulderEncounter();
        boulders.apply(world, room.started);
        if (!boulders.seen() || room.started || room.cleared) return;
        if (world.getDifficulty() != EnumDifficulty.PEACEFUL && !site.rooms[AbyssBoulderRoom.STAGE - 1].cleared) return;
        BlockPos rock = boulders.hidingPlace();
        for (EntityPlayer player : world.playerEntities) {
            if (!canFight(player) || !contains(room.bounds, player)) continue;
            if (!boulders.dark() || (HeldTorchLight.holdingTorch(player) && player.getDistanceSqToCenter(rock) < 9)) {
                unfoldBoulder(world, site, player);
                return;
            }
        }
    }

    private void unfoldBoulder(WorldServer world, Site site, EntityPlayer player) {
        RoomEncounter room = site.boulderEncounter();
        AbyssBoulderRoom puzzle = site.boulders;
        if (!puzzle.seen() || room.started || room.cleared || !world.isAreaLoaded(room.min, room.max, false)) return;
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            room.clear(world, this);
            return;
        }
        BlockPos rock = puzzle.hidingPlace();
        IBlockState state = world.getBlockState(rock);
        if (state.getBlock() != AbyssBoulderRoom.ROCK || !ServantAi.safeGround(world, rock)) return;
        EntityBoulderSpider spider = new EntityBoulderSpider(world);
        spider.setLocationAndAngles(rock.getX() + .5, rock.getY(), rock.getZ() + .5,
                state.getValue(net.minecraft.block.BlockHorizontal.FACING).getHorizontalAngle(), 0);
        spider.enablePersistence();
        spider.setHealth(spider.getMaxHealth());
        spider.unfold();
        spider.getEntityData().setLong(ROOM_GATE, room.gate.toLong());
        world.setBlockState(rock, Blocks.AIR.getDefaultState(), 2);
        UUID id = spider.getUniqueID();
        room.enemies.put(id, new Enemy(rock));
        if (!Servants.hasRoom(spider, world, spider.getEntityBoundingBox()) || !world.spawnEntity(spider)) {
            room.enemies.remove(id);
            world.setBlockState(rock, state, 2);
            return;
        }
        room.started = true;
        if (room.guardian != null) room.abyssSpawned = 1;
        if (canFight(player)) spider.setAttackTarget(player);
        world.playSound(null, rock, SoundEvents.BLOCK_STONE_BREAK, SoundCategory.HOSTILE, 1, .6F);
        world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, spider.posX, spider.posY + .4, spider.posZ,
                24, .45, .35, .45, .12, net.minecraft.block.Block.getStateId(Blocks.STONE.getDefaultState()));
        markDirty();
    }

    static PlagueGallery gallery(WorldServer world,BlockPos origin) {
        for(Site site:get(world).byHome.values()) if(site.gallery!=null && origin.equals(site.gallery.origin)) return site.gallery;
        return null;
    }

    static void incubatorDefeated(WorldServer world,BlockPos origin,UUID mob) {
        QueenDungeons data=get(world);
        for(Site site:data.byHome.values()) if(site.gallery!=null && origin.equals(site.gallery.origin) && site.gallery.defeat(mob)) {
            site.rooms[1].cleared=site.gallery.cleared();data.markDirty();return;
        }
    }

    static PlagueOssuary ossuary(WorldServer world,BlockPos origin) {
        for(Site site:get(world).byHome.values()) if(site.ossuary!=null && origin.equals(site.ossuary.origin)) return site.ossuary;
        return null;
    }

    static void crystalDefeated(WorldServer world,BlockPos origin,UUID mob) {
        QueenDungeons data=get(world);
        for(Site site:data.byHome.values()) if(site.ossuary!=null && origin.equals(site.ossuary.origin) && site.ossuary.defeat(mob)) {
            site.rooms[2].cleared=site.ossuary.cleared(); data.markDirty();
            for(EntityPlayer p:world.playerEntities) if(site.ossuary.inside(p))
                p.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.open"),true);
            return;
        }
    }

    private static boolean canFight(EntityPlayer player) {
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
        byGate.clear();
        playerBlocks.clear();
        abyssTorches.clear();
        NBTTagList torches = nbt.getTagList("AbyssTorches", Constants.NBT.TAG_LONG);
        for (int i = 0; i < torches.tagCount(); i++) abyssTorches.add(((NBTTagLong) torches.get(i)).getLong());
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
                    BlockPos.fromLong(row.getLong("Rematch")), bounds, arena, readRooms(row, variant));
            site.voidInterim = variant == QueenVariant.VOID && !row.hasKey("Rooms") && row.getBoolean("VoidDirect");
            if (variant == QueenVariant.VOID && !site.voidInterim && !row.hasKey("Rooms")
                    && row.hasKey("VoidWing", Constants.NBT.TAG_COMPOUND))
                site.voidWing = new VoidWing(site.entry,site.facing(),row.getCompoundTag("VoidWing"));
            site.defeated = row.getBoolean("Defeated");
            if (row.hasKey("Lobby")) site.lobby = BlockPos.fromLong(row.getLong("Lobby"));
            if (variant == QueenVariant.ABYSS && site.rooms.length == ROOM_COUNT
                    && row.hasKey("AbyssLight", Constants.NBT.TAG_INT)) {
                site.abyssLight = new AbyssLightRoom(site.finalRoom().gate, site.facing(), row.getInteger("AbyssLight"), site.wideAbyss());
                boolean savedDefense=row.hasKey("GeneratorDefense",Constants.NBT.TAG_COMPOUND);
                if (savedDefense || site.wideAbyss() && !site.abyssLight.complete()) {
                    site.abyssLight.defense=new AbyssGeneratorDefense(site.abyssLight);
                    if (savedDefense) site.abyssLight.defense.load(row.getCompoundTag("GeneratorDefense"));
                    else {
                        // Retire the old guardian encounter when upgrading an unfinished generator room.
                        site.abyssLight.powered=0;
                        RoomEncounter finalRoom=site.finalRoom();
                        finalRoom.started=finalRoom.cleared=false;
                        finalRoom.enemies.clear();
                    }
                }
                if (row.hasKey("AbyssFoyer", Constants.NBT.TAG_COMPOUND))
                    site.abyssFoyer = RoomEncounter.read(1, row.getCompoundTag("AbyssFoyer"), variant, AbyssGuardian.HOOK);
                else site.finalRoom().cleared = site.abyssLight.complete();
            }
            if (variant == QueenVariant.ABYSS && site.rooms.length == ROOM_COUNT
                    && row.hasKey("BoulderProgress", Constants.NBT.TAG_INT)) {
                site.boulders = new AbyssBoulderRoom(site.boulderEncounter().gate, site.facing(),
                        row.getInteger("BoulderRock"), row.getInteger("BoulderProgress"), site.wideAbyss());
            }
            if (site.abyssFoyer!=null && site.boulders!=null && row.hasKey("AbyssPuzzles",Constants.NBT.TAG_COMPOUND)) {
                site.setupAbyssPuzzles();
                NBTTagCompound puzzle=row.getCompoundTag("AbyssPuzzles");
                site.abyssPuzzles.load(puzzle);
                if (!puzzle.hasKey("FoyerSeals") && (site.abyssFoyer.started || site.abyssFoyer.cleared))
                    site.abyssPuzzles.preserveOldFoyer();
            }
            if (variant==QueenVariant.PLAGUE && row.hasKey("Respite",Constants.NBT.TAG_LONG))
                site.respite=BlockPos.fromLong(row.getLong("Respite"));
            if (variant==QueenVariant.PLAGUE && row.getBoolean("PlagueRing")) site.plagueArena=new PlagueArena(site.home,site.facing());
            if (variant == QueenVariant.PLAGUE && site.hasRooms() && site.rooms[3].pads.length == 0
                    && row.hasKey("Overflow",Constants.NBT.TAG_COMPOUND)) {
                site.overflow=PlagueOverflow.read(row.getCompoundTag("Overflow"));
                site.rooms[3].cleared=site.overflow.complete();
            }
            if (variant == QueenVariant.PLAGUE && site.hasRooms() && site.rooms[2].pads.length == 0
                    && row.hasKey("Ossuary", Constants.NBT.TAG_COMPOUND)) {
                site.ossuary = PlagueOssuary.read(row.getCompoundTag("Ossuary"));
                site.rooms[2].cleared = site.ossuary.cleared();
            }
            if (variant == QueenVariant.PLAGUE && site.hasRooms() && site.rooms[1].pads.length == 0
                    && row.hasKey("Gallery", Constants.NBT.TAG_COMPOUND)) {
                site.gallery = PlagueGallery.read(row.getCompoundTag("Gallery"));
                site.rooms[1].cleared = site.gallery.cleared();
            }
            if (variant == QueenVariant.PLAGUE && site.hasRooms() && site.rooms[0].pads.length == 0
                    && row.hasKey("Pump", Constants.NBT.TAG_COMPOUND)) {
                site.pump = PlaguePumpRoom.read(row.getCompoundTag("Pump"));
                site.rooms[0].cleared = site.pump.stage == PlaguePumpRoom.COMPLETE;
            }
            site.mirrorDone = row.getBoolean("MirrorDone");
            if (variant==QueenVariant.VOID && row.hasKey("EchoEntry",Constants.NBT.TAG_LONG) && row.hasKey("EchoCenter",Constants.NBT.TAG_LONG)) {
                BlockPos entry=BlockPos.fromLong(row.getLong("EchoEntry")), center=BlockPos.fromLong(row.getLong("EchoCenter"));
                if (bounds.contains(new net.minecraft.util.math.Vec3d(entry).addVector(.5,.5,.5))
                        && bounds.contains(new net.minecraft.util.math.Vec3d(center).addVector(.5,.5,.5))) {
                    site.echoEntry=entry; site.echoCenter=center;
                    site.echoStep=MathHelper.clamp(row.getInteger("EchoStep"),0,EchoVaultSequence.COMPLETE);
                    site.echoPrevious=site.echoStep;
                    site.selectionDone=site.echoStep==EchoVaultSequence.COMPLETE && row.getBoolean("FinalSelectionDone");
                    site.exchangeDone=site.selectionDone && row.getBoolean("EquivalentExchangeDone");
                }
            }
            site.cocoons = row.getInteger("CocoonsPlaced") & 3;
            if(variant==QueenVariant.VOID && site.defeated && row.hasKey("MirrorHall",Constants.NBT.TAG_LONG))
                site.mirrorHall=new TrialHall(BlockPos.fromLong(row.getLong("MirrorHall")),true);
            if(site.echoCenter!=null && site.echoStep==EchoVaultSequence.COMPLETE && row.hasKey("SelectionHall",Constants.NBT.TAG_LONG))
                site.selectionHall=new TrialHall(BlockPos.fromLong(row.getLong("SelectionHall")),false);
            if (!site.defeated && row.hasUniqueId("Queen")) site.queen = row.getUniqueId("Queen");
            site.initWaves(row);
            insert(site);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList torches = new NBTTagList();
        for (long torch : abyssTorches) torches.appendTag(new NBTTagLong(torch));
        nbt.setTag("AbyssTorches", torches);
        NBTTagList list = new NBTTagList();
        for (Site site : byHome.values()) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("Variant", site.variant.id);
            row.setLong("Entry", site.entry.toLong());
            row.setLong("Home", site.home.toLong());
            row.setLong("Rematch", site.rematch.toLong());
            row.setTag("Bounds", box(site.bounds));
            row.setTag("Arena", box(site.arena));
            if (site.voidWing != null) row.setTag("VoidWing",site.voidWing.save());
            if (site.voidInterim) row.setBoolean("VoidDirect", true);
            row.setBoolean("Defeated", site.defeated);
            if (site.lobby != null) row.setLong("Lobby", site.lobby.toLong());
            if (site.abyssLight != null) {
                row.setInteger("AbyssLight", site.abyssLight.powered);
                if (site.abyssLight.defense!=null) row.setTag("GeneratorDefense",site.abyssLight.defense.save());
            }
            if (site.abyssFoyer != null) row.setTag("AbyssFoyer", site.abyssFoyer.write());
            if (site.abyssPuzzles!=null) row.setTag("AbyssPuzzles",site.abyssPuzzles.save());
            if (site.boulders != null) {
                row.setInteger("BoulderRock", site.boulders.hidingRock);
                row.setInteger("BoulderProgress", site.boulders.progress);
            }
            if (site.pump != null) row.setTag("Pump", site.pump.write());
            if (site.gallery != null) row.setTag("Gallery", site.gallery.write());
            if (site.ossuary != null) row.setTag("Ossuary", site.ossuary.write());
            if (site.overflow != null) row.setTag("Overflow",site.overflow.write());
            if(site.waves!=null) {
                NBTTagCompound waves=new NBTTagCompound();
                for(PlagueSpiderWave wave:site.waves) waves.setTag(wave.kind.name(),wave.write());
                row.setTag("PlagueWaves",waves);
            }
            if (site.respite != null) row.setLong("Respite",site.respite.toLong());
            if (site.plagueArena != null) row.setBoolean("PlagueRing",true);
            row.setBoolean("MirrorDone", site.mirrorDone);
            if(site.mirrorHall!=null) row.setLong("MirrorHall",site.mirrorHall.origin.toLong());
            if(site.selectionHall!=null) row.setLong("SelectionHall",site.selectionHall.origin.toLong());
            if (site.echoEntry!=null && site.echoCenter!=null) {
                row.setLong("EchoEntry",site.echoEntry.toLong());
                row.setLong("EchoCenter",site.echoCenter.toLong());
                row.setInteger("EchoStep",site.echoStep);
                row.setBoolean("FinalSelectionDone",site.selectionDone);
                row.setBoolean("EquivalentExchangeDone",site.exchangeDone);
            }
            row.setInteger("CocoonsPlaced", site.cocoons);
            if (site.queen != null) row.setUniqueId("Queen", site.queen);
            if (site.hasRooms()) {
                NBTTagList rooms = new NBTTagList();
                for (RoomEncounter room : site.rooms) rooms.appendTag(room.write());
                row.setTag("Rooms", rooms);
            }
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

    private static RoomEncounter[] readRooms(NBTTagCompound site, QueenVariant variant) {
        NBTTagList list = site.getTagList("Rooms", Constants.NBT.TAG_COMPOUND);
        if (list.tagCount() != ROOM_COUNT) return NO_ROOMS;
        RoomEncounter[] rooms = new RoomEncounter[ROOM_COUNT];
        for (int i = 0; i < rooms.length; i++) {
            AbyssGuardian guardian = variant == QueenVariant.ABYSS && site.hasKey("AbyssFoyer", Constants.NBT.TAG_COMPOUND)
                    ? ABYSS_ROOM_GUARDIANS[i] : null;
            RoomEncounter room = RoomEncounter.read(i + 1, list.getCompoundTagAt(i), variant, guardian);
            boolean puzzleRoom = variant == QueenVariant.PLAGUE && site.hasKey("Overflow", Constants.NBT.TAG_COMPOUND)
                    || variant == QueenVariant.ABYSS && site.hasKey("AbyssLight", Constants.NBT.TAG_INT);
            if (room == null || i == ROOM_COUNT - 1 && room.pads.length == 0 && !puzzleRoom) return NO_ROOMS;
            rooms[i] = room;
        }
        return rooms;
    }

    private enum AbyssGuardian {
        HOOK, SHIELD, HAMMER, BOULDER, DRILL;

        EntitySpider create(WorldServer world) {
            switch (this) {
                case HOOK: return new EntityHookSpider(world);
                case SHIELD: return new EntityShieldbearerSpider(world);
                case HAMMER: return new EntityHammerSpider(world);
                case BOULDER: return new EntityBoulderSpider(world);
                case DRILL: return new EntityDrillSpider(world);
                default: throw new AssertionError(this);
            }
        }
    }

    private static final AbyssGuardian[] ABYSS_ROOM_GUARDIANS = {
            AbyssGuardian.SHIELD, AbyssGuardian.HAMMER, AbyssGuardian.BOULDER, AbyssGuardian.DRILL
    };

    private static final class RoomEncounter {
        private static final int ABYSS_GUARDIANS = 3;
        final int number;
        final AxisAlignedBB bounds, nearby;
        final BlockPos gate, min, max;
        final BlockPos[] pads;
        final Map<UUID, Enemy> enemies = new LinkedHashMap<>();
        boolean started, cleared;
        int failedSpawns, abyssSpawned;
        boolean layered;
        private boolean lampNotice;
        int abyssWave=1;
        AbyssGuardian guardian;
        long nextAbyssArrival;

        RoomEncounter(int number, AxisAlignedBB bounds, BlockPos gate, BlockPos[] pads) {
            this.number = number;
            this.bounds = bounds;
            this.nearby = bounds.grow(6, 3, 6);
            this.gate = gate;
            this.min = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
            this.max = new BlockPos(MathHelper.ceil(bounds.maxX) - 1, MathHelper.ceil(bounds.maxY) - 1,
                    MathHelper.ceil(bounds.maxZ) - 1);
            this.pads = pads;
        }

        private int waveSize() { return Math.min(number + 1, ROOM_COUNT); }

        private boolean usesAbyssSequence(QueenVariant variant) {
            return variant == QueenVariant.ABYSS && (guardian != null || number == 1);
        }

        private boolean hasPendingAbyssSpiders(QueenVariant variant) {
            return usesAbyssSequence(variant) && abyssSpawned < (layered?6:ABYSS_GUARDIANS);
        }

        void tick(WorldServer world, QueenDungeons data, QueenVariant variant) {
            EntityPlayer visitor = null;
            boolean observed = false;
            for (EntityPlayer player : world.playerEntities) {
                if (!canFight(player) || !contains(nearby, player)) continue;
                observed = true;
                if (contains(bounds, player)) {
                    visitor = player;
                    break;
                }
            }
            boolean loaded = observed && world.isAreaLoaded(min, max, false);
            if (!started) {
                if (visitor != null && loaded) {
                    if (usesAbyssSequence(variant)) spawnAbyssGuardian(world, data, visitor);
                    else start(world, data, variant, visitor);
                }
                return;
            }

            Iterator<Map.Entry<UUID, Enemy>> iterator = enemies.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<UUID, Enemy> entry = iterator.next();
                Enemy enemy = entry.getValue();
                Entity mob = world.getEntityFromUuid(entry.getKey());
                if (mob instanceof EntitySpider && mob.isEntityAlive()) {
                    EntitySpider spider = (EntitySpider) mob;
                    enemy.missing = 0;
                    if (loaded && !contains(bounds, spider)) returnToRoom(world, spider);
                    if (enemy.follow(spider)) data.markDirty();
                    net.minecraft.entity.EntityLivingBase target = visitor == null ? null : nearestTarget(world, spider, visitor);
                    // This tick is not used by the running generator defense. The room lead
                    // already refreshes vanilla AI; special spiders still own their attack locks.
                    if (loaded && contains(bounds, spider)) {
                        target = DungeonRetaliation.prefer(spider, target,
                                candidate -> candidate.world == world && contains(bounds, candidate));
                    }
                    if (spider.getAttackTarget() != target) spider.setAttackTarget(target);
                } else if ((mob == null || mob.isDead) && loaded && world.isBlockLoaded(enemy.lastPosition, false)) {
                    // An absent UUID is not a kill. Recover only after repeated checks with its chunk and the room loaded.
                    if (++enemy.missing >= RETRIES) {
                        iterator.remove();
                        if (layered) abyssSpawned=Math.max(0,abyssSpawned-1);
                        data.markDirty();
                    }
                } else {
                    enemy.missing = 0;
                }
            }
            if (layered) {
                if (enemies.isEmpty() && !hasPendingAbyssSpiders(variant)) {
                    clear(world,data);
                } else if (visitor!=null && loaded && world.getTotalWorldTime()>=nextAbyssArrival) {
                    int limit=abyssWave*(abyssWave+1)/2;
                    if (abyssSpawned>=limit && enemies.isEmpty() && abyssWave<3) {
                        abyssWave++;
                        limit=abyssWave*(abyssWave+1)/2;
                        data.markDirty();
                    }
                    if (abyssSpawned<limit) spawnAbyssGuardian(world,data,visitor);
                }
                return;
            }
            boolean waitingForPartner = guardian != null && abyssSpawned == 2;
            if (enemies.isEmpty() && !hasPendingAbyssSpiders(variant)) clear(world, data);
            else if ((enemies.isEmpty() || waitingForPartner) && hasPendingAbyssSpiders(variant)
                    && visitor != null && loaded && world.getTotalWorldTime() >= nextAbyssArrival)
                spawnAbyssGuardian(world, data, visitor);
        }

        private void spawnAbyssGuardian(WorldServer world, QueenDungeons data, EntityPlayer visitor) {
            if (abyssSpawned >= (layered?6:ABYSS_GUARDIANS)) return;
            EntitySpider spider;
            if (guardian != null) spider = guardian.create(world);
            else switch (abyssSpawned) {
                case 0: spider = new EntityShieldbearerSpider(world); break;
                case 1: spider = new EntityHookSpider(world); break;
                case 2: spider = new EntityDrillSpider(world); break;
                default: return;
            }
            if (!spawnGuardian(world,spider,abyssSpawned)) return;
            spider.setAttackTarget(visitor);
            abyssSpawned++;
            nextAbyssArrival = world.getTotalWorldTime() + 20;
            if (!started) tellNearby(world, "started");
            started = true;
            data.markDirty();
        }

        private boolean spawnGuardian(WorldServer world,EntitySpider spider,int offset) {
            for (int i = 0; i < pads.length; i++) {
                BlockPos pad = pads[(i + offset) % pads.length];
                if (!ServantAi.safeGround(world, pad)) continue;
                spider.setPosition(pad.getX() + .5, pad.getY(), pad.getZ() + .5);
                if (!Servants.hasRoom(spider, world, spider.getEntityBoundingBox())) continue;
                spider.enablePersistence();
                spider.getEntityData().setLong(ROOM_GATE, gate.toLong());
                UUID id = spider.getUniqueID();
                enemies.put(id, new Enemy(pad));
                if (!world.spawnEntity(spider)) {
                    enemies.remove(id);
                    return false;
                }
                world.spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                        spider.posX, spider.posY + .4, spider.posZ, 12, .45, .3, .45, .06);
                return true;
            }
            return false;
        }

        void tickDefense(WorldServer world,QueenDungeons data,AbyssLightRoom lights) {
            AbyssGeneratorDefense defense=lights.defense;
            if (world.getDifficulty()==EnumDifficulty.PEACEFUL) {
                for (UUID id:enemies.keySet()) {
                    Entity enemy=world.getEntityFromUuid(id);
                    if (enemy!=null) enemy.setDead();
                }
                enemies.clear();
                finishDefense(world,data,lights);
                return;
            }
            if (!world.playerEntities.stream().anyMatch(p->canFight(p) && contains(bounds,p)) || !world.isAreaLoaded(min,max,false)) return;
            Iterator<Map.Entry<UUID,Enemy>> tracked=enemies.entrySet().iterator();
            boolean changed=false;
            while (tracked.hasNext()) {
                Map.Entry<UUID,Enemy> entry=tracked.next();
                Entity mob=world.getEntityFromUuid(entry.getKey());
                Enemy enemy=entry.getValue();
                if (mob instanceof EntityDrillSpider && mob.isEntityAlive()) {
                    EntityDrillSpider spider=(EntityDrillSpider)mob;
                    enemy.missing=0;
                    if (!contains(bounds,spider)) returnToRoom(world,spider);
                    changed|=enemy.follow(spider);
                    spider.assaultGenerator(defense.generator(), null);
                } else if (world.isBlockLoaded(enemy.lastPosition,false) && ++enemy.missing>=RETRIES) {
                    tracked.remove();
                    defense.spawned=Math.max(0,defense.spawned-1);
                    changed=true;
                }
            }
            long now=world.getTotalWorldTime();
            changed|=defense.advance(now);
            changed|=defense.nextWave(enemies.isEmpty());
            if (defense.spawned<defense.wave) {
                EntityDrillSpider spider=new EntityDrillSpider(world);
                EntityPlayer visitor=world.playerEntities.stream().filter(p->canFight(p) && contains(bounds,p)).findFirst().orElse(null);
                spider.assaultGenerator(defense.generator(),(defense.spawned&1)==1?visitor:null);
                if (spawnGuardian(world,spider,defense.spawned+defense.wave)) {
                    started=true;
                    defense.spawned++;
                    changed=true;
                }
            }
            if (changed) data.markDirty();
            if (defense.done(enemies.isEmpty())) {
                finishDefense(world,data,lights);
                return;
            }
            lights.apply(world);
            for (EntityPlayer player:world.playerEntities)
                if (canFight(player) && contains(bounds,player)) defense.report(player,now);
        }

        private void finishDefense(WorldServer world,QueenDungeons data,AbyssLightRoom lights) {
            lights.defense.charge=100;
            lights.powered=AbyssLightRoom.COMPLETE;
            clear(world,data);
            lights.defense.install(world);
            lights.apply(world);
            for (EntityPlayer player:world.playerEntities)
                if (canFight(player) && contains(bounds,player)) {
                    AbyssGeneratorDefense.notice(player,"complete");
                    if (!lights.defense.struck && player instanceof EntityPlayerMP)
                        SystemQuests.hidden((EntityPlayerMP)player,SystemQuests.Quest.CLEAN_CURRENT);
                }
        }

        private EntityPlayer nearestTarget(WorldServer world, EntitySpider spider, EntityPlayer first) {
            EntityPlayer target = first;
            double distance = spider.getDistanceSq(first);
            for (EntityPlayer player : world.playerEntities) {
                if (player == first || !contains(bounds, player) || !canFight(player)) continue;
                double candidate = spider.getDistanceSq(player);
                if (candidate < distance) {
                    target = player;
                    distance = candidate;
                }
            }
            return target;
        }

        private void start(WorldServer world, QueenDungeons data, QueenVariant variant, EntityPlayer visitor) {
            int size = waveSize();
            boolean hammer = variant == QueenVariant.ABYSS && number == AbyssHammerAlcove.STAGE + 1 && pads.length == 1;
            for (BlockPos pad : pads) {
                if (!ServantAi.safeGround(world, pad)) continue;
                EntitySpider spider = hammer ? new EntityHammerSpider(world)
                        : variant == QueenVariant.ABYSS ? new EntityBoulderSpider(world)
                        : variant == QueenVariant.PLAGUE ? new EntityCaveSpider(world) : new EntitySpider(world);
                spider.setPosition(pad.getX() + .5, pad.getY(), pad.getZ() + .5);
                if (!Servants.hasRoom(spider, world, spider.getEntityBoundingBox())) continue;
                EnumParticleTypes particle;
                if (hammer) {
                    spider.enablePersistence();
                    spider.setHealth(spider.getMaxHealth());
                    particle = EnumParticleTypes.SMOKE_LARGE;
                } else particle = configure(spider, variant);
                spider.getEntityData().setLong(ROOM_GATE, gate.toLong());
                UUID id = spider.getUniqueID();
                enemies.put(id, new Enemy(pad));
                if (!world.spawnEntity(spider)) {
                    enemies.remove(id);
                    continue;
                }
                spider.setAttackTarget(visitor);
                world.spawnParticle(particle, spider.posX, spider.posY + .4, spider.posZ, 12, .45, .3, .45, .06);
                if (enemies.size() >= size) break;
            }
            data.markDirty();
            if (!enemies.isEmpty()) {
                // Freeze the cohort: only UUIDs accepted by the world count, and deaths never add more spiders.
                started = true;
                tellNearby(world, hammer ? "hammer" : "started");
            } else if (++failedSpawns >= RETRIES) {
                clear(world, data);
            }
        }

        private EnumParticleTypes configure(EntitySpider spider, QueenVariant variant) {
            double health = 12 + number * 3;
            double speed = .28 + number * .012;
            double damage = 2 + number * .75;
            double armor = 0;
            EnumParticleTypes particle;
            switch (variant) {
                case CRIMSON:
                    health += 6;
                    armor = number;
                    particle = EnumParticleTypes.FLAME;
                    break;
                case PLAGUE:
                    particle = EnumParticleTypes.SLIME;
                    break;
                case VOID:
                    speed += .06;
                    particle = EnumParticleTypes.PORTAL;
                    break;
                case ABYSS:
                    health += 4;
                    damage += 1;
                    armor = number + 1;
                    particle = EnumParticleTypes.SMOKE_LARGE;
                    break;
                default: throw new AssertionError(variant);
            }
            spider.enablePersistence();
            spider.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(health);
            spider.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(speed);
            spider.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(damage);
            spider.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(armor);
            spider.setHealth(spider.getMaxHealth());
            return particle;
        }

        private void returnToRoom(WorldServer world, EntitySpider spider) {
            AxisAlignedBB body = spider.getEntityBoundingBox();
            for (BlockPos pad : pads) {
                if (!ServantAi.safeGround(world, pad)) continue;
                double x = pad.getX() + .5, y = pad.getY(), z = pad.getZ() + .5;
                if (!Servants.hasRoom(spider, world, body.offset(x - spider.posX, y - spider.posY, z - spider.posZ))) continue;
                spider.getNavigator().clearPath();
                spider.setPositionAndUpdate(x, y, z);
                return;
            }
        }

        private void clear(WorldServer world, QueenDungeons data) {
            Site lampSite=data.byGate.get(gate);
            if (lampSite!=null && lampSite.abyssPuzzles!=null && lampSite.rooms.length>AbyssRoomPuzzles.LAMP_HALL
                    && lampSite.rooms[AbyssRoomPuzzles.LAMP_HALL]==this && !lampSite.abyssPuzzles.lampsDone()) {
                // The hammers are down, but the lamp hall also wants every lamp lit.
                if (!lampNotice) {
                    lampNotice=true;
                    for (EntityPlayer player:world.playerEntities) if (contains(bounds,player))
                        AbyssRoomPuzzles.say(player,"lamps_wait");
                }
                return;
            }
            cleared = true;
            data.markDirty();
            world.playSound(null, gate, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1, .9F);
            tellNearby(world, "cleared");
            Site site=data.byGate.get(gate);
            if (site!=null && site.abyssPuzzles!=null && site.boulderEncounter()==this) {
                site.abyssPuzzles.applyRunes(world,true,site.boulders.dark());
                for (EntityPlayer player:world.playerEntities) if (contains(bounds,player))
                    AbyssRoomPuzzles.say(player,"rune_hint");
            }
        }

        private void tellNearby(WorldServer world, String key) {
            TextComponentTranslation message = null;
            for (EntityPlayer player : world.playerEntities) {
                if (!canFight(player) || !contains(nearby, player)) continue;
                if (message == null) message = new TextComponentTranslation(ROOM + key, number);
                if (player instanceof EntityPlayerMP) BestiaryProgressNetwork.sendNotice((EntityPlayerMP) player, "cleared".equals(key) ? 2 : 1,
                        new TextComponentTranslation(ROOM + ("cleared".equals(key) ? "cleared.title" : "started.title"), number), message);
            }
        }

        NBTTagCompound write() {
            NBTTagCompound row = new NBTTagCompound();
            row.setTag("Bounds", box(bounds));
            row.setLong("Gate", gate.toLong());
            NBTTagList spawns = new NBTTagList();
            for (BlockPos pad : pads) spawns.appendTag(new NBTTagLong(pad.toLong()));
            row.setTag("Pads", spawns);
            row.setBoolean("Started", started);
            row.setBoolean("Cleared", cleared);
            row.setInteger("FailedSpawns", failedSpawns);
            if (abyssSpawned > 0) row.setInteger("AbyssSpawned", abyssSpawned);
            if (layered) row.setInteger("AbyssWave",abyssWave);
            NBTTagList tracked = new NBTTagList();
            for (Map.Entry<UUID, Enemy> entry : enemies.entrySet()) {
                NBTTagCompound mob = new NBTTagCompound();
                mob.setUniqueId("Id", entry.getKey());
                mob.setLong("LastPosition", entry.getValue().lastPosition.toLong());
                tracked.appendTag(mob);
            }
            row.setTag("Enemies", tracked);
            return row;
        }

        @Nullable
        static RoomEncounter read(int number, NBTTagCompound row, QueenVariant variant, @Nullable AbyssGuardian guardian) {
            AxisAlignedBB bounds = box(row.getCompoundTag("Bounds"));
            NBTTagList spawns = row.getTagList("Pads", Constants.NBT.TAG_LONG);
            if (bounds == null || !row.hasKey("Gate", Constants.NBT.TAG_LONG)) return null;
            BlockPos[] pads = new BlockPos[spawns.tagCount()];
            for (int i = 0; i < pads.length; i++) pads[i] = BlockPos.fromLong(((NBTTagLong) spawns.get(i)).getLong());
            RoomEncounter room = new RoomEncounter(number, bounds, BlockPos.fromLong(row.getLong("Gate")), pads);
            room.guardian = guardian;
            room.started = row.getBoolean("Started");
            room.cleared = row.getBoolean("Cleared");
            room.failedSpawns = row.getInteger("FailedSpawns");
            room.layered=row.hasKey("AbyssWave",Constants.NBT.TAG_INT) && guardian!=null;
            room.abyssWave=MathHelper.clamp(row.getInteger("AbyssWave"),1,3);
            room.abyssSpawned = MathHelper.clamp(row.getInteger("AbyssSpawned"), 0, room.layered?6:ABYSS_GUARDIANS);
            if (room.started && !room.cleared) {
                NBTTagList tracked = row.getTagList("Enemies", Constants.NBT.TAG_COMPOUND);
                int capacity=room.layered?3:room.waveSize();
                for (int i = 0; i < tracked.tagCount() && room.enemies.size() < capacity; i++) {
                    NBTTagCompound mob = tracked.getCompoundTagAt(i);
                    if (mob.hasUniqueId("Id") && mob.hasKey("LastPosition", Constants.NBT.TAG_LONG)) {
                        room.enemies.put(mob.getUniqueId("Id"), new Enemy(BlockPos.fromLong(mob.getLong("LastPosition"))));
                    }
                }
                room.cleared = room.enemies.isEmpty() && !room.hasPendingAbyssSpiders(variant);
            }
            return room;
        }
    }

    private static final class Enemy {
        BlockPos lastPosition;
        int missing;

        Enemy(BlockPos lastPosition) { this.lastPosition = lastPosition; }

        boolean follow(Entity mob) {
            if ((MathHelper.floor(mob.posX) >> 4) == (lastPosition.getX() >> 4)
                    && (MathHelper.floor(mob.posZ) >> 4) == (lastPosition.getZ() >> 4)) return false;
            lastPosition = new BlockPos(mob);
            return true;
        }
    }

    static final class Site {
        final QueenVariant variant;
        final BlockPos entry, home, rematch;
        final AxisAlignedBB bounds, arena;
        /** The lobby where visitors arrive, when the lair has one. */
        @Nullable BlockPos lobby;
        BlockPos arrival() { return lobby != null ? lobby : entry; }
        private final RoomEncounter[] rooms;
        @Nullable UUID queen;
        boolean defeated;
        boolean mirrorDone;
        EntityMirrorTrial mirror;
        BlockPos echoEntry, echoCenter;
        final EntityEchoVault[] echoFixtures=new EntityEchoVault[EquivalentExchange.ALTAR+1];
        TrialHall selectionHall,mirrorHall;
        boolean selectionDone, exchangeDone;
        long exchangePulse;
        int echoStep, echoPrevious;
        long echoPulse;
        int cocoons;
        PlaguePumpRoom pump;
        PlagueGallery gallery;
        PlagueOssuary ossuary;
        PlagueOverflow overflow;
        BlockPos respite;
        PlagueArena plagueArena;
        AbyssLightRoom abyssLight;
        AbyssArenaLights arenaLights;
        AbyssBoulderRoom boulders;
        AbyssRoomPuzzles abyssPuzzles;
        RoomEncounter abyssFoyer;
        PlagueSpiderWave[] waves;
        long nextRespiteSound;

        private Site(QueenVariant variant, BlockPos entry, BlockPos home, BlockPos rematch, AxisAlignedBB bounds,
                     AxisAlignedBB arena, RoomEncounter[] rooms) {
            this.variant = variant;
            this.entry = entry;
            this.home = home;
            this.rematch = rematch;
            this.bounds = bounds;
            this.arena = arena;
            this.rooms = rooms;
        }

        // An empty legacy room list must not be mistaken for an intentional direct route.
        boolean voidInterim;
        VoidWing voidWing;
        boolean hasRoute() { return voidWing != null || voidInterim || hasRooms(); }
        LairSoundscape.Scene greenMusic(WorldServer world, EntityPlayerMP listener) {
            if (contains(arena, listener)) {
                Entity boss = defeated || queen == null ? null : world.getEntityFromUuid(queen);
                boolean battle = boss instanceof EntitySpiderQueen && boss.isEntityAlive()
                        && ((EntitySpiderQueen) boss).variant() == QueenVariant.PLAGUE
                        && !((EntitySpiderQueen) boss).isSummonedQueen()
                        && ((EntitySpiderQueen) boss).soundScene(listener).fighting();
                return LairSoundscape.greenScene(6, battle);
            }
            EnumFacing dir = facing();
            if (rooms.length == 0 || beforeFirstRoom(dir, listener))
                return LairSoundscape.greenScene(0, greenBattle(world, listener, 0));
            for (int i = 0; i < Math.min(4, rooms.length); i++) {
                if (respiteDepth(rooms[i].gate, dir, listener.posX, listener.posZ) >= -.5)
                    return LairSoundscape.greenScene(i + 1, greenBattle(world, listener, i + 1));
            }
            return LairSoundscape.greenScene(5, false);
        }

        private boolean greenBattle(WorldServer world, EntityPlayerMP listener, int zone) {
            if (!canFight(listener) || defeated) return false;
            int room = zone - 1;
            PlagueSpiderWave wave = waves == null || zone >= waves.length ? null : waves[zone];
            if (wave != null && !world.getEntitiesWithinAABB(EntityLiving.class, wave.bounds,
                    mob -> mob.isEntityAlive() && wave.tracks(mob.getUniqueID()) && Servants.ownerOf(mob) == null).isEmpty()) return true;
            if (room < 0 || room >= rooms.length) return false;
            if (room == 1 && gallery != null && !world.getEntitiesWithinAABB(EntityLiving.class, gallery.fightArea(),
                    mob -> mob.isEntityAlive() && gallery.owns(mob.getUniqueID()) && Servants.ownerOf(mob) == null).isEmpty()) return true;
            if (room == 2 && ossuary != null && !world.getEntitiesWithinAABB(EntityLiving.class, ossuary.fightArea(),
                    mob -> mob.isEntityAlive() && ossuary.owns(mob.getUniqueID()) && Servants.ownerOf(mob) == null).isEmpty()) return true;
            return defending(world, rooms[room]);
        }

        /** Read-only scoring. Project onto saved gates rather than hard-coding
         * coordinates: the older compact halls and all four facings still work. */
        LairSoundscape.Scene abyssMusic(WorldServer world, EntityPlayerMP listener) {
            if (contains(arena, listener)) {
                Entity boss = defeated || queen == null ? null : world.getEntityFromUuid(queen);
                boolean battle = boss instanceof EntitySpiderQueen && ((EntitySpiderQueen) boss).variant() == QueenVariant.ABYSS
                        && !((EntitySpiderQueen) boss).isSummonedQueen() && ((EntitySpiderQueen) boss).fighting();
                return LairSoundscape.abyssScene(6, battle);
            }
            EnumFacing dir = facing();
            if (abyssFoyer != null && respiteDepth(abyssFoyer.gate, dir, listener.posX, listener.posZ) >= -.5)
                return LairSoundscape.abyssScene(0, defending(world, abyssFoyer));
            if (abyssFoyer == null && (rooms.length == 0 || beforeFirstRoom(dir, listener)))
                return LairSoundscape.abyssScene(0, false);
            for (int i = 0; i < Math.min(ROOM_COUNT, rooms.length); i++) {
                RoomEncounter room = rooms[i];
                if (respiteDepth(room.gate, dir, listener.posX, listener.posZ) < -.5) continue;
                boolean battle = defending(world, room);
                if (i == ROOM_COUNT - 1 && abyssLight != null && abyssLight.defense != null)
                    battle &= abyssLight.defense.running && !abyssLight.complete();
                return LairSoundscape.abyssScene(i + 1, battle);
            }
            // No scripted encounter in the passage. Only a genuine engagement
            // against this listener can change its score, not a prop or pet.
            boolean pursuit = false;
            if (canFight(listener)) {
                for (net.minecraft.entity.EntityLiving enemy : world.getEntitiesWithinAABB(net.minecraft.entity.EntityLiving.class,
                        listener.getEntityBoundingBox().grow(10, 5, 10))) {
                    if (enemy.isEntityAlive() && enemy.getAttackTarget() == listener && Servants.ownerOf(enemy) == null
                            && contains(bounds, enemy) && enemy.canEntityBeSeen(listener)) {
                        pursuit = true;
                        break;
                    }
                }
            }
            return LairSoundscape.abyssScene(5, pursuit);
        }

        private boolean beforeFirstRoom(EnumFacing dir, EntityPlayer player) {
            AxisAlignedBB box = rooms[0].bounds;
            switch (dir) {
                case NORTH: return player.posZ >= box.maxZ;
                case SOUTH: return player.posZ < box.minZ;
                case EAST: return player.posX < box.minX;
                default: return player.posX >= box.maxX;
            }
        }

        private boolean defending(WorldServer world, RoomEncounter room) {
            if (defeated || !room.started || room.cleared || room.enemies.isEmpty()) return false;
            for (UUID id : room.enemies.keySet()) {
                Entity mob = world.getEntityFromUuid(id);
                if (mob instanceof EntitySpider && mob.isEntityAlive() && contains(room.nearby, mob)) {
                    // Generator attackers can target the machine instead of a player.
                    if (((EntitySpider) mob).getAttackTarget() != null || (abyssLight != null && room == finalRoom()
                            && abyssLight.defense != null && abyssLight.defense.running)) return true;
                    for (EntityPlayer player : world.playerEntities)
                        if (canFight(player) && contains(room.bounds, player)) return true;
                }
            }
            return false;
        }

        boolean hasRooms() { return rooms.length != 0; }

        boolean wideAbyss() {
            return Math.min(bounds.maxX - bounds.minX, bounds.maxZ - bounds.minZ) >= QueenDungeonBuilder.ABYSS_HALF_WIDTH * 2;
        }

        private RoomEncounter finalRoom() { return rooms[rooms.length - 1]; }

        private RoomEncounter boulderEncounter() { return rooms[AbyssBoulderRoom.STAGE]; }
        AxisAlignedBB boulderHall() { return boulderEncounter().bounds; }

        private void setupAbyssPuzzles() {
            abyssPuzzles=new AbyssRoomPuzzles(home,facing(),rooms[AbyssRoomPuzzles.MIRROR_HALL].gate,
                    rooms[AbyssRoomPuzzles.LAMP_HALL].gate,boulderEncounter().gate,abyssFoyer.gate);
            abyssFoyer.layered=true;
            for (int i=0;i<rooms.length-1;i++) rooms[i].layered=true;
        }

        @Nullable
        private String puzzleHint(int index) {
            if (index == 0 && pump != null && pump.stage != PlaguePumpRoom.COMPLETE) return "pump";
            if (index == 1 && gallery != null && !gallery.complete()) return "gallery";
            if (index == 2 && ossuary != null && !ossuary.complete()) return "ossuary";
            if (index == 3 && overflow != null && !overflow.complete()) return "overflow";
            if (index == AbyssBoulderRoom.STAGE && boulders != null && !boulderEncounter().started) return "boulder";
            if (abyssPuzzles!=null && index==AbyssRoomPuzzles.MIRROR_HALL && !abyssPuzzles.beamSolved) return "abyss_mirrors";
            if (abyssPuzzles!=null && index==AbyssRoomPuzzles.LAMP_HALL && !abyssPuzzles.lampsDone()) return "abyss_lamps";
            if (index == rooms.length - 1 && abyssLight != null && !abyssLight.complete())
                return abyssLight.defense==null?"power":"generator_defense";
            return null;
        }

        private boolean puzzleDone(int room) {
            switch(room) {
                case 0: return pump.stage==PlaguePumpRoom.COMPLETE;
                case 1: return gallery.cleared();
                case 2: return ossuary.cleared();
                case 3: return overflow.complete();
                default: return false;
            }
        }

        private boolean waveDone(int room) {
            return waves==null || waves[room+1].done() && (room!=0 || waves[0].done());
        }

        private void initWaves(@Nullable NBTTagCompound saved) {
            if(variant!=QueenVariant.PLAGUE || rooms.length!=4 || pump==null || gallery==null || ossuary==null || overflow==null) return;
            EnumFacing face=pump.forward;
            BlockPos a=SpiderLairLayout.at(entry,face,-12,0,1),b=SpiderLairLayout.at(entry,face,12,8,18);
            AxisAlignedBB foyer=new AxisAlignedBB(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ()),
                    Math.max(a.getX(),b.getX())+1,b.getY()+1,Math.max(a.getZ(),b.getZ())+1);
            PlagueSpiderWave.Kind[] kinds=PlagueSpiderWave.Kind.values();
            BlockPos[] origins={entry.down(),pump.origin,gallery.origin,ossuary.origin,overflow.origin};
            waves=new PlagueSpiderWave[kinds.length];
            NBTTagCompound progress=saved==null?new NBTTagCompound():saved.getCompoundTag("PlagueWaves");
            for(int i=0;i<waves.length;i++) {
                PlagueSpiderWave wave=new PlagueSpiderWave(kinds[i],origins[i],face,i==0?foyer:rooms[i-1].bounds);
                if(progress.hasKey(kinds[i].name())) wave.read(progress.getCompoundTag(kinds[i].name()));
                else if(saved!=null && (defeated || rooms[Math.max(0,i-1)].cleared)) wave.completed();
                waves[i]=wave;
            }
            for(int i=0;i<rooms.length;i++) rooms[i].cleared=puzzleDone(i) && waveDone(i);
        }

        @Nullable
        private RoomEncounter nextRoom() {
            if (abyssFoyer != null && !abyssFoyer.cleared) return abyssFoyer;
            for (RoomEncounter room : rooms) {
                if (!room.cleared || abyssPuzzles!=null && room==boulderEncounter() && !abyssPuzzles.runeSolved()) return room;
            }
            if (abyssLight != null && !abyssLight.complete()) return finalRoom();
            return null;
        }

        EnumFacing facing() {
            return EnumFacing.getFacingFromVector(home.getX() - entry.getX(), 0, home.getZ() - entry.getZ());
        }
    }
}
