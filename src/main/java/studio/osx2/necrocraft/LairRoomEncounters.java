package studio.osx2.necrocraft;

import net.minecraft.block.BlockChest;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class LairRoomEncounters {
    static final String ROOM = "necrocraft.lair_wave";
    private static final int VACANCY_TICKS = 60 * 20;
    private static final int NEST_ROOM = 3;
    private static final double[] GUARD_HANG_HEIGHTS = {1.10, 4.3, 2.35};
    private static final double[] NEST_HANG_HEIGHTS = {.48, 4.70, 8.4, 2.05, 6.55, .90, 3.5, 9.1, 1.45, 5.25};

    private LairRoomEncounters() {}

    static boolean canPass(World world, BlockPos door, EntityPlayer player) {
        if (!(world instanceof WorldServer) || player.isCreative() || world.getDifficulty() == EnumDifficulty.PEACEFUL) return true;
        LairEntranceData data = LairEntranceData.get((WorldServer) world);
        if (data.entrance == null) return true;
        int required = 0;
        for (int i = 0; i < data.layout.gates.length; i++) {
            if (door.equals(at(data, SpiderLairLayout.gateX(false), data.layout.gates[i]))) required = i + 1;
        }
        if (door.equals(data.layout.arenaGateRoot(data))) required = data.layout.rooms.length;
        for (int i = 0; i < required; i++) {
            if (i == 2 && data.layout == SpiderLairLayout.COCOON_VAULT
                    && (required == 3 || data.cocoonRoom.isCleared())) continue;
            if ((i != 0 || data.ceilingWave == 4) && (i != 1 || data.stitchWave == 4) && (data.wavesStarted & (1 << i)) != 0 && data.occupants.get(i).isEmpty()) continue;
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair.wave.blocked"), true);
            return false;
        }
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void protectClosedGate(BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() != SpiderGate.BLOCK) return;
        SpiderGateTile tile = SpiderGate.tile(event.getWorld(), event.getPos());
        SpiderGateTile master = tile == null ? null : tile.master();
        if (master != null && !canPass(event.getWorld(), master.getPos(), event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void stitchTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        WorldServer w = (WorldServer) event.world;
        LairEntranceData d = LairEntranceData.find(w);
        if (d != null && d.entrance != null) {
            if (d.stitchWave != 4 && w.getDifficulty() != EnumDifficulty.PEACEFUL) d.stitch.tick(w, d);
            if (d.layout == SpiderLairLayout.COCOON_VAULT) d.cocoonRoom.tick(w, d);
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        LairEntranceData data = LairEntranceData.find((WorldServer) event.getWorld());
        if (data != null && data.retiredFixturesPending != 0) data.checkRetiredFixtures = true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 5 != 0) return;
        WorldServer world = (WorldServer) event.world;
        LairEntranceData data = LairEntranceData.get(world);
        if (data.entrance == null) return;
        long now = world.getTotalWorldTime();
        LairTorchSequence.tick(world, data, now);
        if (now % 20 != 0) return;
        if (data.checkRetiredFixtures) removeRetiredFixtures(world, data);
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL && data.wavesStarted != 0) resetExpedition(world, data);
        boolean inside = data.layout.sections.stream().anyMatch(section -> hasVisitor(world, section.bounds(data), false));
        if (!inside && data.wavesStarted != 0 && data.leftAt < 0) {
            data.leftAt = now;
            data.markDirty();
        }
        if (data.leftAt >= 0 && now - data.leftAt >= VACANCY_TICKS) resetExpedition(world, data);
        if (!inside) return;
        if (data.leftAt >= 0) {
            data.leftAt = -1;
            data.markDirty();
        }
        for (int room = 0; room < data.layout.rooms.length; room++) {
            SpiderLairLayout.Section section = data.layout.rooms[room];
            if (!hasVisitor(world, section.bounds(data), false)) continue;
            if (room == 2 && data.layout == SpiderLairLayout.COCOON_VAULT) continue;
            dressSection(world, data, section, room, false);
            placeChests(world, data, room);
            dressSides(world, data, section, room, false);
            placeLootCocoons(world, data, section, room);
            if (room > 1) placeBroodCocoon(world,data,section,room);
            if (world.getDifficulty() != EnumDifficulty.PEACEFUL
                    && hasVisitor(world, section.bounds(data), true)) {
                if (room == 0) populateCeilingWave(world, data);
                else if (room == 3 && data.layout.expanded()) populateExecutioner(world, data, section);
                else if (room != 1) populate(world, data, room);
            }
            ambience(world, data, section, room, now);
        }
        if (hasVisitor(world, data.layout.arena.bounds(data), false)) {
            dressSection(world, data, data.layout.arena, 4, true);
            dressSides(world, data, data.layout.arena, 4, true);
            placeLootCocoons(world, data, data.layout.arena, 4);
            placeBroodCocoon(world,data,data.layout.arena,4);
            ambience(world, data, data.layout.arena, 4, now);
        }
    }

    private static void removeRetiredFixtures(WorldServer world, LairEntranceData data) {
        int pending = data.retiredFixturesPending;
        data.checkRetiredFixtures = false;
        for (int room = 0; room < data.layout.rooms.length; room++) {
            removeRetiredFixtures(world, data, data.layout.rooms[room], room);
        }
        removeRetiredFixtures(world, data, data.layout.arena, SpiderLairLayout.QUEEN_STAGE);
        if (data.layout.grand) {
            SpiderLairLayout.Section first = data.layout.rooms[0], fourth = data.layout.rooms[3];
            removeRetiredFixture(world, data, LairEntranceData.FIRST_HUSK, first.right - 3, first.start + 8, LairDecor.GREY_HUSK);
            removeRetiredFixture(world, data, LairEntranceData.FOURTH_HUSK, fourth.left + 3, fourth.start + 8, LairDecor.GREY_LARGE_HUSK);
        }
        if (data.retiredFixturesPending != pending) data.markDirty();
    }

    private static void removeRetiredFixtures(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section, int room) {
        int firstBit = 1 << (room * LairEntranceData.FIXTURE_BITS_PER_SECTION);
        if ((data.retiredFixturesPending & (15 * firstBit)) == 0) return;
        // These are the original dressSection/dressSides floor slots, not all blocks of those types.
        removeRetiredFixture(world, data, firstBit, section.left + 3, section.end - 5, LairDecor.IDOL);
        removeRetiredFixture(world, data, firstBit << 1, section.right - 3, section.end - 5, LairDecor.IDOL);
        removeRetiredFixture(world, data, firstBit << 2, section.left + 3, section.start + 8, LairDecor.BONES);
        removeRetiredFixture(world, data, firstBit << 3, section.right - 3, section.end - 8, LairDecor.BONES);
    }

    private static void removeRetiredFixture(WorldServer world, LairEntranceData data, int bit, int x, int depth, Block block) {
        if ((data.retiredFixturesPending & bit) == 0) return;
        BlockPos pos = at(data, x, depth);
        Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        if (!data.playerBlocks.contains(pos.toLong()) && chunk.getBlockState(pos).getBlock() == block
                && !world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2)) {
            data.checkRetiredFixtures = true;
            return;
        }
        data.retiredFixturesPending &= ~bit;
    }

    private static boolean hasVisitor(WorldServer world, AxisAlignedBB area, boolean survivalOnly) {
        return !world.getEntitiesWithinAABB(EntityPlayer.class, area, p -> p.isEntityAlive()
                && !p.isSpectator() && (!survivalOnly || !p.isCreative())).isEmpty();
    }

    private static void populateCeilingWave(WorldServer world, LairEntranceData data) {
        SpiderLairLayout.Section room = data.layout.rooms[0];
        AxisAlignedBB bounds = room.bounds(data);
        if (!world.isAreaLoaded(new BlockPos(bounds.minX, bounds.minY, bounds.minZ),
                new BlockPos(bounds.maxX - 1, bounds.maxY - 1, bounds.maxZ - 1))) return;
        // Only ordinary hostile spiders in this room are retired. Never remove a player's servant.
        for (EntitySpider old : world.getEntitiesWithinAABB(EntitySpider.class, bounds,
                e -> (e.getClass() == EntitySpider.class || e.getClass() == EntityCaveSpider.class)
                        && Servants.ownerOf(e) == null)) {
            old.setDead();
        }

        Set<UUID> alive = data.occupants.get(0);
        if (data.ceilingWave == 0) {
            // A completed expedition stays completed. An in-progress legacy room starts wave one.
            if ((data.wavesStarted & 1) != 0 && alive.isEmpty()) {
                data.ceilingWave = 4;
            } else {
                for (UUID id : alive) {
                    Entity old = world.getEntityFromUuid(id);
                    if (old != null) old.setDead();
                }
                alive.clear();
                data.ceilingWave = 1;
            }
            data.markDirty();
        }
        if (data.ceilingWave == 4 || !alive.isEmpty()) return;
        int middle = (room.start + room.end) / 2;
        int[][] anchors = data.ceilingWave == 1 ? new int[][]{{0, middle}}
                : data.ceilingWave == 2 ? new int[][]{{-4, middle}, {4, middle}}
                : new int[][]{{-4, middle}, {4, middle}, {0, middle + 4}};
        List<EntityCeilingSpider> wave = new ArrayList<>(anchors.length);
        List<BlockPos> chosen = new ArrayList<>(anchors.length);
        for (int[] anchor : anchors) {
            EntityCeilingSpider staged = null;
            // Keep the spawn anchors separated but allow for beams or props in either layout.
            for (int r = 0; r <= 6 && staged == null; r++) {
                for (int dz = -r; dz <= r && staged == null; dz++) {
                    for (int dx = -r; dx <= r; dx++) {
                        if (Math.abs(dx) + Math.abs(dz) != r) continue;
                        int x = anchor[0] + dx, z = anchor[1] + dz;
                        if (x < room.left + 2 || x > room.right - 2 || z < room.start + 3 || z > room.end - 3) continue;
                        BlockPos feet = at(data, x, z);
                        if (chosen.stream().anyMatch(pos -> pos.distanceSq(feet) < 9)) continue;
                        int roof = EntityCeilingSpider.findCeiling(world, feet);
                        if (roof == 0 || roof > bounds.maxY) continue;
                        EntityCeilingSpider mob = new EntityCeilingSpider(world);
                        if (!mob.stage(feet, bounds)) continue;
                        mob.getEntityData().setInteger(ROOM, 1);
                        chosen.add(feet);
                        staged = mob;
                        break;
                    }
                }
            }
            if (staged == null) return;
            wave.add(staged);
        }
        for (EntityCeilingSpider mob : wave) {
            alive.add(mob.getUniqueID());
            if (!world.spawnEntity(mob)) {
                for (EntityCeilingSpider spawned : wave) spawned.setDead();
                alive.clear();
                return;
            }
        }
        data.wavesStarted |= 1;
        data.markDirty();
        for (EntityPlayer player : world.getEntitiesWithinAABB(EntityPlayer.class, bounds)) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair.ceiling.wave", data.ceilingWave), true);
        }
    }

    private static void populateExecutioner(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section) {
        int bit = 1 << 3;
        Set<UUID> occupants = data.occupants.get(3);
        if ((data.wavesStarted & bit) != 0 && occupants.isEmpty()) return;
        AxisAlignedBB bounds = section.bounds(data);
        if (!world.isAreaLoaded(new BlockPos(bounds.minX, bounds.minY, bounds.minZ),
                new BlockPos(bounds.maxX-1, bounds.maxY-1, bounds.maxZ-1))) return;
        for (UUID id : occupants) if (world.getEntityFromUuid(id) instanceof EntityCrimsonExecutioner) return;
        int center = (section.start + section.end) / 2;
        EntityCrimsonExecutioner boss = null;
        for (int r = 0; r <= 5 && boss == null; r++) {
            for (int dz = -r; dz <= r && boss == null; dz++) for (int dx = -r; dx <= r; dx++) {
                if (Math.abs(dx)+Math.abs(dz)!=r) continue;
                BlockPos feet = at(data, dx, center+dz);
                if (!ServantAi.safeGround(world, feet)) continue;
                EntityCrimsonExecutioner candidate = new EntityCrimsonExecutioner(world);
                float yaw = SpiderAim.yaw(feet.getX()+.5,feet.getZ()+.5,
                        new net.minecraft.util.math.Vec3d(at(data,0,section.start+2)).addVector(.5,0,.5));
                if (!candidate.stage(feet, bounds, yaw)) continue;
                boss = candidate;
                break;
            }
        }
        if (boss == null) return;
        // Migrate an unfinished older wave; never respawn a completed room.
        Set<UUID> old = new java.util.HashSet<>(occupants);
        occupants.add(boss.getUniqueID());
        boss.getEntityData().setInteger(ROOM, 4);
        if (!world.spawnEntity(boss)) {
            occupants.remove(boss.getUniqueID());
            return;
        }
        for (UUID id : old) {
            Entity entity = world.getEntityFromUuid(id);
            if (entity != null && Servants.ownerOf(entity)==null) entity.setDead();
            occupants.remove(id);
        }
        data.wavesStarted |= bit;
        data.markDirty();
        boss.playSound(SoundEvents.ENTITY_SPIDER_AMBIENT,1.2F,.52F);
    }

    private static void populate(WorldServer world, LairEntranceData data, int room) {
        int bit = 1 << room;
        if ((data.wavesStarted & bit) != 0) return;
        boolean expanded = data.layout.expanded();
        boolean nest = expanded && room == NEST_ROOM - 1;
        boolean guardRoom = expanded && room == 3;
        int count = nest ? 8 + world.rand.nextInt(2) : expanded ? (room == 3 ? 5 : 4 + 2 * room) + world.rand.nextInt(2)
                : room == 0 ? 4 : 5 + world.rand.nextInt(2);
        SpiderLairLayout.Section section = data.layout.rooms[room];
        // Two more spiders for every other hunter in the room, up to six more; the nest eggs and the guard room stay as they are.
        int base = count;
        if (!nest && !guardRoom) count += Math.min(6, 2 * Math.max(0, hunters(world, data, section) - 1));
        List<Entity> wave = new ArrayList<>(count);
        BlockPos a = at(data, section.left + 1, section.start + 1);
        BlockPos b = at(data, section.right - 1, section.end - 1).up(5);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ()));
        if (!world.isAreaLoaded(min, max)) return;
        List<BlockPos> spots = waveSpots(world, data, section, room);
        if (nest) spots = distributeNestSpots(data, section, spots);
        if (guardRoom) prepareGuardEggs(world, data, section, spots, wave, count - 3);
        int firstSpider = wave.size();
        for (BlockPos spot : spots) {
            if (!ServantAi.safeGround(world, spot)) continue;
            if (nest) {
                if (!world.isAirBlock(spot) || !world.isAirBlock(spot.up())) continue;
                int delay = 14 * 20 + wave.size() * 24;
                double lift = NEST_HANG_HEIGHTS[wave.size() % NEST_HANG_HEIGHTS.length];
                QueenMarker egg = QueenMarker.lairEgg(world, data.entrance, NEST_ROOM, spot, delay, wave.size() % 2 == 0, lift);
                if (egg == null) continue;
                wave.add(egg);
            } else {
                boolean guard = guardRoom && wave.size() == firstSpider;
                EntitySpider spider = makeSpider(world, spot, 0, room, false, guard);
                if (spider == null) continue;
                wave.add(spider);
            }
            if (wave.size() == count) break;
        }
        if (wave.size() < base) return;
        Set<UUID> occupants = occupants(data, room + 1);
        for (Entity entity : wave) {
            occupants.add(entity.getUniqueID());
            if (!world.spawnEntity(entity)) {
                for (Entity spawned : wave) {
                    occupants.remove(spawned.getUniqueID());
                    spawned.setDead();
                }
                return;
            }
        }
        data.wavesStarted |= bit;
        data.markDirty();
        if (expanded && (room == 0 || room == 3)) {
            int depth = section.start + (room == 0 ? 10 : 14);
            for (int flank : new int[]{section.left + 4, section.right - 3}) {
                world.playSound(null, at(data, flank, depth), SoundEvents.ENTITY_SPIDER_STEP,
                        SoundCategory.HOSTILE, 1.12F, room == 0 ? .88F : .68F);
            }
        } else {
            world.playSound(null, at(data, 0, (section.start + section.end) / 2), SoundEvents.ENTITY_SPIDER_AMBIENT,
                    SoundCategory.HOSTILE, 1.05F, .85F - room * .09F);
        }
    }

    /** Hunters who are with the room: inside it or close to its door, in this world, alive and not in spectator mode. */
    private static int hunters(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section) {
        BlockPos middle = at(data, 0, (section.start + section.end) / 2);
        int n = 0;
        for (net.minecraft.entity.player.EntityPlayer p : world.playerEntities) {
            if (p.isSpectator() || !p.isEntityAlive() || p instanceof net.minecraftforge.common.util.FakePlayer) continue;
            double dx = p.posX - middle.getX(), dz = p.posZ - middle.getZ();
            if (dx * dx + dz * dz <= 48 * 48 && Math.abs(p.posY - middle.getY()) <= 24) n++;
        }
        return n;
    }

    private static void prepareGuardEggs(WorldServer world, LairEntranceData data, SpiderLairLayout.Section room,
                                         List<BlockPos> spiderSpots, List<Entity> wave, int count) {
        List<BlockPos> candidates = new ArrayList<>();
        candidates.add(at(data, -9, room.start + 11));
        candidates.add(at(data, 9, room.start + 17));
        candidates.add(at(data, -7, room.end - 9));
        candidates.addAll(spiderSpots);
        List<BlockPos> occupied = new ArrayList<>();
        for (BlockPos spot : candidates) {
            if (!ServantAi.safeGround(world, spot) || !world.isAirBlock(spot) || !world.isAirBlock(spot.up())
                    || occupied.stream().anyMatch(pos -> pos.distanceSq(spot) < 9)) continue;
            int i = wave.size();
            QueenMarker egg = QueenMarker.lairEgg(world, data.entrance, 4, spot, (10 + 4 * i) * 20, i % 2 == 0,
                    GUARD_HANG_HEIGHTS[i]);
            if (egg == null) continue;
            wave.add(egg);
            occupied.add(spot);
            if (wave.size() == count) break;
        }
        spiderSpots.removeIf(candidate -> occupied.stream().anyMatch(spot -> spot.distanceSq(candidate) < 5));
    }

    private static List<BlockPos> distributeNestSpots(LairEntranceData data, SpiderLairLayout.Section room, List<BlockPos> fallback) {
        List<BlockPos> spread = new ArrayList<>();
        spread.add(at(data, room.left + 3, room.start + 4));
        spread.add(at(data, room.right - 3, room.start + 4));
        spread.add(at(data, room.left + 3, room.end - 4));
        spread.add(at(data, room.right - 3, room.end - 4));
        int[] offsets = {5, 11, 17, 23, 28};
        for (int offset : offsets) {
            for (int x : new int[]{-10, 10, -5, 5, 0}) {
                int depth = room.start + offset + (Math.floorMod(x, 10) != 0 ? 1 : 0);
                spread.add(at(data, x, depth));
            }
        }
        fallback.removeIf(candidate -> spread.stream().anyMatch(placed -> placed.distanceSq(candidate) < 5));
        spread.addAll(fallback);
        return spread;
    }

    private static List<BlockPos> waveSpots(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section, int room) {
        List<BlockPos> all = new ArrayList<>();
        List<BlockPos> left = new ArrayList<>(), right = new ArrayList<>();
        boolean flanks = data.layout.expanded() && (room == 0 || room == 3);
        for (int depth = section.start + 4; depth <= section.end - 2; depth += 3) {
            for (int x = section.left + 4; x <= section.right - 3; x += 3) {
                BlockPos spot = at(data, x, depth);
                all.add(spot);
                if (depth <= section.start + 19 && Math.abs(x) >= 4) (x < 0 ? left : right).add(spot);
            }
        }
        Collections.shuffle(all, world.rand);
        if (!flanks) return all;
        Collections.shuffle(left, world.rand);
        Collections.shuffle(right, world.rand);
        List<BlockPos> ordered = new ArrayList<>(all.size() + 1);
        if (room == 3) ordered.add(at(data, 0, section.start + 13));
        for (int i = 0; i < Math.min(left.size(), right.size()); i++) {
            ordered.add(left.get(i));
            ordered.add(right.get(i));
        }
        all.removeAll(ordered);
        ordered.addAll(all);
        return ordered;
    }

    @Nullable
    private static EntitySpider makeSpider(WorldServer world, BlockPos spot, double lift, int room, boolean cave, boolean guard) {
        EntitySpider spider = cave ? new EntityCaveSpider(world) : new EntitySpider(world);
        spider.setPosition(spot.getX() + .5, spot.getY() + lift, spot.getZ() + .5);
        if (!Servants.hasRoom(spider, world, spider.getEntityBoundingBox())) return null;
        spider.enablePersistence();
        if (room >= 2) {
            spider.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(guard ? 36 : (cave ? 14 : 19) + room * 2);
            spider.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(guard ? .29 : .30 + room * .025);
            spider.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(guard ? 7 : 2 + room);
            if (guard) {
                spider.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(5);
            }
            spider.setHealth(spider.getMaxHealth());
        }
        spider.getEntityData().setInteger(ROOM, room + 1);
        return spider;
    }

    static boolean isActiveLairEgg(QueenMarker egg) {
        LairEntranceData data = LairEntranceData.get((WorldServer) egg.world);
        int room = egg.lairRoom();
        return data.layout.expanded() && room >= NEST_ROOM && room <= data.layout.rooms.length
                && data.entrance != null && data.entrance.equals(egg.nestEntrance())
                && occupants(data, room).contains(egg.getUniqueID());
    }

    static boolean resolveLairEgg(QueenMarker egg, boolean hatch) {
        if (!isActiveLairEgg(egg)) return false;
        WorldServer world = (WorldServer) egg.world;
        LairEntranceData data = LairEntranceData.get(world);
        int room = egg.lairRoom();
        Set<UUID> occupants = occupants(data, room);
        BlockPos floor = new BlockPos(egg.posX, egg.posY, egg.posZ);
        if (hatch && world.getDifficulty() != EnumDifficulty.PEACEFUL && world.isAirBlock(floor)) {
            EntitySpider spider = makeSpider(world, floor, egg.posY - floor.getY() + .94,
                    room - 1, egg.caveHatchling(), false);
            if (spider == null) spider = makeSpider(world, floor, 0, room - 1, egg.caveHatchling(), false);
            if (spider != null) {
                occupants.add(spider.getUniqueID());
                if (world.spawnEntity(spider)) {
                    removeOccupant(egg, data, room);
                    return true;
                }
                occupants.remove(spider.getUniqueID());
            }
        }
        removeOccupant(egg, data, room);
        return false;
    }

    private static void dressSection(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section,
                                     int room, boolean arena) {
        int bit = 1 << room;
        if ((data.lightingInstalled & bit) != 0) return;
        boolean loaded = true;
        int[] rows = arena ? new int[]{-13, -6, 5, 12} : new int[]{section.left / 2, section.right / 2};
        for (int x : rows) {
            for (int depth = section.start + 5; depth < section.end - 2; depth += 7) {
                loaded &= removeOldTorch(world, at(data, x, depth));
            }
        }
        int center = (section.start + section.end) / 2;
        for (int x : new int[]{section.left + 3, section.right - 3}) {
            loaded &= removeOldTorch(world, at(data, x, section.start + 3));
        }

        for (int x : new int[]{section.left + 1, section.right - 1}) {
            EnumFacing towardRoom = x < 0 ? data.forward.rotateY() : data.forward.rotateYCCW();
            for (int depth = section.start + 4; !arena && depth <= section.end - 3; depth += 5) {
                loaded &= installTorchNear(world, SpiderLairLayout.at(data, x, 2, depth), towardRoom);
            }
            for (int depth : new int[]{section.start + 3, center + 2, section.end - 3}) {
                loaded &= installWallFixture(world, SpiderLairLayout.at(data, x, 3, depth), LairDecor.WALL_WEB, towardRoom);
            }
            for (int depth : new int[]{section.start + 7, section.end - 5}) {
                BlockPos skeleton = SpiderLairLayout.at(data, x, 0, depth);
                if (!world.isBlockLoaded(skeleton.up())) {
                    loaded = false;
                } else if (world.isAirBlock(skeleton.up())) {
                    loaded &= installWallFixture(world, skeleton, LairDecor.CHAINED_SKELETON, towardRoom);
                }
            }
        }
        for (int x : arena ? new int[0] : new int[]{-7, 6}) {
            loaded &= installTorchNear(world, SpiderLairLayout.at(data, x, 2, section.start + 1), data.forward);
            loaded &= installTorchNear(world, SpiderLairLayout.at(data, x, 2, section.end - 1), data.forward.getOpposite());
        }
        int[] hangRows = arena ? new int[]{-12, 0, 11} : (room == NEST_ROOM - 1 ? new int[]{-7, 7} : new int[]{-3, 2});
        for (int x : hangRows) {
            int index = 0;
            for (int depth : new int[]{section.start + 5, center, section.end - 5}) {
                BlockPos anchor = SpiderLairLayout.at(data, x, section.roof - 2, depth);
                int drop = Math.min(section.roof - 5, (arena ? 12 : 3) + index++ % 2);
                loaded &= hangLamp(world, anchor, drop);
            }
        }
        if (loaded) {
            data.lightingInstalled |= bit;
            data.markDirty();
        }
    }

    private static void dressSides(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section,
                                   int room, boolean arena) {
        int bit = 1 << room;
        if ((data.sideDecorInstalled & bit) != 0) return;
        boolean loaded = true;
        for (int oldX : new int[]{section.left + 5, section.right - 5}) {
            for (int oldZ : new int[]{section.start + 10, section.end - 7}) {
                BlockPos old = at(data, oldX, oldZ);
                if (!world.isBlockLoaded(old)) loaded = false;
                else if (world.getBlockState(old).getBlock() == LairDecor.BONE_HEAP
                        && !data.playerBlocks.contains(old.toLong())) world.setBlockToAir(old);
            }
        }
        int[] edge = {section.left + 3, section.right - 3};
        for (int side = 0; side < edge.length; side++) {
            int x = edge[side];
            int depth = side == 0 ? section.start + 6 : section.end - 6;
            int size = arena ? 3 : (room + side) % 3;
            BlockPos heap = at(data, x, depth);
            if (!world.isBlockLoaded(heap)) {
                loaded = false;
            } else if (world.isAirBlock(heap) && ServantAi.safeGround(world, heap)
                    && world.getEntitiesWithinAABB(QueenMarker.class, new AxisAlignedBB(heap).grow(1.7, 0, 1.7)
                    .expand(0, arena ? 6 : 4, 0)).isEmpty()) {
                world.setBlockState(heap, LairDecor.heap(size), 3);
            }
            int outer = side == 0 ? section.left + 1 : section.right - 1;
            EnumFacing face = side == 0 ? data.forward.rotateY() : data.forward.rotateYCCW();
            for (int delta : new int[]{-1, 0, 1}) {
                loaded &= installWallFixture(world, SpiderLairLayout.at(data, outer, 4 + Math.abs(delta), depth + delta),
                        LairDecor.WALL_WEB, face);
            }
        }
        if (loaded) {
            data.sideDecorInstalled |= bit;
            data.markDirty();
        }
    }

    private static boolean hangLamp(WorldServer world, BlockPos anchor, int drop) {
        BlockPos lamp = anchor.down(drop);
        if (!world.isBlockLoaded(anchor.up()) || !world.isBlockLoaded(lamp)) return false;
        if (!world.isSideSolid(anchor.up(), EnumFacing.DOWN, false)) return true;
        if (world.getBlockState(lamp).getBlock() == LairDecor.CAGE) return true;
        if (!world.isAirBlock(lamp)) return true;
        for (int i = 0; i < drop; i++) {
            BlockPos link = anchor.down(i);
            Block current = world.getBlockState(link).getBlock();
            if (current != Blocks.AIR && current != LairDecor.CHAIN && (i != 0 || current != LairDecor.CAGE)) return true;
        }
        for (int i = 0; i < drop; i++) world.setBlockState(anchor.down(i), LairDecor.CHAIN.getDefaultState(), 3);
        world.setBlockState(lamp, LairDecor.CAGE.getDefaultState(), 3);
        return true;
    }

    private static boolean installTorchNear(WorldServer world, BlockPos anchor, EnumFacing towardRoom) {
        EnumFacing across = towardRoom.rotateY();
        boolean loaded = true;
        for (int level = 0; level < 2; level++) {
            for (int delta : new int[]{0, 1, -1, 2, -2}) {
                BlockPos pos = anchor.up(level).offset(across, delta);
                loaded &= installWallFixture(world, pos, LairDecor.WALL_TORCH, towardRoom);
                if (world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock() == LairDecor.WALL_TORCH) return loaded;
            }
        }
        return loaded;
    }

    private static boolean removeOldTorch(WorldServer world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) return false;
        if (world.getBlockState(pos).getBlock() == LairDecor.TORCH) world.setBlockToAir(pos);
        return true;
    }

    private static boolean installWallFixture(WorldServer world, BlockPos pos, Block fixture, EnumFacing towardRoom) {
        BlockPos support = pos.offset(towardRoom.getOpposite());
        if (!world.isBlockLoaded(pos) || !world.isBlockLoaded(support)) return false;
        if (world.isAirBlock(pos) && world.isSideSolid(support, towardRoom, false)) {
            world.setBlockState(pos, LairDecor.onWall(fixture, towardRoom), 3);
        } else {
            prepareRemainsTile(world, pos, fixture);
        }
        return true;
    }

    private static void prepareRemainsTile(WorldServer world, BlockPos pos, Block fixture) {
        if ((fixture == LairDecor.BONE_HEAP || fixture == LairDecor.CHAINED_SKELETON)
                && world.getBlockState(pos).getBlock() == fixture) world.getTileEntity(pos);
    }

    private static void placeBroodCocoon(WorldServer world,LairEntranceData data,SpiderLairLayout.Section section,int room) {
        int bit = 1 << room;
        if ((data.broodCocoonsPlaced & bit) != 0) return;
        BlockPos origin = at(data,(section.left+section.right)/2,(section.start+section.end)/2);
        if (DungeonCocoons.install(world,data.entrance,origin,data.forward,data.forward.rotateYCCW(),
                section.bounds(data),false,false,false,-2)) {
            data.broodCocoonsPlaced |= bit;
            data.markDirty();
        }
    }

    private static void placeLootCocoons(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section, int room) {
        for (int side = 0; side < 2; side++) {
            int bit = 1 << (room * 2 + side);
            if ((data.lootCocoonsPlaced & bit) != 0) continue;
            int x = side == 0 ? section.left + 4 : section.right - 4;
            int z = side == 0 ? section.end - 8 : section.start + 9;
            int inward = side == 0 ? 1 : -1;
            boolean installed = false;
            for (int delta : new int[]{0, 1, -1, 2, -2}) {
                BlockPos spot = at(data, x + (Math.abs(delta) == 2 ? inward : 0), z + delta);
                if (!world.isBlockLoaded(spot.up()) || !world.isAirBlock(spot) || !world.isAirBlock(spot.up())
                        || !ServantAi.safeGround(world, spot)) continue;
                double lift = side == (room & 1) ? .65 + room * .24 : Math.max(3.1, section.roof * .50);
                QueenMarker cocoon = QueenMarker.lootCocoon(world, data.entrance, spot, lift);
                if (cocoon == null || !world.spawnEntity(cocoon)) continue;
                installed = true;
                break;
            }
            if (!installed) {
                BlockPos center = at(data,(section.left+section.right)/2,(section.start+section.end)/2);
                EnumFacing edge = side == 0 ? data.forward.rotateYCCW() : data.forward.rotateY();
                installed = DungeonCocoons.install(world,data.entrance,center,data.forward,edge,
                        section.bounds(data),false,true,false,1);
            }
            if (installed) {
                data.lootCocoonsPlaced |= bit;
                data.markDirty();
            }
        }
    }

    private static void placeChests(WorldServer world, LairEntranceData data, int room) {
        boolean expanded = data.layout.expanded();
        SpiderLairLayout.Section section = data.layout.rooms[room];
        BlockPos[] locations = new BlockPos[2];
        for (int side = 0; side < locations.length; side++) locations[side] = sideChest(world, data, section, room, side);
        int mask = 3 << (2 * room);
        if ((data.bonusChests & mask) == mask && (!expanded || (data.enhancedChests & mask) == mask)) return;
        long seed = world.getSeed() ^ data.entrance.toLong() ^ (room * 587L);
        Random random = new Random(seed);
        int bread = 13 + random.nextInt(3);
        int leftBread = 4 + random.nextInt(bread - 7);
        int sword = random.nextInt(2);
        int goldLeft = random.nextInt(2) + random.nextInt(2);
        int milk = random.nextInt(2);
        for (int i = 0; i < 2; i++) {
            int bit = 1 << (room * 2 + i);
            boolean bonus = (data.bonusChests & bit) == 0;
            boolean enhance = expanded && (data.enhancedChests & bit) == 0;
            if (!bonus && !enhance) continue;
            BlockPos pos = locations[i];
            if (!world.isBlockLoaded(pos)) continue;
            boolean newChest = (data.chestsInstalled & bit) == 0;
            if (newChest) {
                if (!world.isAirBlock(pos) || !ServantAi.safeGround(world, pos)) continue;
                EnumFacing facing = i == 0 ? data.forward.rotateY() : data.forward.rotateYCCW();
                if (!world.setBlockState(pos, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, facing), 3)) continue;
            }
            TileEntity tile = world.getTileEntity(pos);
            if (!(tile instanceof TileEntityChest)) continue;
            TileEntityChest chest = (TileEntityChest) tile;
            List<Integer> slots = new ArrayList<>(chest.getSizeInventory());
            for (int slot = 0; slot < chest.getSizeInventory(); slot++) {
                if (chest.getStackInSlot(slot).isEmpty()) slots.add(slot);
            }
            Collections.shuffle(slots, new Random(seed + i));
            int gold = bonus ? (i == 0 ? goldLeft : 2 - goldLeft) : 0;
            boolean addMilk = bonus && i == milk;
            List<ItemStack> extras = newChest && expanded
                    ? supplies(room, new Random(seed ^ (137L + i))) : Collections.emptyList();
            List<ItemStack> improved = enhance ? improvedSupplies(room, i, new Random(seed ^ (1709L + i)))
                    : Collections.emptyList();
            if (slots.size() < (newChest ? 3 : 0) + (gold > 0 ? 1 : 0) + (addMilk ? 1 : 0)
                    + extras.size() + improved.size()) continue;
            int index = 0;
            if (newChest) {
                chest.setInventorySlotContents(slots.get(index++), new ItemStack(Items.APPLE));
                chest.setInventorySlotContents(slots.get(index++), new ItemStack(Items.BREAD, i == 0 ? leftBread : bread - leftBread));
                chest.setInventorySlotContents(slots.get(index++), new ItemStack(i == sword ? Items.IRON_SWORD : Items.SHIELD));
            }
            if (gold > 0) chest.setInventorySlotContents(slots.get(index++), new ItemStack(Items.GOLDEN_APPLE, gold));
            if (addMilk) chest.setInventorySlotContents(slots.get(index++), new ItemStack(Items.MILK_BUCKET));
            for (ItemStack stack : extras) chest.setInventorySlotContents(slots.get(index++), stack);
            for (ItemStack stack : improved) chest.setInventorySlotContents(slots.get(index++), stack);
            chest.markDirty();
            data.chestsInstalled |= bit;
            data.bonusChests |= bit;
            if (enhance) data.enhancedChests |= bit;
            data.markDirty();
        }
    }

    private static BlockPos sideChest(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section,
                                      int room, int side) {
        int bit = 1 << (room * 2 + side);
        int center = (section.start + section.end) / 2;
        BlockPos next = at(data, side == 0 ? section.left + 2 : section.right - 2, center + (side == 0 ? -2 : 2));
        if ((data.chestsMoved & bit) != 0) return next;
        if ((data.chestsInstalled & bit) != 0) {
            BlockPos old = at(data, side == 0 ? -5 : 4, section.start + (data.layout.expanded() ? 13 : 12));
            if (!world.isBlockLoaded(old) || !world.isBlockLoaded(next) || !world.isAirBlock(next)
                    || world.getBlockState(next.up()).isNormalCube() || !ServantAi.safeGround(world, next)) return old;
            if (!(world.getTileEntity(old) instanceof TileEntityChest) || data.playerBlocks.contains(old.toLong())) return old;
            TileEntityChest source = (TileEntityChest) world.getTileEntity(old);
            EnumFacing face = side == 0 ? data.forward.rotateY() : data.forward.rotateYCCW();
            IBlockState state = Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, face);
            if (!world.setBlockState(next, state, 3)) return old;
            if (!(world.getTileEntity(next) instanceof TileEntityChest)) {
                world.setBlockToAir(next);
                return old;
            }
            TileEntityChest destination = (TileEntityChest) world.getTileEntity(next);
            NBTTagCompound contents = source.writeToNBT(new NBTTagCompound());
            contents.setInteger("x", next.getX());
            contents.setInteger("y", next.getY());
            contents.setInteger("z", next.getZ());
            destination.readFromNBT(contents);
            destination.markDirty();
            source.clear();
            world.setBlockToAir(old);
        }
        data.chestsMoved |= bit;
        data.markDirty();
        return next;
    }

    private static List<ItemStack> improvedSupplies(int room, int chest, Random random) {
        List<ItemStack> loot = new ArrayList<>(2);
        switch (room) {
            case 0:
                loot.add(new ItemStack(Blocks.TORCH, 8 + random.nextInt(9)));
                loot.add(new ItemStack(chest == 0 ? Items.COOKED_PORKCHOP : Items.COOKED_BEEF, 4 + random.nextInt(4)));
                break;
            case 1:
                loot.add(PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION), PotionTypes.HEALING));
                loot.add(new ItemStack(chest == 0 ? Items.IRON_BOOTS : Items.IRON_INGOT, chest == 0 ? 1 : 3 + random.nextInt(4)));
                break;
            case 2:
                loot.add(new ItemStack(chest == 0 ? Items.BOW : Items.GOLDEN_APPLE));
                loot.add(new ItemStack(chest == 0 ? Items.ARROW : Items.EXPERIENCE_BOTTLE, 7 + random.nextInt(6)));
                break;
            default:
                loot.add(PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),
                        chest == 0 ? PotionTypes.STRONG_HEALING : PotionTypes.LONG_STRENGTH));
                loot.add(chest == 0
                        ? new ItemStack(Items.GOLDEN_APPLE, 2)
                        : new ItemStack(random.nextBoolean() ? Items.DIAMOND : Items.IRON_CHESTPLATE));
                break;
        }
        return loot;
    }

    private static List<ItemStack> supplies(int room, Random random) {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(Items.ARROW, 4 + 2 * room + random.nextInt(7)));
        switch (room) {
            case 0:
                loot.add(new ItemStack(random.nextBoolean() ? Items.COOKED_BEEF : Items.COOKED_CHICKEN, 2 + random.nextInt(4)));
                loot.add(new ItemStack(Items.COAL, 3 + random.nextInt(4)));
                break;
            case 1:
                loot.add(new ItemStack(random.nextBoolean() ? Items.BOW : Items.IRON_HELMET));
                loot.add(new ItemStack(Items.IRON_INGOT, 2 + random.nextInt(4)));
                break;
            case 2:
                loot.add(new ItemStack(Items.GOLDEN_CARROT, 2 + random.nextInt(3)));
                loot.add(PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),
                        random.nextBoolean() ? PotionTypes.HEALING : PotionTypes.REGENERATION));
                loot.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 2 + random.nextInt(4)));
                break;
            default:
                loot.add(PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),
                        random.nextBoolean() ? PotionTypes.STRENGTH : PotionTypes.STRONG_HEALING));
                loot.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 4 + random.nextInt(5)));
                loot.add(random.nextInt(5) == 0 ? new ItemStack(Items.DIAMOND) : new ItemStack(Items.GOLD_INGOT, 2 + random.nextInt(4)));
                break;
        }
        return loot;
    }

    private static void ambience(WorldServer world, LairEntranceData data, SpiderLairLayout.Section section, int room, long now) {
        if ((now / 20 + 2 * room) % (room == 4 ? 12 : 8) != 0) return;
        AxisAlignedBB bounds = section.bounds(data);
        List<EntityPlayer> listeners = world.getEntitiesWithinAABB(EntityPlayer.class, bounds,
                player -> player.isEntityAlive() && !player.isSpectator());
        if (listeners.isEmpty()) return;
        EntityPlayer listener = listeners.get(world.rand.nextInt(listeners.size()));
        EnumFacing side = data.forward.rotateY();
        if (world.rand.nextBoolean()) side = side.getOpposite();
        BlockPos source = new BlockPos(listener.posX, listener.posY, listener.posZ).offset(side, 4 + world.rand.nextInt(4));
        int x = MathHelper.clamp(source.getX(), (int) bounds.minX + 1, (int) bounds.maxX - 2);
        int z = MathHelper.clamp(source.getZ(), (int) bounds.minZ + 1, (int) bounds.maxZ - 2);
        BlockPos point = new BlockPos(x, data.entrance.getY() + (room == 1 || room == 3 ? 0 : 2), z);
        float volume = room == 4 ? .78F : room == 3 ? .69F : .59F;
        world.playSound(null, point, LairSoundscape.roomSound(room), SoundCategory.AMBIENT,
                volume, .93F + world.rand.nextFloat() * .16F);
        world.spawnParticle(room == 1 ? EnumParticleTypes.REDSTONE : room >= 3 ? EnumParticleTypes.SPELL_WITCH
                        : EnumParticleTypes.SMOKE_NORMAL, point.getX() + .5, point.getY(), point.getZ() + .5,
                8, .65, .55, .65, .015);
    }

    private static void resetExpedition(WorldServer world, LairEntranceData data) {
        for (Set<UUID> wave : data.occupants) {
            for (UUID id : wave) {
                Entity mob = world.getEntityFromUuid(id);
                if (mob != null) mob.setDead();
            }
            wave.clear();
        }
        data.wavesStarted = 0; data.ceilingWave = 0; data.stitchWave = 0; data.stitch.reset();
        data.cocoonRoom.reset();
        if (data.queenDefeated) {
            data.queenDefeated = false;
            data.queen = null;
        }
        data.leftAt = -1;
        data.markDirty();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        Entity mob = event.getEntity();
        int room = mob.getEntityData().getInteger(ROOM);
        if (room < 1 || room > 4 || !(mob.world instanceof WorldServer)) return;
        LairEntranceData data = LairEntranceData.get((WorldServer) mob.world);
        removeOccupant(mob, data, room);
    }

    private static void removeOccupant(Entity mob, LairEntranceData data, int room) {
        Set<UUID> occupants = occupants(data, room);
        if (occupants.remove(mob.getUniqueID())) {
            data.markDirty();
            if (room == 1 && occupants.isEmpty()) {
                if (data.ceilingWave < 1 || data.ceilingWave > 3 || !(mob instanceof EntityCeilingSpider)) return;
                if (++data.ceilingWave != 4) return;
            }
            if (room == 2 && occupants.isEmpty()) {
                data.stitch.cleared(data);
                if (data.stitchWave != 4) return;
            }
            if (occupants.isEmpty() && data.entrance != null && room <= data.layout.rooms.length) {
                BlockPos gate = at(data, 0, data.layout.gates[room - 1]);
                mob.world.playSound(null, gate, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS, .85F, .72F);
                mob.world.playSound(null, gate, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1.15F, .9F);
                for (EntityPlayer player : mob.world.getEntitiesWithinAABB(EntityPlayer.class, data.layout.rooms[room - 1].bounds(data))) {
                    player.sendStatusMessage(new TextComponentTranslation("necrocraft.lair.wave.cleared", room), true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent event) {
        Entity mob = event.getEntity();
        int room = mob.getEntityData().getInteger(ROOM);
        if (room < 1 || room > 4 || !(event.getWorld() instanceof WorldServer)) return;
        LairEntranceData data = LairEntranceData.get((WorldServer) event.getWorld());
        if (room == 1 && data.ceilingWave != 0 && !(mob instanceof EntityCeilingSpider)
                || !occupants(data, room).contains(mob.getUniqueID())) {
            mob.setDead();
            event.setCanceled(true);
        } else if (mob instanceof EntitySpider) {
            EntitySpider spider = (EntitySpider) mob;
            for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.targetTasks.taskEntries)) {
                spider.targetTasks.removeTask(task.action);
            }
            for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.tasks.taskEntries)) {
                if (task.action instanceof EntityAIAttackMelee) spider.tasks.removeTask(task.action);
            }
            spider.tasks.addTask(4, new EntityAIAttackMelee(spider, 1, true));
        }
    }

    @Nullable
    static java.util.function.Predicate<net.minecraft.entity.EntityLivingBase> retaliationRoom(net.minecraft.entity.EntityLiving mob) {
        if (!(mob.world instanceof WorldServer) || Servants.ownerOf(mob) != null) return null;
        LairEntranceData data = LairEntranceData.get((WorldServer) mob.world);
        int room = mob.getEntityData().getInteger(ROOM);
        if (data.entrance == null || room < 1 || room > data.layout.rooms.length
                || !occupants(data, room).contains(mob.getUniqueID())) return null;
        AxisAlignedBB bounds = data.layout.rooms[room - 1].bounds(data);
        return bounds.contains(mob.getPositionVector())
                ? target -> target.world == mob.world && bounds.contains(target.getPositionVector()) : null;
    }

    @SubscribeEvent
    public static void onSpiderTick(LivingUpdateEvent event) {
        Entity mob = event.getEntity();
        int room = mob.getEntityData().getInteger(ROOM);
        if (room < 1 || room > 4 || mob.ticksExisted % 10 != 0 || !(mob.world instanceof WorldServer) || !(mob instanceof EntitySpider)) return;
        LairEntranceData data = LairEntranceData.get((WorldServer) mob.world);
        if (!occupants(data, room).contains(mob.getUniqueID()) || data.entrance == null || room > data.layout.rooms.length) {
            mob.setDead();
            return;
        }
        AxisAlignedBB area = data.layout.rooms[room - 1].bounds(data);
        EntityPlayer target = mob.world.getEntitiesWithinAABB(EntityPlayer.class, area,
                p -> p.isEntityAlive() && !p.isCreative() && !p.isSpectator())
                .stream().min(Comparator.comparingDouble(mob::getDistanceSq)).orElse(null);
        ((EntitySpider) mob).setAttackTarget(DungeonRetaliation.prefer((EntitySpider) mob, target,
                candidate -> candidate.world == mob.world && area.contains(candidate.getPositionVector())));
    }

    @SubscribeEvent
    public static void poisonBite(LivingDamageEvent event) {
        Entity spider = event.getSource().getTrueSource();
        if (spider instanceof EntityCaveSpider && !spider.world.isRemote && spider.getEntityData().getInteger(ROOM) >= 2
                && event.getAmount() > 0 && spider.world.getDifficulty() == EnumDifficulty.EASY) {
            event.getEntityLiving().addPotionEffect(new PotionEffect(MobEffects.POISON, 100));
        }
    }

    private static Set<UUID> occupants(LairEntranceData data, int room) {
        return data.occupants.get(room - 1);
    }

    private static BlockPos at(LairEntranceData data, int x, int depth) {
        return SpiderLairLayout.at(data, x, 0, depth);
    }
}
