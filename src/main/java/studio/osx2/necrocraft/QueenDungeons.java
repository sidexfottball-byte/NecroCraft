package studio.osx2.necrocraft;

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
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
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
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class QueenDungeons extends WorldSavedData {
    private static final String DATA = "necrocraft_queen_dungeons";
    private static final String REMATCH = "necrocraft.dungeon.rematch.";
    private static final String ROOM = "necrocraft.dungeon.room.";
    private static final String ROOM_GATE = "NecroQueenDungeonRoomGate";
    private static final int ROOM_COUNT = 4;
    private static final int RETRIES = 5;
    private static final RoomEncounter[] NO_ROOMS = new RoomEncounter[0];
    private final Map<BlockPos, Site> byHome = new LinkedHashMap<>();
    private final Map<BlockPos, Site> byRematch = new LinkedHashMap<>();
    private final Map<BlockPos, Site> byGate = new LinkedHashMap<>();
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
        RoomEncounter[] rooms = new RoomEncounter[plan.rooms.length];
        for (int i = 0; i < rooms.length; i++) {
            QueenDungeonBuilder.Room room = plan.rooms[i];
            rooms[i] = new RoomEncounter(i + 1, room.bounds, room.gate, room.spawns);
        }
        Site site = new Site(plan.variant, plan.entry, plan.home, plan.rematch, plan.bounds, plan.arena, rooms);
        site.echoEntry=plan.echoEntry;
        site.echoCenter=plan.echoCenter;
        site.pump = plan.pump;
        site.gallery = plan.gallery;
        site.ossuary = plan.ossuary;
        site.overflow = plan.overflow;
        site.respite = plan.respite;
        site.plagueArena = plan.plagueArena;
        data.insert(site);
        data.markDirty();
    }

    private void insert(Site site) {
        byHome.put(site.home, site);
        byRematch.put(site.rematch, site);
        for (RoomEncounter room : site.rooms) byGate.put(room.gate, site);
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
        for (Site site : sites(world)) if (site.hasRooms() && site.entry.equals(entry)) return true;
        return false;
    }

    @Nullable
    private static Site nearest(WorldServer world, EntityPlayerMP player, QueenVariant variant, boolean expandedOnly) {
        Site nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (Site site : sites(world)) {
            if (site.variant != variant || expandedOnly && !site.hasRooms()) continue;
            double candidate = player.getDistanceSqToCenter(site.entry);
            if (candidate < distance) {
                distance = candidate;
                nearest = site;
            }
        }
        return nearest;
    }

    static boolean canPass(WorldServer world, BlockPos gateRoot, EntityPlayer player) {
        if (player.isSpectator()) return true;
        Site site = get(world).byGate.get(gateRoot);
        if (site == null) return true;
        if (site.ossuary != null && site.rooms[2].gate.equals(gateRoot) && !site.ossuary.complete()) {
            player.sendMessage(new TextComponentTranslation("necrocraft.ossuary.riddle"));
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.progress",site.ossuary.progress()),true);
            return false;
        }
        if (site.overflow != null && site.rooms[3].gate.equals(gateRoot) && !site.overflow.complete()) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.overflow.hint"),true);
            return false;
        }
        if (player.isCreative()) return true;
        if (site.pump != null && !site.rooms[0].cleared) {
            player.sendStatusMessage(new TextComponentTranslation(site.pump.branched ? "necrocraft.pump.trace" : "necrocraft.pump.locked"), true);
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
            player.sendStatusMessage(site.gallery.complete()?new TextComponentTranslation("necrocraft.gallery.incubator")
                    :new TextComponentTranslation("necrocraft.gallery.progress",site.gallery.progress()),true);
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
        return site != null && (site.pump != null && site.rooms[0].gate.equals(pos) && site.rooms[0].cleared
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
            if (room.stop()) {
                site.rooms[3].cleared=true;
                data.markDirty();
                room.apply(world);
                world.playSound(null,pos,SoundEvents.BLOCK_IRON_DOOR_CLOSE,SoundCategory.BLOCKS,1,.8F);
                for (EntityPlayer nearby:world.playerEntities) if (contains(site.rooms[3].nearby,nearby))
                    nearby.sendStatusMessage(new TextComponentTranslation("necrocraft.overflow.open"),true);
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
                    site.rooms[2].cleared=room.cleared();
                    data.markDirty();
                    room.apply(world);
                    world.playSound(null,pos,SoundEvents.BLOCK_NOTE_CHIME,SoundCategory.BLOCKS,1,1);
                    for (EntityPlayer nearby:world.playerEntities) if (contains(site.rooms[2].bounds,nearby)) {
                        nearby.sendStatusMessage(new TextComponentTranslation(room.cleared() ? "necrocraft.ossuary.open" :
                                room.complete() ? "necrocraft.ossuary.guardian" : "necrocraft.ossuary.progress",room.progress()),true);
                    }
                    break;
                case WRONG:
                    world.playSound(null,pos,SoundEvents.BLOCK_NOTE_BASS,SoundCategory.BLOCKS,.55F,.7F);
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.ossuary.wrong",room.progress()),true);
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
            if (!site.rooms[0].cleared || gallery.complete() || !gallery.touch(index)) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.progress",gallery.progress()),true);
                return;
            }
            data.markDirty();
            if (gallery.trap(index) && world.getDifficulty() != EnumDifficulty.PEACEFUL) {
                BlockPos feet = pos.down().offset(gallery.forward);
                EntityCaveSpider spider = new EntityCaveSpider(world);
                spider.setPosition(feet.getX()+.5,feet.getY(),feet.getZ()+.5);
                if (ServantAi.safeGround(world,feet) && Servants.hasRoom(spider,world,spider.getEntityBoundingBox()) && world.spawnEntity(spider)) {
                    if (canFight(player)) spider.setAttackTarget(player);
                }
            }
            world.playSound(null,pos,gallery.active(index) ? SoundEvents.BLOCK_TRIPWIRE_DETACH : SoundEvents.BLOCK_CLOTH_BREAK,
                    SoundCategory.BLOCKS,.8F,1.05F);
            if (gallery.active(index)) {
                for (EntityPlayer nearby : world.playerEntities) if (contains(site.rooms[1].bounds,nearby)) {
                    nearby.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.progress",gallery.progress()),true);
                }
            } else player.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.decoy"),true);
            gallery.apply(world);
            if (gallery.tickFight(world)) data.markDirty();
            site.rooms[1].cleared=gallery.cleared();
            if(gallery.complete() && !gallery.cleared()) for(EntityPlayer nearby:world.playerEntities)
                if(gallery.inside(nearby)) nearby.sendStatusMessage(new TextComponentTranslation("necrocraft.gallery.incubator"),true);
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
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.pump." + key), true);
                }
            }
        }
        pump.apply(world);
        RoomEncounter room = site.rooms[0];
        if (pump.stage == PlaguePumpRoom.COMPLETE && !room.cleared) {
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

    static boolean contains(WorldServer world, BlockPos pos) { return get(world).contains(pos); }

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

    static PlagueArena plagueArena(WorldServer world, BlockPos home) {
        Site site=get(world).byHome.get(home);
        return site==null ? null : site.plagueArena;
    }

    static boolean plaguePit(WorldServer world,BlockPos pos) {
        for (Site site:sites(world)) if (site.plagueArena!=null && site.plagueArena.pit(pos)) return true;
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
            SpiderQueenLoot.rewardEssence(player,QueenVariant.VOID);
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
                || event.world.playerEntities.isEmpty() || event.world.getTotalWorldTime() % 20 != 0) return;
        WorldServer world = (WorldServer) event.world;
        QueenDungeons data = get(world);
        for (Site site : data.byHome.values()) {
            if (site.pump != null) data.updatePump(world, site);
            if (site.gallery != null) {
                site.gallery.apply(world);
                if(site.rooms[0].cleared && site.gallery.tickFight(world)) data.markDirty();
                site.rooms[1].cleared=site.gallery.cleared();
            }
            if (site.ossuary != null) {
                if(world.playerEntities.stream().anyMatch(p -> contains(site.rooms[2].nearby,p))) site.ossuary.apply(world);
                if(site.rooms[1].cleared && site.ossuary.tickFight(world)) data.markDirty();
                site.rooms[2].cleared=site.ossuary.cleared();
            }
            if (site.overflow != null && world.playerEntities.stream().anyMatch(p -> contains(site.rooms[3].nearby,p))) site.overflow.apply(world);
            ambienceAtRespite(world,site);
            if(site.selectionHall!=null) site.selectionHall.tick(world,site);
            if(site.mirrorHall!=null) site.mirrorHall.tick(world,site);
            if (site.echoEntry != null && site.echoCenter != null && site.rooms.length>0 && site.rooms[0].cleared
                    && world.playerEntities.stream().anyMatch(p -> !p.isSpectator() && (p.getDistanceSqToCenter(site.echoEntry)<625
                            || p.getDistanceSqToCenter(site.echoCenter)<625))) {
                EntityEchoVault.ensure(world,site);
            }
            if (site.variant == QueenVariant.VOID && site.defeated
                    && (site.mirror == null || site.mirror.isDead || world.getEntityByID(site.mirror.getEntityId()) != site.mirror)
                    && world.playerEntities.stream().anyMatch(p -> canFight(p) && contains(site.arena,p))) {
                site.mirror = EntityMirrorTrial.place(world, site);
            }
            if (site.cocoons != 3 && world.playerEntities.stream().anyMatch(p -> !p.isSpectator() && contains(site.bounds,p))) {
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
                if ((site.pump == null || room != site.rooms[0]) && (site.gallery == null || room != site.rooms[1])
                        && (site.ossuary == null || room != site.rooms[2])
                        && (site.overflow == null || room != site.rooms[3])) room.tick(world, data, site.variant);
                continue;
            }
            if (site.defeated || site.queen != null && world.getEntityFromUuid(site.queen) != null) continue;
            for (EntityPlayer player : world.playerEntities) {
                if (player instanceof EntityPlayerMP && canFight(player) && contains(site.arena, player)) {
                    data.spawn(world, site);
                    break;
                }
            }
        }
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

    @Nullable
    private RoomEncounter encounter(Entity mob) {
        BlockPos gate = BlockPos.fromLong(mob.getEntityData().getLong(ROOM_GATE));
        Site site = byGate.get(gate);
        if (site != null) for (RoomEncounter room : site.rooms) if (room.gate.equals(gate)) return room;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRoomDeath(LivingDeathEvent event) {
        Entity mob = event.getEntity();
        if (!(mob instanceof EntitySpider) || !(mob.world instanceof WorldServer)
                || !mob.getEntityData().hasKey(ROOM_GATE, Constants.NBT.TAG_LONG)) return;
        WorldServer world = (WorldServer) mob.world;
        QueenDungeons data = get(world);
        RoomEncounter room = data.encounter(mob);
        if (room == null || !room.started || room.enemies.remove(mob.getUniqueID()) == null) return;
        data.markDirty();
        if (room.enemies.isEmpty()) room.clear(world, data);
    }

    @SubscribeEvent
    public static void onRoomJoin(EntityJoinWorldEvent event) {
        Entity mob = event.getEntity();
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
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.tasks.taskEntries)) {
            if (task.action instanceof EntityAIAttackMelee) spider.tasks.removeTask(task.action);
        }
        spider.tasks.addTask(4, new EntityAIAttackMelee(spider, 1, true));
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
    public static void rematch(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || event.getHand() != EnumHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        net.minecraft.block.Block markerBlock = event.getWorld().getBlockState(event.getPos()).getBlock();
        if (markerBlock != Blocks.GLOWSTONE && markerBlock != LairDecor.PLAGUE_LIGHT) return;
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
                    BlockPos.fromLong(row.getLong("Rematch")), bounds, arena, readRooms(row));
            site.defeated = row.getBoolean("Defeated");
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
            if (site.pump != null) row.setTag("Pump", site.pump.write());
            if (site.gallery != null) row.setTag("Gallery", site.gallery.write());
            if (site.ossuary != null) row.setTag("Ossuary", site.ossuary.write());
            if (site.overflow != null) row.setTag("Overflow",site.overflow.write());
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

    private static RoomEncounter[] readRooms(NBTTagCompound site) {
        NBTTagList list = site.getTagList("Rooms", Constants.NBT.TAG_COMPOUND);
        if (list.tagCount() != ROOM_COUNT) return NO_ROOMS;
        RoomEncounter[] rooms = new RoomEncounter[ROOM_COUNT];
        for (int i = 0; i < rooms.length; i++) {
            RoomEncounter room = RoomEncounter.read(i + 1, list.getCompoundTagAt(i));
            if (room == null || i == 3 && room.pads.length == 0 && !site.hasKey("Overflow",Constants.NBT.TAG_COMPOUND)) return NO_ROOMS;
            rooms[i] = room;
        }
        return rooms;
    }

    private static final class RoomEncounter {
        final int number;
        final AxisAlignedBB bounds, nearby;
        final BlockPos gate, min, max;
        final BlockPos[] pads;
        final Map<UUID, Enemy> enemies = new LinkedHashMap<>();
        boolean started, cleared;
        int failedSpawns;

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
                if (visitor != null && loaded) start(world, data, variant, visitor);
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
                    EntityPlayer target = visitor == null ? null : nearestTarget(world, spider, visitor);
                    if (spider.getAttackTarget() != target) spider.setAttackTarget(target);
                } else if ((mob == null || mob.isDead) && loaded && world.isBlockLoaded(enemy.lastPosition, false)) {
                    // An absent UUID is not a kill. Recover only after repeated checks with its chunk and the room loaded.
                    if (++enemy.missing >= RETRIES) {
                        iterator.remove();
                        data.markDirty();
                    }
                } else {
                    enemy.missing = 0;
                }
            }
            if (enemies.isEmpty()) clear(world, data);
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
            for (BlockPos pad : pads) {
                if (!ServantAi.safeGround(world, pad)) continue;
                EntitySpider spider = variant == QueenVariant.PLAGUE ? new EntityCaveSpider(world) : new EntitySpider(world);
                spider.setPosition(pad.getX() + .5, pad.getY(), pad.getZ() + .5);
                if (!Servants.hasRoom(spider, world, spider.getEntityBoundingBox())) continue;
                EnumParticleTypes particle = configure(spider, variant);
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
                tellNearby(world, "started");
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
            cleared = true;
            data.markDirty();
            world.playSound(null, gate, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1, .9F);
            tellNearby(world, "cleared");
        }

        private void tellNearby(WorldServer world, String key) {
            TextComponentTranslation message = null;
            for (EntityPlayer player : world.playerEntities) {
                if (!canFight(player) || !contains(nearby, player)) continue;
                if (message == null) message = new TextComponentTranslation(ROOM + key, number);
                player.sendMessage(message);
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
        static RoomEncounter read(int number, NBTTagCompound row) {
            AxisAlignedBB bounds = box(row.getCompoundTag("Bounds"));
            NBTTagList spawns = row.getTagList("Pads", Constants.NBT.TAG_LONG);
            if (bounds == null || !row.hasKey("Gate", Constants.NBT.TAG_LONG)) return null;
            BlockPos[] pads = new BlockPos[spawns.tagCount()];
            for (int i = 0; i < pads.length; i++) pads[i] = BlockPos.fromLong(((NBTTagLong) spawns.get(i)).getLong());
            RoomEncounter room = new RoomEncounter(number, bounds, BlockPos.fromLong(row.getLong("Gate")), pads);
            room.started = row.getBoolean("Started");
            room.cleared = row.getBoolean("Cleared");
            room.failedSpawns = row.getInteger("FailedSpawns");
            if (room.started && !room.cleared) {
                NBTTagList tracked = row.getTagList("Enemies", Constants.NBT.TAG_COMPOUND);
                for (int i = 0; i < tracked.tagCount() && room.enemies.size() < room.waveSize(); i++) {
                    NBTTagCompound mob = tracked.getCompoundTagAt(i);
                    if (mob.hasUniqueId("Id") && mob.hasKey("LastPosition", Constants.NBT.TAG_LONG)) {
                        room.enemies.put(mob.getUniqueId("Id"), new Enemy(BlockPos.fromLong(mob.getLong("LastPosition"))));
                    }
                }
                room.cleared = room.enemies.isEmpty();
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

        boolean hasRooms() { return rooms.length != 0; }

        @Nullable
        private RoomEncounter nextRoom() {
            for (RoomEncounter room : rooms) if (!room.cleared) return room;
            return null;
        }

        EnumFacing facing() {
            return EnumFacing.getFacingFromVector(home.getX() - entry.getX(), 0, home.getZ() - entry.getZ());
        }
    }
}
