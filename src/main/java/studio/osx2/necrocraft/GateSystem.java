package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.DimensionType;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Gates of ranks E to S. They open near players; behind each is a lobby, halls with doors and a boss. A gate that is not
 * closed in time breaks and lets its monsters out into the world.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GateSystem {
    static final int ID = 7742;
    private static final int STEP = 5, LIMIT = 6;
    private static final String COOLDOWN = "NecroCraftGateCooldown", INSIDE = "NecroCraftGateInside";
    static DimensionType type;

    /** Living entities and bars of the open gates; rebuilt from the records whenever needed. */
    private static final Map<String, EntityGate> TEARS = new HashMap<>();
    private static final Map<Integer, BossInfoServer> BARS = new HashMap<>();
    private static final Map<Integer, Integer> CALM = new HashMap<>();

    private GateSystem() {}

    static void register() {
        type = DimensionType.register("necro_gate", "_gate", ID, GateDimension.class, false);
        DimensionManager.registerDimension(ID, type);
    }

    static void clearSession() {
        TEARS.clear();
        BARS.clear();
        CALM.clear();
    }

    // ------------------------------------------------------------------------------------------------ opening

    /**
     * A tear on solid ground; null when the column offers none. The surface is used unless it is far above nearY: that is
     * the roof of a lair hanging in the sky, and then the spot is looked for around nearY instead.
     */
    static BlockPos ground(WorldServer world, int x, int z, int nearY) {
        BlockPos column = new BlockPos(x, 64, z);
        if (!world.isBlockLoaded(column)) return null;
        BlockPos top = world.getTopSolidOrLiquidBlock(column);
        if (top.getY() - nearY <= 64) return fits(world, top) ? top : null;
        for (int y = nearY + 24; y >= Math.max(2, nearY - 24); y--) {
            BlockPos pos = new BlockPos(x, y, z);
            if (fits(world, pos)) return pos;
        }
        return null;
    }

    /** Whether the block belongs to one of the lairs, its roof included. */
    static boolean lair(WorldServer world, BlockPos pos) {
        return QueenDungeons.contains(world, pos) || SpiderLairCommand.contains(LairEntranceData.get(world), pos);
    }

    private static boolean fits(WorldServer world, BlockPos pos) {
        if (pos.getY() < 2 || !world.getBlockState(pos.down()).getMaterial().blocksMovement()) return false;
        for (int dy = 0; dy < 4; dy++)
            if (world.getBlockState(pos.up(dy)).getMaterial().blocksMovement() || world.getBlockState(pos.up(dy)).getMaterial().isLiquid()) return false;
        return true;
    }

    static GateData.Gate open(WorldServer world, BlockPos pos, int rank) {
        GateData data = GateData.get(world);
        GateData.Gate gate = data.open(pos, rank, world.getTotalWorldTime());
        // This method opens public gates. The private trials use GateData.open themselves.
        if(gate.rank==0) {
            gate.metro=true;
            gate.metroWorks=true;
            gate.stage=0;
            data.markDirty();
        }
        // A gates are held by the elves of this mod (EntityElf.slot); S gates are Igris's alone.
        if (world.rand.nextInt(100) < 12) {
            gate.red = true;
            data.markDirty();
        }
        for (EntityPlayerMP player : world.getMinecraftServer().getPlayerList().getPlayers()) {
            if (player.dimension != 0 || player.getDistanceSq(pos) > 200 * 200) continue;
            PenaltySystem.announceOpening(player, world, pos, "necrocraft.gate.opened",
                    GateRules.LETTERS[gate.rank], pos.getX(), pos.getY(), pos.getZ(), GateRules.MINUTES[gate.rank]);
        }
        return gate;
    }

    private static void maybeOpen(EntityPlayerMP player, GateData data, WorldServer world) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || player.dimension != 0 || !player.isEntityAlive() || player.isSpectator() || player.isCreative()) return;
        NBTTagCompound book = progress.system;
        long now = world.getTotalWorldTime(), interval = NecroCraftConfig.GATES.intervalMinutes * 1200L;
        long due = book.getLong("GateNext");
        if (due == 0 || due - now > interval) {
            book.setLong("GateNext", now + Math.min(interval, 6000));
            return;
        }
        if (now < due || data.gates.size() >= LIMIT || book.getInteger("ZoneTicks") > 0) return;
        // No gate opens inside a lair.
        if (lair(world, player.getPosition())) return;
        for (GateData.Gate gate : data.gates.values()) if (gate.pos.distanceSq(player.getPosition()) < 160 * 160) return;
        double angle = world.rand.nextDouble() * Math.PI * 2, range = 28 + world.rand.nextInt(25);
        BlockPos pos = ground(world, (int) Math.floor(player.posX + Math.cos(angle) * range), (int) Math.floor(player.posZ + Math.sin(angle) * range),
                (int) player.posY);
        // A bad spot is simply tried again at the next check.
        if (pos == null) return;
        book.setLong("GateNext", now + interval);
        open(world, pos, GateRules.roll(PlayerExperience.levelAt(progress.playerExperience()), world.rand.nextInt(100)));
        restAfterPortal(world.getMinecraftServer());
    }

    // ------------------------------------------------------------------------------------------------ the tick

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (event.phase != TickEvent.Phase.END || server == null || server.getTickCounter() % STEP != 0) return;
        WorldServer overworld = server.getWorld(0);
        if (overworld == null) return;
        GateData data = GateData.get(overworld);
        if (server.getTickCounter() % 100 == 0 && NecroCraftConfig.GATES.naturalSpawn && overworld.getDifficulty() != EnumDifficulty.PEACEFUL)
            for (EntityPlayerMP player : new ArrayList<>(server.getPlayerList().getPlayers())) maybeOpen(player, data, overworld);
        for (GateData.Gate gate : new ArrayList<>(data.gates.values())) update(server, overworld, data, gate);
        // Only the server knows whether every preceding hall has been cleared.
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            if (player.dimension != ID) continue;
            GateData.Gate gate = data.gates.get(GateRules.instanceAt(player.posX));
            int[] bounds = igrisRoomBounds(gate);
            NecroSounds.igrisRoom(player, gate == null ? 0 : gate.id, bounds);
        }
        sieges(server, overworld, data);
    }

    static int[] igrisRoomBounds(GateData.Gate gate) {
        if (gate == null || !gate.built || gate.broken || gate.cleared || gate.marshal
                || (!gate.trial && gate.rank != GateRules.COUNT - 1)) return null;
        int[][] rooms = gate.rooms();
        return gate.stage == rooms.length - 1 ? rooms[rooms.length - 1] : null;
    }

    private static List<EntityPlayerMP> inside(MinecraftServer server, int id) {
        List<EntityPlayerMP> players = new ArrayList<>();
        for (EntityPlayerMP player : server.getPlayerList().getPlayers())
            if (player.dimension == ID && GateRules.instanceAt(player.posX) == id) players.add(player);
        return players;
    }

    private static void update(MinecraftServer server, WorldServer overworld, GateData data, GateData.Gate gate) {
        List<EntityPlayerMP> players = inside(server, gate.id);
        long now = overworld.getTotalWorldTime();
        // The trial gate is shut for now: one left standing in an old save closes as soon as nobody is inside.
        if (gate.trial && !ShadowMonarch.TRIAL_OPEN && players.isEmpty()) {
            close(data, gate);
            return;
        }
        if (!gate.cleared) {
            // The countdown stands while somebody is fighting inside.
            if (!players.isEmpty()) gate.deadline += STEP;
            else if (now >= gate.deadline) {
                // A gate nobody who is strong enough could enter does not break: it just goes out.
                if (!gate.private_() && !anyoneCanEnter(server, gate.rank)) {
                    close(data, gate);
                    return;
                }
                gate.broken = true;
            }
            data.markDirty();
        }
        if (gate.broken) {
            // A trial that was not taken simply closes; it never lets anything out.
            if (gate.rescue) { TavernRescue.lost(overworld, gate); close(data, gate); }
            else if (gate.private_()) close(data, gate);
            else if (overworld.isBlockLoaded(gate.pos)) {
                breakOut(server, overworld, data, gate);
                close(data, gate);
            }
            return;
        }
        if (gate.cleared && players.isEmpty()) {
            close(data, gate);
            return;
        }
        tear(overworld, "out" + gate.id, gate.pos, gate, false);
        if (players.isEmpty()) {
            hideBar(gate.id);
            return;
        }
        WorldServer world = server.getWorld(ID);
        if (gate.rescue && gate.built && !gate.cleared) TavernRescue.inside(world, data, gate, gate.rooms());
        if (gate.metro && !gate.metroLit) MetroGateLayout.relightActive(world, data, gate);
        tear(world, "in" + gate.id, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, 1), gate, true);
        int[][] rooms = gate.rooms();
        GateRuneRooms.reveal(world, data, gate, rooms[0]);
        if (gate.cleared) {
            reopenLastHall(world, gate, rooms);
            // Old, still-active D instances may have the original reward trapped under copper.
            if (EntityMoonWolf.hunt(gate.rank, gate)) {
                int[] bossRoom = rooms[rooms.length - 1];
                GateDungeon.uncoverMoonReward(world, GateDungeon.at(gate.id, 0,
                        GateRules.FLOOR + 1, (bossRoom[0] + bossRoom[1]) / 2));
            }
            // In the throne hall the far end is taken by the dais: the way out opens before it.
            tear(world, "end" + gate.id, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, rooms[rooms.length - 1][1] - (gate.royal() || gate.goblin() ? 14 : 2)), gate, true);
            return;
        }
        if(gate.metroWorks && gate.stage>0) {
            for(int i=0;i<gate.stage && i<rooms.length-1;i++) {
                int entry=rooms[i][1]+1;
                if(world.isBlockLoaded(GateDungeon.at(gate.id,0,65,entry))
                        && GateDungeon.openDoor(world,gate.id,entry)) door(world,gate.id,entry);
            }
        }
        if (activeWatcherFinal(gate)) reopenLastHall(world, gate, rooms);
        fight(world, data, gate, rooms, players);
    }

    // Repair old ABANDON grilles during a Watcher fight, and the usual threshold on victory.
    // Only touch the 7x6 iron grille; a missing centre bar is not proof of an open door.
    private static void reopenLastHall(WorldServer world, GateData.Gate gate, int[][] rooms) {
        if (rooms.length < 2 || !gate.cleared && !activeWatcherFinal(gate)) return;
        int z = rooms[rooms.length - 1][0] - 1;
        boolean opened = false;
        for (int x = -3; x <= 3; x++) {
            BlockPos foot = GateDungeon.at(gate.id, x, GateRules.FLOOR + 1, z);
            if (!world.isBlockLoaded(foot)) continue;
            for (int y = 0; y < 6; y++) {
                BlockPos pos = foot.up(y);
                if (world.getBlockState(pos).getBlock() == net.minecraft.init.Blocks.IRON_BARS)
                    opened |= world.setBlockToAir(pos);
            }
        }
        if (opened) door(world, gate.id, z);
    }

    private static void tear(WorldServer world, String key, BlockPos pos, GateData.Gate gate, boolean exit) {
        if (!world.isBlockLoaded(pos)) return;
        EntityGate tear = TEARS.get(key);
        if (tear != null && !tear.isDead && tear.world == world && world.getEntityByID(tear.getEntityId()) == tear) {
            if (tear.red() != (gate.red && !gate.cleared)) tear.red(gate.red && !gate.cleared);
            return;
        }
        tear = new EntityGate(world);
        tear.prepare(gate.id, gate.rank, exit);
        tear.red(gate.red && !gate.cleared);
        tear.setPosition(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        if (world.spawnEntity(tear)) TEARS.put(key, tear);
    }

    private static void hideBar(int id) {
        BossInfoServer bar = BARS.remove(id);
        if (bar != null) for (EntityPlayerMP player : new ArrayList<>(bar.getPlayers())) bar.removePlayer(player);
    }

    private static void close(GateData data, GateData.Gate gate) {
        for (String key : new String[]{"out" + gate.id, "in" + gate.id, "end" + gate.id}) {
            EntityGate tear = TEARS.remove(key);
            if (tear != null) tear.setDead();
        }
        hideBar(gate.id);
        CALM.remove(gate.id);
        data.gates.remove(gate.id);
        data.markDirty();
    }

    private static void fight(WorldServer world, GateData data, GateData.Gate gate, int[][] rooms, List<EntityPlayerMP> players) {
        if(gate.metroWorks && gate.stage<rooms.length-1) {
            int[] station=rooms[gate.stage];
            if(frostRoomReady(world,gate,station,players)) {
                if(MetroEncounters.tick(world,data,gate,players,encounterParty(players,gate,station))) {
                    gate.stage++;
                    gate.spawned=false;
                    MetroEncounters.resetWave(gate);
                    int entry=station[1]+1;
                    if(GateDungeon.openDoor(world,gate.id,entry)) door(world,gate.id,entry);
                    for(EntityPlayerMP p:players) p.sendStatusMessage(new TextComponentTranslation("necrocraft.gate.door"),true);
                    data.markDirty();
                } else if(gate.spawned) {
                    for(EntityPlayerMP p:players) if(frostParticipant(p,gate,station)) NecroSounds.fighting(p);
                }
            }
            return;
        }
        for (EntityPlayerMP player : players)
            if (player.posZ > rooms[0][1] - 2 && GateDungeon.openDoor(world, gate.id, rooms[0][1] + 1)) {
                door(world, gate.id, rooms[0][1] + 1);
                if(!gate.private_() && gate.rank==1 && gate.stage==1 && !gate.spawned && gate.raceStart==0) {
                    gate.raceStart=player.getServer().getWorld(0).getTotalWorldTime()+1;
                    data.markDirty();
                    for(EntityPlayerMP member:players)SystemQuests.startRace(member,gate);
                }
            }
        int stage = Math.min(gate.stage, rooms.length - 1);
        int[] room = rooms[stage];
        boolean last = stage == rooms.length - 1;
        if (!gate.spawned) {
            for (EntityPlayerMP player : players) {
                if (watcherFinal(gate,last)) {
                    if (!EntityStoneWatcher.eligible(world,gate.id,player)) continue;
                } else if (frostFinal(gate,last) || gate.metro) {
                    if (!frostParticipant(player,gate,room)) continue;
                } else if (player.posZ < room[0] + 1 || player.posZ > room[1] + 1) continue;
                populate(world, gate, room, last, player, encounterParty(players, gate, room));
                gate.spawned = (!watcherFinal(gate,last) || gate.watcher != null)
                        && (!metroFinal(gate,last) || gate.metroBoss!=null);
                CALM.put(gate.id, 0);
                data.markDirty();
                break;
            }
            return;
        }
        List<EntityLiving> alive = new ArrayList<>();
        for (Entity entity : world.loadedEntityList)
            if (entity instanceof EntityLiving && !(entity instanceof EntityMercenary)
                    && entity.isEntityAlive() && entity.getEntityData().getInteger(GateDungeon.TAG) == gate.id)
                alive.add((EntityLiving) entity);
        if (!alive.isEmpty()) {
            CALM.put(gate.id, 0);
            for (EntityPlayerMP player : players) NecroSounds.fighting(player);
            EntityLiving boss = null;
            for (EntityLiving mob : alive) {
                if (gate.trial && mob.getEntityData().getBoolean("NecroCraftGateBoss")) keeper(world, gate, mob, alive.size(), players);
                if (mob.getEntityData().getBoolean("NecroCraftGateBoss")) boss = mob;
                if (!(mob instanceof EntityStoneWatcher) && !(mob instanceof EntityRailAsp)
                        && mob.getAttackTarget() == null && !waiting(mob))
                    mob.setAttackTarget(players.get(world.rand.nextInt(players.size())));
            }
            if (boss != null) {
                boolean stoneWatcher = boss instanceof EntityStoneWatcher;
                boolean frostElf = boss instanceof EntityFrostElf && frostFinal(gate,last);
                boolean railAsp = boss instanceof EntityRailAsp && metroFinal(gate,last);
                if(railAsp && boss.getUniqueID().equals(gate.metroBoss) && !gate.metroDefeated
                        && (gate.metroState==null || world.getTotalWorldTime()-gate.metroBackupAt>=20))
                    rememberMetro(data,gate,boss);
                if (frostElf && boss.getUniqueID().equals(gate.frostBoss)
                        && !gate.frostDefeated && (gate.frostState == null || world.getTotalWorldTime()-gate.frostBackupAt >= 20))
                    rememberFrost(data,gate,boss);
                BossInfoServer bar = BARS.computeIfAbsent(gate.id, id -> new BossInfoServer(
                        stoneWatcher ? new TextComponentTranslation("entity.necrocraft.stone_watcher.name")
                                : frostElf ? new TextComponentTranslation("entity.necrocraft.frost_elf.name")
                                : railAsp ? new TextComponentTranslation("entity.necrocraft.rail_asp.name")
                                : gate.marshal ? new TextComponentTranslation("necrocraft.bellion.name")
                                : gate.trial ? new TextComponentTranslation("necrocraft.monarch.keeper")
                                : gate.goblin() ? new TextComponentTranslation("entity.goblin_king.name")
                                : gate.elven ? new TextComponentTranslation("entity.necrocraft.elf_king.name")
                                : EntityMoonWolf.hunt(gate.rank, gate) ? new TextComponentTranslation("entity.hollow_moon.name")
                                : new TextComponentTranslation("necrocraft.gate.boss", GateRules.LETTERS[gate.rank]),
                        barColour(gate), BossInfo.Overlay.NOTCHED_10));
                bar.setPercent(boss.getHealth() / boss.getMaxHealth());
                if (stoneWatcher) {
                    EntityStoneWatcher watcher=(EntityStoneWatcher)boss;
                    bar.setColor(watcher.barTint());
                    for (EntityPlayerMP player : new ArrayList<>(bar.getPlayers()))
                        if (player.world!=world || !watcher.containsPlayer(player)) bar.removePlayer(player);
                    for (EntityPlayerMP player : players)
                        if (watcher.containsPlayer(player)) bar.addPlayer(player);
                } else if (frostElf) {
                    bar.setColor(((EntityFrostElf)boss).secondPhase() ? BossInfo.Color.WHITE : BossInfo.Color.BLUE);
                    for (EntityPlayerMP viewer : new ArrayList<>(bar.getPlayers()))
                        if (!frostParticipant(viewer,gate,room)) bar.removePlayer(viewer);
                    for (EntityPlayerMP viewer : players)
                        if (frostParticipant(viewer,gate,room)) bar.addPlayer(viewer);
                } else if(railAsp) {
                    for(EntityPlayerMP viewer:new ArrayList<>(bar.getPlayers()))
                        if(!frostParticipant(viewer,gate,room)) bar.removePlayer(viewer);
                    for(EntityPlayerMP viewer:players)
                        if(frostParticipant(viewer,gate,room)) bar.addPlayer(viewer);
                } else for (EntityPlayerMP player : players) bar.addPlayer(player);
            }
            return;
        }
        // A metro boss in an unloaded station is not a victory; load built chunks only for an active fighter.
        if(metroFinal(gate,last) && !gate.metroDefeated && !frostRoomReady(world,gate,room,players)) {
            CALM.put(gate.id,0);
            return;
        }
        // An unloaded new A boss is not a victory; do not generate or replace old A's boss.
        if (frostFinal(gate,last) && !gate.frostDefeated && !frostRoomReady(world,gate,room,players)) {
            CALM.put(gate.id,0);
            return;
        }
        // A B gate is over 180 blocks long. After a reload from the lobby, the final
        // chunks can stay unloaded for minutes; the generic two-second calm is not death.
        if (watcherFinal(gate,last) && !gate.watcherDefeated && !watcherRoomReady(world,gate,room,players)) {
            CALM.put(gate.id, 0);
            return;
        }
        // Two quiet seconds, so that entities still loading are not taken for dead ones.
        int calm = CALM.getOrDefault(gate.id, 0) + STEP;
        CALM.put(gate.id, calm);
        if (calm < 40) return;
        CALM.put(gate.id, 0);
        if (gate.waiting > 0) {
            wave(world, gate, room, players.get(world.rand.nextInt(players.size())), encounterParty(players, gate, room));
            data.markDirty();
            return;
        }
        if (watcherFinal(gate,last) && gate.watcher != null && !gate.watcherDefeated) {
            // Recover only a genuinely missing stored entity, never one in an unloaded chunk.
            // Lost/corrupt entity data must not produce either a phantom reward or a softlock.
            if (world.getEntityFromUuid(gate.watcher) == null) {
                for (EntityPlayerMP member : players) if (EntityStoneWatcher.eligible(world,gate.id,member)) {
                    populate(world,gate,room,true,member,encounterParty(players,gate,room));
                    data.markDirty();
                    break;
                }
            }
            return;
        }
        if (frostFinal(gate,last) && !gate.frostDefeated) {
            if (gate.frostBoss == null || world.getEntityFromUuid(gate.frostBoss) == null)
                restoreFrost(world,data,gate,room,players);
            return;
        }
        if(metroFinal(gate,last) && !gate.metroDefeated) {
            if(gate.metroBoss==null || world.getEntityFromUuid(gate.metroBoss)==null)
                restoreMetro(world,data,gate,room,players);
            return;
        }
        gate.spawned = false;
        data.markDirty();
        if (!last) {
            gate.stage = stage + 1;
            GateDungeon.openDoor(world, gate.id, room[1] + 1);
            door(world, gate.id, room[1] + 1);
            for (EntityPlayerMP player : players) player.sendStatusMessage(new TextComponentTranslation("necrocraft.gate.door"), true);
            return;
        }
        gate.cleared = true;
        reopenLastHall(world, gate, rooms);
        hideBar(gate.id);
        GateDungeon.reward(world, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, (room[0] + room[1]) / 2), gate.rank);
        if (gate.red) GateDungeon.reward(world, GateDungeon.at(gate.id, 3, GateRules.FLOOR + 1, (room[0] + room[1]) / 2), gate.rank);
        if (gate.rank == 0 && gate.metro && !gate.private_())
            GateDungeon.partyBonus(world, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, (room[0] + room[1]) / 2), encounterParty(players, gate, room) - 1);
        if (gate.rescue) TavernRescue.cleared(world, gate);
        for (EntityPlayerMP player : players) {
            if (gate.marshal) {
                reward(player, gate.rank);
                if (player.getUniqueID().equals(gate.owner)) ShadowMonarch.beaten(player);
            } else if (!gate.trial) {
                reward(player, gate.rank);
                if (gate.red) redBonus(player, gate.rank);
                if (gate.rank == GateRules.COUNT - 1) RuneSites.award(player, 13);
                NamedShadows.offer(player, gate.rank, GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, room[1] - 5));
            } else if (player.getUniqueID().equals(gate.owner)) ShadowMonarch.crown(player);
        }
    }

    /** The Keeper raises shadows now and then, and quickens when half its life is gone. */
    private static void keeper(WorldServer world, GateData.Gate gate, EntityLiving keeper, int alive, List<EntityPlayerMP> players) {
        if (keeper.getHealth() < keeper.getMaxHealth() / 2)
            keeper.addPotionEffect(new PotionEffect(MobEffects.SPEED, 40, 1));
        if (keeper.ticksExisted % 300 >= STEP || alive > 4) return;
        for (int i = 0; i < 2; i++) {
            EntityLiving shadow = GateDungeon.keeperShadow(world);
            shadow.setLocationAndAngles(keeper.posX + (i == 0 ? 2 : -2), keeper.posY, keeper.posZ, 180, 0);
            shadow.getEntityData().setInteger(GateDungeon.TAG, gate.id);
            shadow.enablePersistence();
            if (world.spawnEntity(shadow)) shadow.setAttackTarget(players.get(world.rand.nextInt(players.size())));
            world.spawnParticle(EnumParticleTypes.DRAGON_BREATH, shadow.posX, shadow.posY + 1, shadow.posZ, 30, .3, .7, .3, .01D);
        }
        world.playSound(null, keeper.getPosition(), SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 1F, .5F);
    }

    private static void door(WorldServer world, int id, int z) {
        world.playSound(null, GateDungeon.at(id, 0, GateRules.FLOOR + 2, z), SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.5F, .6F);
    }

    /** A place on the floor with room for a big monster: nobody is put inside a column, a rail or a ruin. */
    private static BlockPos freeSpot(WorldServer world, int id, int[] room) {
        int half = room[2] - 7;
        for (int tries = 0; tries < 60; tries++) {
            BlockPos spot = GateDungeon.at(id, world.rand.nextInt(half * 2 + 1) - half, GateRules.FLOOR + 1,
                    room[0] + 8 + world.rand.nextInt(room[1] - room[0] - 12));
            boolean free = true;
            for (BlockPos pos : BlockPos.getAllInBox(spot.add(-1, 0, -1), spot.add(1, 2, 1)))
                if (!world.isAirBlock(pos)) {
                    free = false;
                    break;
                }
            if (free && open(world, id, spot)) return spot;
        }
        return GateDungeon.at(id, 0, GateRules.FLOOR + 1, (room[0] + room[1]) / 2);
    }

    /**
     * True when a mob standing here can walk out to the middle of the hall: not shut in a cage or a nook behind bars.
     * A short walk over the floor, two blocks high, looking for the aisle down the middle.
     */
    private static boolean open(WorldServer world, int id, BlockPos spot) {
        int middle = GateDungeon.at(id, 0, GateRules.FLOOR + 1, spot.getZ()).getX();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        queue.add(spot);
        seen.add(spot);
        while (!queue.isEmpty() && seen.size() < 900) {
            BlockPos at = queue.poll();
            if (Math.abs(at.getX() - middle) <= 1) return true;
            for (net.minecraft.util.EnumFacing side : net.minecraft.util.EnumFacing.HORIZONTALS) {
                BlockPos next = at.offset(side);
                if (seen.contains(next) || Math.abs(next.getX() - spot.getX()) > 40 || Math.abs(next.getZ() - spot.getZ()) > 40) continue;
                if (!world.isBlockLoaded(next) || !world.isAirBlock(next) || !world.isAirBlock(next.up())) continue;
                seen.add(next);
                queue.add(next);
            }
        }
        return false;
    }

    /** The master of a hall who has not yet taken notice of anybody. */
    private static boolean waiting(EntityLiving mob) {
        // the goblin king sits until somebody comes up to the throne
        if (mob instanceof EntityGoblinKing)
            return ((EntityGoblinKing) mob).seated() && mob.world.getClosestPlayerToEntity(mob, 14) == null;
        return mob instanceof EntityIgris && ((EntityIgris) mob).enthroned() || mob instanceof EntityBellion && ((EntityBellion) mob).kneeling();
    }

    /** How many players have come into the gate: those who only watch do not count. */
    private static int hunters(List<EntityPlayerMP> inside) {
        int count = 0;
        for (EntityPlayerMP player : inside) if (!player.isSpectator()) count++;
        return count;
    }

    private static boolean customEncounter(GateData.Gate gate) {
        return !gate.private_() && (gate.rank == 1 || gate.rank == 5);
    }

    private static int encounterBonus(int party) {
        return party < 2 ? 0 : party < 4 ? 1 : 2;
    }

    /** Count only participating hunters and living, contracted mercenaries in this hall. */
    private static int encounterParty(List<EntityPlayerMP> inside, GateData.Gate gate, int[] room) {
        if (!customEncounter(gate) && !(gate.rank == 0 && !gate.private_() && gate.stage == 1)
                && !frostFinal(gate,gate.stage==gate.rooms().length-1) && !gate.metro) return hunters(inside);
        int count = 0;
        Set<UUID> members = new HashSet<>();
        for (EntityPlayerMP player : inside) {
            if (player.isSpectator() || player.isCreative() || !player.isEntityAlive()
                    || player instanceof net.minecraftforge.common.util.FakePlayer
                    || !GateRules.insideRoom(gate.id, room, player.posX, player.posY, player.posZ)
                    || !members.add(player.getUniqueID())) continue;
            count++;
            BestiaryProgress progress = BestiaryProgress.get(player);
            if (progress == null) continue;
            net.minecraft.nbt.NBTTagCompound mercs = progress.system.getCompoundTag("Mercs");
            if (mercs.getBoolean("Entered") && mercs.getInteger("Gate") != gate.id) continue;
            net.minecraft.nbt.NBTTagList contracts = mercs.getTagList("Members", 10);
            Set<Integer> counted = new HashSet<>();
            for (Entity e : player.world.loadedEntityList) {
                if (!(e instanceof EntityMercenary) || !e.isEntityAlive()
                        || !GateRules.insideRoom(gate.id, room, e.posX, e.posY, e.posZ)
                        || Servants.ownerOf(e) != null) continue;
                EntityMercenary merc = (EntityMercenary) e;
                int slot = merc.slot();
                if (slot < 0 || slot >= Math.min(32, contracts.tagCount()) || merc.state() != 1
                        || !player.getUniqueID().equals(merc.leader())) continue;
                net.minecraft.nbt.NBTTagCompound contract = contracts.getCompoundTagAt(slot);
                if (contract.getBoolean("Gone") || !contract.hasKey("Kind", 99)
                        || contract.getInteger("Kind") != merc.kind().ordinal()
                        || mercs.getBoolean("Turned") && (mercs.getInteger("Traitors") & (1 << slot)) != 0) continue;
                if (counted.add(slot)) count++;
            }
        }
        // The player can enter the room across a shared wall before the first count.
        return Math.max(1, count);
    }

    /** The boss room comes out whole; a fighting hall sends its monsters in waves. */
    /** The boss bar takes the colour of the gate's rank; the Grand Marshal and the keeper of the trial are white. */
    private static BossInfo.Color barColour(GateData.Gate gate) {
        if (gate.marshal || gate.trial) return BossInfo.Color.WHITE;
        switch (gate.rank) {
            case 0: return BossInfo.Color.BLUE;
            case 1: return BossInfo.Color.GREEN;
            case 2: return BossInfo.Color.YELLOW;
            case 3: return BossInfo.Color.PINK;
            case 4: return BossInfo.Color.RED;
            default: return BossInfo.Color.PURPLE;
        }
    }

    private static boolean metroFinal(GateData.Gate gate,boolean last) {
        return last && gate.metro && gate.rank==0 && !gate.private_();
    }

    private static void rememberMetro(GateData data,GateData.Gate gate,EntityLiving boss) {
        gate.metroState=boss.writeToNBT(new NBTTagCompound());
        gate.metroBackupAt=boss.world.getTotalWorldTime();
        data.markDirty();
    }

    private static void restoreMetro(WorldServer w,GateData data,GateData.Gate gate,int[] room,List<EntityPlayerMP> players) {
        EntityPlayerMP fighter=null;
        for(EntityPlayerMP p:players) if(frostParticipant(p,gate,room)) {fighter=p;break;}
        if(fighter==null)return;
        EntityRailAsp boss=new EntityRailAsp(w);
        if(gate.metroState!=null) boss.readFromNBT(gate.metroState.copy());
        else { boss.getEntityData().setBoolean("NecroCraftGateBoss",true); scaleGateBoss(boss,encounterParty(players,gate,room)-1); }
        if(gate.metroBoss!=null)boss.setUniqueId(gate.metroBoss);
        BlockPos at=GateDungeon.at(gate.id,0,GateRules.FLOOR+1,room[1]-11);
        boss.setLocationAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,180,0);
        boss.getEntityData().setInteger(GateDungeon.TAG,gate.id);
        boss.getEntityData().setBoolean("NecroCraftGateBoss",true);
        boss.enablePersistence();
        if(w.spawnEntity(boss)) {
            gate.metroBoss=boss.getUniqueID();
            boss.setAttackTarget(fighter);
            rememberMetro(data,gate,boss);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onMetroDefeat(LivingDeathEvent event) {
        if(!(event.getEntityLiving() instanceof EntityRailAsp))return;
        EntityRailAsp boss=(EntityRailAsp)event.getEntityLiving();
        if(!(boss.world instanceof WorldServer) || boss.world.provider.getDimension()!=ID
                || Servants.ownerOf(boss)!=null || !boss.getEntityData().getBoolean("NecroCraftGateBoss"))return;
        MinecraftServer server=boss.world.getMinecraftServer();
        if(server==null || server.getWorld(0)==null)return;
        GateData data=GateData.get(server.getWorld(0));
        GateData.Gate gate=data.gates.get(boss.getEntityData().getInteger(GateDungeon.TAG));
        if(gate==null || !metroFinal(gate,gate.stage==gate.rooms().length-1)
                || !boss.getUniqueID().equals(gate.metroBoss) || gate.metroDefeated)return;
        gate.metroDefeated=true;
        gate.metroState=null;
        data.markDirty();
    }

    private static boolean frostFinal(GateData.Gate gate, boolean last) {
        return last && gate.frostFinal && !gate.private_() && gate.rank == 4;
    }

    private static boolean frostParticipant(EntityPlayerMP p,GateData.Gate gate,int[] room) {
        return p.world.provider.getDimension()==ID && p.isEntityAlive() && !p.isCreative() && !p.isSpectator()
                && !(p instanceof net.minecraftforge.common.util.FakePlayer)
                && !p.getEntityData().getBoolean("NecroCraftGateFailed")
                && GateRules.insideRoom(gate.id,room,p.posX,p.posY,p.posZ);
    }

    private static boolean frostRoomReady(WorldServer w,GateData.Gate gate,int[] room,List<EntityPlayerMP> players) {
        if (players.stream().noneMatch(p->frostParticipant(p,gate,room))) return false;
        int base=gate.id*GateRules.SPACING;
        boolean loaded=true;
        for(int x=(base-room[2]-1)>>4; x<=(base+room[2]+1)>>4; x++)
            for(int z=(room[0]-1)>>4; z<=(room[1]+1)>>4; z++) {
                if(w.getChunkProvider().getLoadedChunk(x,z)!=null) continue;
                w.getChunkProvider().loadChunk(x,z); // the active portal already built these chunks
                loaded=false;
            }
        return loaded;
    }

    private static void rememberFrost(GateData data,GateData.Gate gate,EntityLiving boss) {
        gate.frostState=boss.writeToNBT(new NBTTagCompound());
        gate.frostBackupAt=boss.world.getTotalWorldTime();
        data.markDirty();
    }

    private static void restoreFrost(WorldServer w,GateData data,GateData.Gate gate,int[] room,List<EntityPlayerMP> players) {
        EntityPlayerMP fighter=null;
        for(EntityPlayerMP p:players) if(frostParticipant(p,gate,room)) {fighter=p;break;}
        if(fighter==null)return;
        EntityFrostElf boss=new EntityFrostElf(w);
        if(gate.frostState!=null) boss.readFromNBT(gate.frostState.copy());
        else scaleGateBoss(boss,Math.max(0,encounterParty(players,gate,room)-1));
        if(gate.frostBoss!=null) boss.setUniqueId(gate.frostBoss);
        BlockPos at=GateDungeon.at(gate.id,0,GateRules.FLOOR+1,room[1]-7);
        boss.setLocationAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,180,0);
        boss.getEntityData().setInteger(GateDungeon.TAG,gate.id);
        boss.getEntityData().setBoolean("NecroCraftGateBoss",true);
        boss.enablePersistence();
        if(w.spawnEntity(boss)) {
            gate.frostBoss=boss.getUniqueID();
            boss.setAttackTarget(fighter);
            rememberFrost(data,gate,boss);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onFrostDefeat(LivingDeathEvent event) {
        if(!(event.getEntityLiving() instanceof EntityFrostElf))return;
        EntityFrostElf boss=(EntityFrostElf)event.getEntityLiving();
        if(!(boss.world instanceof WorldServer) || boss.world.provider.getDimension()!=ID
                || Servants.ownerOf(boss)!=null || !boss.getEntityData().getBoolean("NecroCraftGateBoss"))return;
        MinecraftServer server=boss.world.getMinecraftServer();
        if(server==null || server.getWorld(0)==null)return;
        GateData data=GateData.get(server.getWorld(0));
        GateData.Gate gate=data.gates.get(boss.getEntityData().getInteger(GateDungeon.TAG));
        if(gate==null || !frostFinal(gate,gate.stage==gate.rooms().length-1)
                || !boss.getUniqueID().equals(gate.frostBoss) || gate.frostDefeated)return;
        gate.frostDefeated=true;
        gate.frostState=null;
        data.markDirty();
    }

    private static boolean watcherFinal(GateData.Gate gate, boolean last) {
        return last && !gate.private_() && gate.rank==EntityStoneWatcher.B_RANK;
    }

    static boolean activeWatcherFinal(GateData.Gate gate) {
        return gate != null && gate.watcher != null && !gate.watcherDefeated && !gate.cleared && !gate.broken
                && !gate.private_() && gate.rank == EntityStoneWatcher.B_RANK && gate.stage == gate.rooms().length - 1;
    }

    private static boolean watcherRoomReady(WorldServer world,GateData.Gate gate,int[] room,List<EntityPlayerMP> players) {
        int base=gate.id*GateRules.SPACING;
        boolean nearby=false, loaded=true;
        for (EntityPlayerMP p:players)
            if(EntityStoneWatcher.eligible(world,gate.id,p)) { nearby=true; break; }
        // These exact chunks are generated by GateDungeon.build, including the boundary wall.
        for(int x=((base-room[2]-1)>>4); x<=((base+room[2]+1)>>4); ++x)
            for(int z=((room[0]-1)>>4); z<=((room[1]+1)>>4); ++z) {
                if(world.getChunkProvider().getLoadedChunk(x,z)!=null)continue;
                loaded=false;
                // Don't retain or load unvisited final chunks from the lobby. A player actually
                // reaching the room may have a very low view distance, so load the built corners.
                if(nearby) world.getChunkProvider().loadChunk(x,z);
            }
        return loaded;
    }

    private static void populate(WorldServer world, GateData.Gate gate, int[] room, boolean boss, EntityPlayerMP target, int hunters) {
        // Igris receives his guests alone.
        // The goblin king sits among his guard.
        // Fewer for one hunter alone, more for every other player inside this gate.
        int others = Math.max(0, hunters - 1);
        if (!boss) {
            gate.waiting = gate.metro?2:customEncounter(gate) ? 3 + gate.rank / 2 : Math.min(14, 3 + gate.rank / 2 + others * 2);
            wave(world, gate, room, target, hunters);
            return;
        }
        // A B watcher has no escort. Only his fresh final gets this rule: no archers to flush a player
        // out of a correct freeze, and no touching already spawned or cleared saved encounters.
        int escorts = metroFinal(gate,boss) ? (hunters >= 5 ? 2 : hunters >= 3 ? 1 : 0) : 0;
        int count = metroFinal(gate,boss) ? 1 + escorts : watcherFinal(gate,boss) || gate.royal() ? 1 : gate.goblin() ? Math.min(7, 3 + others) : Math.min(6, 1 + gate.rank / 3 + (customEncounter(gate) ? encounterBonus(hunters) : others));
        spawn(world, gate, room, true, target, count);
        if (escorts > 0)
            for (EntityPlayer p : world.playerEntities)
                if (p instanceof EntityPlayerMP && frostParticipant((EntityPlayerMP) p, gate, room))
                    p.sendMessage(new TextComponentTranslation("necrocraft.metro.works.asps"));
        // Watcher locks his HP at the start of the actual fight, not when the first guest spawns him.
        if (watcherFinal(gate,boss)) return;
        // The master of the hall: half as much health again for every other hunter inside, up to four hunters.
        for (EntityLiving mob : world.getEntities(EntityLiving.class, m -> m.getEntityData().getBoolean("NecroCraftGateBoss")
                && m.getEntityData().getInteger(GateDungeon.TAG) == gate.id && m.ticksExisted == 0)) {
            scaleGateBoss(mob,others);
            if(mob instanceof EntityFrostElf && mob.getUniqueID().equals(gate.frostBoss))
                rememberFrost(GateData.get(world.getMinecraftServer().getWorld(0)),gate,mob);
            if(mob instanceof EntityRailAsp && mob.getUniqueID().equals(gate.metroBoss))
                rememberMetro(GateData.get(world.getMinecraftServer().getWorld(0)),gate,mob);
        }
    }

    private static void scaleGateBoss(EntityLiving boss,int others) {
        float more=1+.5F*Math.min(3,others);
        double wanted=boss.getMaxHealth()*more;
        // Health stops at 1024; what does not fit becomes toughness (bosses that have some; Igris and the elves are as before).
        if(wanted>1024) BossToughness.addExtra(boss,wanted/1024);
        boss.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MAX_HEALTH).setBaseValue(Math.min(1024,wanted));
        boss.setHealth(boss.getMaxHealth());
    }

    /** Two monsters for a lone hunter, one more for every other; the next wave comes when this one has fallen. */
    private static void wave(WorldServer world, GateData.Gate gate, int[] room, EntityPlayerMP target, int hunters) {
        if (gate.waiting <= 0) return;
        if(gate.metro) {
            boolean idol=gate.waiting==1;
            gate.waiting--;
            int count=idol?1+(hunters>1?1:0):2+encounterBonus(hunters);
            spawn(world,gate,room,false,target,count);
            for(EntityPlayer p:world.playerEntities)
                if(p instanceof EntityPlayerMP && frostParticipant((EntityPlayerMP)p,gate,room))
                    p.sendStatusMessage(new TextComponentTranslation("necrocraft.metro."+(idol?"idol":"hounds")),true);
            return;
        }
        int base = Math.min(gate.waiting, customEncounter(gate) ? 2 : 1 + Math.max(1, hunters));
        gate.waiting -= base;
        spawn(world, gate, room, false, target, base + (customEncounter(gate) ? encounterBonus(hunters) : 0));
    }

    private static void spawn(WorldServer world, GateData.Gate gate, int[] room, boolean boss, EntityPlayerMP target, int count) {
        for (int i = 0; i < count; i++) {
            boolean chief = boss && i == 0;
            boolean starter = !boss && gate.rank==0 && gate.stage==1 && !gate.private_() && !gate.trial && !gate.marshal;
            EntityLiving elf = EntityElf.slot(world, gate, boss, chief, i);
            EntityLiving crew = gate.goblin() && !chief ? GateDungeon.goblinSlot(world, gate, boss, i) : null;
            EntityLiving mob = elf != null ? elf : crew != null ? crew : metroFinal(gate,boss) ? new EntityRailAsp(world)
                    : gate.metro && !boss ? gate.waiting==0 && i==0 ? new EntityStoneIdol(world) : new EntityTrailFang(world)
                    : chief && watcherFinal(gate,boss) ? new EntityStoneWatcher(world)
                    : chief && frostFinal(gate,boss) ? new EntityFrostElf(world)
                    : starter ? GateDungeon.minion(world,0,true) : !chief ? EntityMoonWolf.slot(world, gate.rank, gate, boss, i, count) : gate.marshal ? GateDungeon.bellion(world)
                    : gate.trial ? GateDungeon.keeper(world)
                    : EntityMoonWolf.dungeonBoss(world, gate.rank, gate);
            BlockPos spot = chief ? GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, room[1] - (gate.metro?11:7))
                    : gate.metro ? metroPad(world,gate,room,target,i) : freeSpot(world, gate.id, room);
            double x = spot.getX() + .5, z = spot.getZ() + .5;
            mob.setLocationAndAngles(x, GateRules.FLOOR + 1, z, 180, 0);
            if (chief && mob instanceof EntityStoneWatcher) {
                EntityStoneWatcher watcher=(EntityStoneWatcher)mob;
                watcher.putOnPlinth(world,gate.id,spot);
                if (gate.watcher != null) {
                    watcher.setUniqueId(gate.watcher);
                    if (gate.watcherState != null) watcher.restoreArenaState(gate.watcherState.copy());
                }
            }
            if (chief && mob instanceof EntityIgris && gate.royal()) {
                z = room[1] - GateHall.SEAT + .5;
                mob.setLocationAndAngles(x, GateRules.FLOOR + 1 + GateHall.DAIS, z, 180, 0);
                ((EntityIgris) mob).enthrone();
            }
            if (chief && mob instanceof EntityGoblinKing) {
                BlockPos seat = GateDungeon.at(gate.id, 0, GateRules.FLOOR + 1, room[1] - GoblinHold.SEAT);
                z = seat.getZ() + .15;
                mob.setLocationAndAngles(x, GateRules.FLOOR + 1, z, 180, 0);
                ((EntityGoblinKing) mob).enthrone(seat, 180);
            }
            if (chief && mob instanceof EntityBellion) {
                // He kneels on the floor before the steps of the throne.
                z = room[1] - 14 + .5;
                mob.setLocationAndAngles(x, GateRules.FLOOR + 1, z, 0, 0);
                ((EntityBellion) mob).kneel();
            }
            mob.getEntityData().setInteger(GateDungeon.TAG, gate.id);
            if (chief) mob.getEntityData().setBoolean("NecroCraftGateBoss", true);
            else if (boss && mob instanceof EntityRailAsp) ((EntityRailAsp) mob).makeEscort(i == 1 ? 1 : 2);
            mob.enablePersistence();
            if (world.spawnEntity(mob)) {
                if(chief && mob instanceof EntityRailAsp) {
                    gate.metroBoss=mob.getUniqueID();
                    gate.metroDefeated=false;
                } else if(chief && mob instanceof EntityStoneWatcher) {
                    gate.watcher=mob.getUniqueID();
                    gate.watcherDefeated=false;
                } else if(chief && mob instanceof EntityFrostElf) {
                    gate.frostBoss=mob.getUniqueID();
                    gate.frostDefeated=false;
                }
                if (!(mob instanceof EntityStoneWatcher) && !waiting(mob)) mob.setAttackTarget(target);
            }
            if (!gate.metro && !(mob instanceof EntityStoneIdol) && !(mob instanceof EntityStoneWatcher) && !(mob instanceof EntityFrostElf)) EntityMoonWolf.arrival(world, EnumParticleTypes.SMOKE_LARGE, x, GateRules.FLOOR + 1.5, z, 20, .4, .6, .4, .02D, new int[0], mob);
        }
        if (!gate.metro && !watcherFinal(gate,boss) && !frostFinal(gate,boss)) world.playSound(null, target.getPosition(), boss ? SoundEvents.ENTITY_ENDERDRAGON_GROWL : SoundEvents.ENTITY_ENDERMEN_STARE,
                SoundCategory.HOSTILE, .7F, .6F);
    }

    /** Fixed safe platform pads, staggered out of one another's path. The hall floor is y64. */
    private static BlockPos metroPad(WorldServer world,GateData.Gate gate,int[] room,EntityPlayerMP target,int i) {
        int[][] pads=gate.waiting==0 ? new int[][]{{0,25},{-4,31},{4,31},{0,20}}
                : new int[][]{{-4,17},{4,21},{-4,28},{4,33},{0,23}};
        for(int n=0;n<pads.length;n++) {
            int[] p=pads[(i+n)%pads.length];
            BlockPos at=GateDungeon.at(gate.id,p[0],GateRules.FLOOR+1,room[0]+p[1]);
            if(target.getDistanceSqToCenter(at)<6)continue;
            if(world.isAirBlock(at) && world.isAirBlock(at.up()) && world.isSideSolid(at.down(),net.minecraft.util.EnumFacing.UP))
                return at;
        }
        return freeSpot(world,gate.id,room);
    }

    /**
     * After a gate or a lair portal opens, and again after one is cleared, nothing new opens by itself for the full interval:
     * no gate and no lair portal, so that the next one never appears right behind the last.
     */
    static void restAfterPortal(net.minecraft.server.MinecraftServer server) {
        WorldServer overworld = server.getWorld(0);
        long until = overworld.getTotalWorldTime() + NecroCraftConfig.GATES.intervalMinutes * 1200L;
        for (EntityPlayerMP each : server.getPlayerList().getPlayers()) {
            BestiaryProgress progress = BestiaryProgress.get(each);
            if (progress != null && progress.system.getLong("GateNext") < until) progress.system.setLong("GateNext", until);
        }
        LairEntranceData lairs = LairEntranceData.get(overworld);
        long lairUntil = overworld.getTotalWorldTime() + NecroCraftConfig.LAIR_PORTALS.checkIntervalMinutes * 1200L;
        if (lairs.automaticEntranceUntil < lairUntil) {
            lairs.automaticEntranceUntil = lairUntil;
            lairs.markDirty();
        }
    }

    private static void reward(EntityPlayerMP player, int rank) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        restAfterPortal(player.getServer());
        NBTTagCompound book = progress.system;
        book.setInteger("GatesCleared" + rank, book.getInteger("GatesCleared" + rank) + 1);
        progress.gainPlayerExperience(GateRules.EXPERIENCE[rank]);
        SystemShop.earn(player, SystemShop.GATE * (rank + 1));
        RuneAmethyst.drop(player, rank);
        book.removeTag("GateEnteredAt");
        PenaltySystem.announce(player, "necrocraft.gate.cleared", GateRules.LETTERS[rank], GateRules.EXPERIENCE[rank]);
        player.world.playSound(null, player.getPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1F, 1F);
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** The second half of a red gate's pay. */
    private static void redBonus(EntityPlayerMP player, int rank) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        progress.gainPlayerExperience(GateRules.EXPERIENCE[rank]);
        SystemShop.earn(player, SystemShop.GATE * (rank + 1));
        player.sendMessage(new TextComponentTranslation("necrocraft.gate.red.paid"));
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** The break: a blast where the gate stood, and the monsters set out for the nearest hunter; they arrive in five minutes. */
    private static void breakOut(MinecraftServer server, WorldServer world, GateData data, GateData.Gate gate) {
        BlockPos pos = gate.pos;
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            PenaltySystem.announce(player, "necrocraft.gate.break", GateRules.LETTERS[gate.rank], pos.getX(), pos.getY(), pos.getZ());
            PenaltySystem.announce(player, "necrocraft.gate.siege_coming");
        }
        world.playSound(null, pos, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 1.5F, .8F);
        world.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE, pos.getX() + .5, pos.getY() + 1.5, pos.getZ() + .5, 3, 1, .5, 1, 0D);
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
        data.sieges.add(new GateData.Siege(gate.rank, pos, world.getTotalWorldTime() + SIEGE_DELAY));
        data.markDirty();
    }

    // ------------------------------------------------------------------------------------------------ the siege

    private static final String SIEGE = "NecroCraftSiege";
    /** Five minutes between the break and the arrival. */
    static final long SIEGE_DELAY = 6000;

    private static boolean anyoneCanEnter(MinecraftServer server, int rank) {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            BestiaryProgress progress = BestiaryProgress.get(player);
            if (progress != null && PlayerExperience.levelAt(progress.playerExperience()) >= GateRules.LEVELS[rank]) return true;
        }
        return false;
    }

    private static EntityPlayerMP nearestHunter(MinecraftServer server, BlockPos from) {
        EntityPlayerMP best = null;
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            if (player.dimension != 0 || !player.isEntityAlive() || player.isSpectator() || player.isCreative()) continue;
            if (best == null || player.getDistanceSq(from) < best.getDistanceSq(from)) best = player;
        }
        return best;
    }

    /** The ground at a column, not the crowns of trees. */
    static BlockPos surface(WorldServer world, int x, int z) {
        BlockPos top = world.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z));
        while (top.getY() > 1 && world.getBlockState(top.down()).getMaterial() == net.minecraft.block.material.Material.LEAVES) top = top.down();
        return top;
    }

    /** Whether the hunter is in the ground, out of reach of anything standing on the surface. */
    private static boolean buried(WorldServer world, EntityPlayerMP prey) {
        BlockPos up = surface(world, (int) Math.floor(prey.posX), (int) Math.floor(prey.posZ));
        return prey.posY < up.getY() - 4 && !world.canSeeSky(prey.getPosition());
    }

    /** A place on the surface: well away from a hunter in the open, right above one underground, never inside blocks. */
    private static BlockPos siegeSpot(WorldServer world, EntityPlayerMP prey) {
        boolean under = buried(world, prey);
        for (int tries = 0; tries < 40; tries++) {
            double angle = world.rand.nextDouble() * Math.PI * 2, range = under ? 3 + world.rand.nextInt(8) : 20 + world.rand.nextInt(11);
            BlockPos top = surface(world, (int) Math.floor(prey.posX + Math.cos(angle) * range), (int) Math.floor(prey.posZ + Math.sin(angle) * range));
            if (world.isBlockLoaded(top) && fits(world, top)) return top;
        }
        return null;
    }

    private static void sieges(MinecraftServer server, WorldServer world, GateData data) {
        long now = world.getTotalWorldTime();
        for (java.util.Iterator<GateData.Siege> it = data.sieges.iterator(); it.hasNext(); ) {
            GateData.Siege siege = it.next();
            if (now < siege.at) continue;
            if (world.getDifficulty() == EnumDifficulty.PEACEFUL) {
                it.remove();
                data.markDirty();
                continue;
            }
            EntityPlayerMP prey = nearestHunter(server, siege.pos);
            // Nobody about, or no room around them yet: it waits and tries again in a few seconds.
            if (prey == null || !arrive(world, siege, prey)) {
                siege.at = now + 100;
                continue;
            }
            it.remove();
            data.markDirty();
        }
        if (server.getTickCounter() % 20 == 0) hunt(server, world);
    }

    private static boolean arrive(WorldServer world, GateData.Siege siege, EntityPlayerMP prey) {
        int made = 0;
        for (int i = 0; i <= 4 + siege.rank * 2; i++) {
            BlockPos spot = siegeSpot(world, prey);
            if (spot == null) continue;
            EntityLiving mob = i == 0 ? GateDungeon.boss(world, siege.rank) : GateDungeon.minion(world, siege.rank);
            mob.setLocationAndAngles(spot.getX() + .5, spot.getY(), spot.getZ() + .5, world.rand.nextFloat() * 360, 0);
            mob.getEntityData().setString(SIEGE, prey.getUniqueID().toString());
            mob.enablePersistence();
            if (world.spawnEntity(mob)) {
                made++;
                world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, spot.getX() + .5, spot.getY() + 1, spot.getZ() + .5, 16, .4, .6, .4, .02D);
            }
        }
        if (made == 0) return false;
        PenaltySystem.announce(prey, "necrocraft.gate.siege_arrived");
        world.playSound(null, prey.getPosition(), SoundEvents.ENTITY_ENDERDRAGON_GROWL, SoundCategory.HOSTILE, .8F, .7F);
        return true;
    }

    /** The pack goes after its hunter; while the hunter is deep in the ground it waits on the surface above, and strikes when they come up. */
    private static void hunt(MinecraftServer server, WorldServer world) {
        for (Entity entity : new ArrayList<>(world.loadedEntityList)) {
            if (!(entity instanceof EntityLiving) || !entity.isEntityAlive() || !entity.getEntityData().hasKey(SIEGE)) continue;
            EntityLiving mob = (EntityLiving) entity;
            EntityPlayerMP prey;
            try {
                prey = server.getPlayerList().getPlayerByUUID(java.util.UUID.fromString(mob.getEntityData().getString(SIEGE)));
            } catch (IllegalArgumentException broken) {
                prey = null;
            }
            if (prey == null || prey.dimension != 0 || !prey.isEntityAlive() || prey.isSpectator()) {
                mob.setAttackTarget(null);
                continue;
            }
            // Far away: set down near the hunter instead of walking all that way.
            if (mob.getDistanceSq(prey) > 90 * 90) {
                BlockPos spot = siegeSpot(world, prey);
                if (spot != null) mob.setPositionAndUpdate(spot.getX() + .5, spot.getY(), spot.getZ() + .5);
            }
            if (buried(world, prey)) {
                mob.setAttackTarget(null);
                BlockPos up = surface(world, (int) Math.floor(prey.posX), (int) Math.floor(prey.posZ));
                if (mob.getDistanceSq(up) > 64) mob.getNavigator().tryMoveToXYZ(up.getX() + .5, up.getY(), up.getZ() + .5, 1.0);
            } else if (mob.getAttackTarget() != prey) mob.setAttackTarget(prey);
        }
    }
    // ------------------------------------------------------------------------------------------------ going in and out

    /** A teammate may follow the owner into the owner's own gate. */
    private static boolean teamOf(EntityPlayerMP player, java.util.UUID owner) {
        for (EntityPlayerMP mate : HunterTeam.mates(player)) if (mate.getUniqueID().equals(owner)) return true;
        return false;
    }

    static void touch(EntityPlayerMP player, EntityGate tear) {
        if (tear.penalty()) {
            PenaltyZone.portalTouched(player);
            return;
        }
        long now = Servants.worldTime(player);
        if (player.getEntityData().getLong(COOLDOWN) > now) return;
        player.getEntityData().setLong(COOLDOWN, now + 60);
        if (tear.exit()) {
            GateData.Gate held = GateData.get(player.getServer().getWorld(0)).gates.get(tear.gateId);
            if (held != null && held.red && !held.cleared && !player.isCreative()) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.gate.red.locked"), true);
                return;
            }
            leave(player);
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(player);
        WorldServer overworld = player.getServer().getWorld(0);
        GateData data = GateData.get(overworld);
        GateData.Gate gate = data.gates.get(tear.gateId);
        if (progress == null || gate == null || gate.broken) return;
        if (!player.isCreative() && !(gate.private_() && (player.getUniqueID().equals(gate.owner) || teamOf(player, gate.owner)))
                && PlayerExperience.levelAt(progress.playerExperience()) < GateRules.LEVELS[gate.rank]) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.gate.low_level", GateRules.LETTERS[gate.rank],
                    GateRules.LEVELS[gate.rank]), true);
            return;
        }
        if (progress.system.getInteger("ZoneTicks") > 0) return;
        WorldServer world = player.getServer().getWorld(ID);
        if (!gate.built) {
            if(gate.metro) {
                MetroGateLayout.build(world,gate.id,gate.rooms(),gate.metroWorks);
                gate.metroLit=true;
            } else GateDungeon.build(world, gate.id, gate.rank, gate.rooms(), gate.royal(), gate.marshal);
            gate.built = true;
            data.markDirty();
        }
        if (gate.metro && !gate.metroLit) MetroGateLayout.relightActive(world, data, gate);
        // Remember a spot a little away from the tear, so that coming out does not send the player straight back.
        double dx = player.posX - tear.posX, dz = player.posZ - tear.posZ, length = Math.max(.01, Math.sqrt(dx * dx + dz * dz));
        NBTTagCompound book = progress.system;
        book.setDouble("GateReturnX", tear.posX + dx / length * 2.5);
        book.setDouble("GateReturnY", tear.posY + .2);
        book.setDouble("GateReturnZ", tear.posZ + dz / length * 2.5);
        book.setLong("GateEnteredAt", player.getServer().getWorld(0).getTotalWorldTime() + 1);
        player.getEntityData().setBoolean(INSIDE, true);
        PenaltyZone.move(player, ID, gate.id * GateRules.SPACING + .5, GateRules.FLOOR + 1, 4.5);
        if (player.dimension == ID && GateTracking.privateAccess(player, gate))
            BestiaryProgressNetwork.enteredTrackedGate(player, 0, gate.id);
        // Facing the first door.
        player.connection.setPlayerLocation(player.posX, player.posY, player.posZ, 0, 0);
        PenaltySystem.announce(player, "necrocraft.gate.entered", GateRules.LETTERS[gate.rank]);
        if (gate.goblin()) player.sendMessage(new TextComponentTranslation("necrocraft.gate.goblins"));
        if (gate.red && !gate.cleared) PenaltySystem.announce(player, "necrocraft.gate.red.shut");
        if(gate.metro) player.sendMessage(new TextComponentTranslation(gate.metroWorks?"necrocraft.metro.works.enter":"necrocraft.metro.enter"));
    }

    /** Whether the player is strong enough for a gate of this rank; says so if not. Creative walks anywhere. */
    static boolean mayEnter(EntityPlayerMP player, int rank) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (player.isCreative() || progress != null && PlayerExperience.levelAt(progress.playerExperience()) >= GateRules.LEVELS[rank])
            return true;
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.gate.low_level", GateRules.LETTERS[rank], GateRules.LEVELS[rank]), true);
        return false;
    }

    /** A Queen beaten in her lair closes a gate of rank S: the System counts and pays it like any other. */
    static void lairCleared(EntityPlayerMP player, int rank) {
        reward(player, GateRules.clamp(rank));
    }

    private static void leave(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        for (BossInfoServer bar : BARS.values()) bar.removePlayer(player);
        player.getEntityData().setLong(COOLDOWN, Servants.worldTime(player) + 60);
        if (progress != null && progress.system.hasKey("GateReturnY")) {
            NBTTagCompound book = progress.system;
            PenaltyZone.move(player, 0, book.getDouble("GateReturnX"), book.getDouble("GateReturnY"), book.getDouble("GateReturnZ"));
        } else {
            BlockPos spawn = player.getServer().getWorld(0).getSpawnPoint();
            PenaltyZone.move(player, 0, spawn.getX() + .5, spawn.getY() + 1, spawn.getZ() + .5);
        }
    }

    @SubscribeEvent
    public static void player(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.dimension != ID || !player.isEntityAlive() || player.ticksExisted % 10 != 0) return;
        if (player.getEntityData().getBoolean("NecroCraftGateFailed")) {
            player.getEntityData().setBoolean("NecroCraftGateFailed", false);
            leave(player);
            player.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 1200, 0));
            PenaltySystem.announce(player, "necrocraft.gate.defeated");
            return;
        }
        if (player.isCreative() || player.isSpectator()) return;
        GateData data = GateData.get(player.getServer().getWorld(0));
        if (!data.gates.containsKey(GateRules.instanceAt(player.posX)) || player.posY < GateRules.FLOOR - 4) leave(player);
    }

    /** Falling in a gate throws the player out, with the inventory kept. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void death(LivingDeathEvent event) {
        EntityLivingBase dead = event.getEntityLiving();
        if (!(dead instanceof EntityPlayerMP) || dead.dimension != ID) return;
        EntityPlayerMP hunter = (EntityPlayerMP) dead;
        GateData.Gate gate = GateData.get(hunter.getServer().getWorld(0)).gates.get(GateRules.instanceAt(hunter.posX));
        // A fatal event already has zero health, so test the same entry geometry without requiring isEntityAlive.
        boolean watcherFall = activeWatcherFinal(gate) && !hunter.isSpectator() && !hunter.isCreative()
                && !(hunter instanceof net.minecraftforge.common.util.FakePlayer)
                && EntityStoneWatcher.arenaFloor(gate.id,hunter.posX,hunter.posY,hunter.posZ);
        event.setCanceled(true);
        dead.setHealth(watcherFall ? 1F : dead.getMaxHealth() / 2);
        dead.extinguish();
        dead.clearActivePotions();
        // The move home happens on a later tick, outside the damage code.
        dead.getEntityData().setBoolean("NecroCraftGateFailed", true);
        dead.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 40, 4));
    }

    private static boolean protectedFrom(net.minecraft.world.World world, EntityPlayer player) {
        return world.provider.getDimension() == ID && !player.isCreative();
    }

    @SubscribeEvent
    public static void breaking(BlockEvent.BreakEvent event) {
        if (protectedFrom(event.getWorld(), event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void placing(BlockEvent.PlaceEvent event) {
        if (protectedFrom(event.getWorld(), event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void blast(ExplosionEvent.Detonate event) {
        if (event.getWorld().provider.getDimension() == ID) event.getAffectedBlocks().clear();
    }

    @SubscribeEvent
    public static void pearl(EnderTeleportEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayer && event.getEntityLiving().dimension == ID) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP)
            for (BossInfoServer bar : BARS.values()) bar.removePlayer((EntityPlayerMP) event.player);
    }
}
