package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class LairSoundscape {
    public enum Scene {
        OUTSIDE, HOLLOW, MATRIARCH, PERCUSSION, VEIL, MOSS, VENOM, NEST, GUARD, ARENA,
        // Existing ordinals are on the wire. Append only, keeping calm/combat pairs adjacent.
        ABYSS_FOYER(0, false), ABYSS_FOYER_FIGHT(0, true),
        ABYSS_MIRROR(1, false), ABYSS_MIRROR_FIGHT(1, true),
        ABYSS_LAMPS(2, false), ABYSS_LAMPS_FIGHT(2, true),
        ABYSS_BOULDERS(3, false), ABYSS_BOULDERS_FIGHT(3, true),
        ABYSS_GENERATORS(4, false), ABYSS_GENERATORS_FIGHT(4, true),
        ABYSS_APPROACH(5, false), ABYSS_APPROACH_FIGHT(5, true),
        ABYSS_QUEEN(6, false), ABYSS_QUEEN_FIGHT(6, true),
        CRIMSON_CEILING(7, false), CRIMSON_CEILING_FIGHT(7, true),
        CRIMSON_STITCH(8, false), CRIMSON_STITCH_FIGHT(8, true),
        CRIMSON_COCOONS(9, false), // sound effects only, even after an alarm
        CRIMSON_EXECUTIONER(10, false), CRIMSON_EXECUTIONER_FIGHT(10, true),
        CRIMSON_APPROACH(11, false), CRIMSON_APPROACH_FIGHT(11, true),
        CRIMSON_QUEEN(12, false), CRIMSON_QUEEN_FIGHT(12, true),
        GREEN_ENTRY(13, false), GREEN_ENTRY_FIGHT(13, true),
        GREEN_PUMP(14, false), GREEN_PUMP_FIGHT(14, true),
        GREEN_GALLERY(15, false), GREEN_GALLERY_FIGHT(15, true),
        GREEN_OSSUARY(16, false), GREEN_OSSUARY_FIGHT(16, true),
        GREEN_OVERFLOW(17, false), GREEN_OVERFLOW_FIGHT(17, true),
        GREEN_RESPITE(18, false), GREEN_RESPITE_FIGHT(18, true),
        GREEN_ARENA(19, false), GREEN_QUEEN_FIGHT(19, true);

        private final int zone;
        private final boolean battle;
        Scene() { this(-1, false); }
        Scene(int zone, boolean battle) { this.zone = zone; this.battle = battle; }

        public boolean adaptive() { return zone >= 0; }
        public boolean abyss() { return adaptive() && zone < ABYSS_KEYS.length; }
        private SoundEvent layer(int index) {
            if (!adaptive()) return null;
            if (abyss()) return ABYSS_SOUNDS[zone][index];
            int i = zone - ABYSS_KEYS.length;
            if (i < CRIMSON_KEYS.length) return CRIMSON_SOUNDS[i][index];
            if (this == GREEN_QUEEN_FIGHT && index >= 2) return GREEN_FINALE[index - 2];
            return GREEN_SOUNDS[i - CRIMSON_KEYS.length][index];
        }
        public SoundEvent ambience() { return layer(2); }
        public SoundEvent cue() { return layer(3); }


        public boolean fighting() { return battle || this == MATRIARCH || this == PERCUSSION || this == VEIL; }

        public SoundEvent music() {
            if (adaptive()) return layer(battle ? 1 : 0);
            switch (this) {
                case HOLLOW: return LairSoundscape.HOLLOW;
                case MATRIARCH:
                case PERCUSSION:
                case VEIL: return LairSoundscape.MATRIARCH;
                case MOSS: return LairSoundscape.MOSS;
                case VENOM: return LairSoundscape.VENOM;
                case NEST: return LairSoundscape.NEST;
                case GUARD: return LairSoundscape.GUARD;
                case ARENA: return LairSoundscape.ARENA;
                default: return null;
            }
        }
    }

    public static final SoundEvent HOLLOW = sound("hollow");
    public static final SoundEvent MATRIARCH = sound("matriarch");
    public static final SoundEvent DRUMS = sound("matriarch_drums");
    public static final SoundEvent PORTAL_PULSE = sound("portal_pulse");
    public static final SoundEvent DRIP = sound("drip");
    public static final SoundEvent MOSS = sound("moss");
    public static final SoundEvent VENOM = sound("venom");
    public static final SoundEvent NEST = sound("nest");
    public static final SoundEvent GUARD = sound("guard");
    public static final SoundEvent ARENA = sound("arena");
    public static final SoundEvent ACID_BUBBLES = sound("acid_bubbles");
    public static final SoundEvent SILK_RUSTLE = sound("silk_rustle");
    public static final SoundEvent GUARD_STEPS = sound("guard_steps");
    public static final SoundEvent ARENA_ECHO = sound("arena_echo");
    public static final SoundEvent QUEEN_ROAR = sound("queen_roar");
    public static final SoundEvent GATE_OPEN = sound("gate_open");
    public static final SoundEvent GATE_CLOSE = sound("gate_close");

    private static final String[] ABYSS_KEYS = {"foyer", "mirror", "lamps", "boulders", "generators", "approach", "queen"};
    private static final SoundEvent[][] ABYSS_SOUNDS = new SoundEvent[ABYSS_KEYS.length][4];
    private static final String[] CRIMSON_KEYS = {"ceiling", "stitch", "cocoons", "executioner", "approach", "queen"};
    private static final SoundEvent[][] CRIMSON_SOUNDS = new SoundEvent[CRIMSON_KEYS.length][4];
    private static final String[] GREEN_KEYS = {"entry", "pump", "gallery", "ossuary", "overflow", "respite", "arena"};
    private static final SoundEvent[][] GREEN_SOUNDS = new SoundEvent[GREEN_KEYS.length][4];
    private static final SoundEvent[] GREEN_FINALE = {sound("green_fight_ambience"), sound("green_fight_cue")};
    private static final Scene[] SCENES = Scene.values();
    static {
        for (int i = 0; i < ABYSS_KEYS.length; i++) {
            String id = "abyss_" + ABYSS_KEYS[i] + "_";
            ABYSS_SOUNDS[i] = new SoundEvent[]{sound(id + "calm"), sound(id + "fight"), sound(id + "ambience"), sound(id + "cue")};
        }
        for (int i = 0; i < CRIMSON_KEYS.length; i++) {
            String id = "crimson_" + CRIMSON_KEYS[i] + "_";
            if (i != 2) {
                CRIMSON_SOUNDS[i][0] = sound(id + "calm");
                CRIMSON_SOUNDS[i][1] = sound(id + "fight");
            }
            CRIMSON_SOUNDS[i][2] = sound(id + "ambience");
            CRIMSON_SOUNDS[i][3] = sound(id + "cue");
        }
        for (int i = 0; i < GREEN_KEYS.length; i++) {
            String id = "green_" + GREEN_KEYS[i];
            SoundEvent calm = sound(id);
            SoundEvent combat = i == 6 ? sound("green_fight") : i == 5 ? null : sound(id + "_fight");
            GREEN_SOUNDS[i] = new SoundEvent[]{calm, combat == null ? calm : combat, sound(id + "_ambience"), sound(id + "_cue")};
        }
    }

    static Scene abyssScene(int zone, boolean battle) {
        return SCENES[Scene.ABYSS_FOYER.ordinal() + 2 * zone + (battle ? 1 : 0)];
    }

    static Scene greenScene(int zone, boolean battle) {
        return SCENES[Scene.GREEN_ENTRY.ordinal() + 2 * zone + (zone != 5 && battle ? 1 : 0)];
    }

    private static final Scene[] ROOM_SCENES = {Scene.MOSS, Scene.VENOM, Scene.NEST, Scene.GUARD};
    private static final SoundEvent[] ROOM_SOUNDS = {DRIP, ACID_BUBBLES, SILK_RUSTLE, GUARD_STEPS, ARENA_ECHO};
    private static final Map<EntityPlayerMP, Scene> LAST_SCENE = new WeakHashMap<>();

    private static final Map<EntityPlayerMP, Transition> TRANSITIONS = new WeakHashMap<>();

    // Each listener crosses doors separately. Suppress doorway jitter, and bridge the
    // one-second breaks between waves without ever starting combat speculatively.
    private static final class Transition {
        private Scene candidate;
        private int since;
        Scene filter(Scene last, Scene next, int tick) {
            if (candidate != next) {
                candidate = next;
                since = tick;
            }
            if (last == null || !last.adaptive() || !next.adaptive() || last == next) return next;
            if (last.zone != next.zone) return tick - since >= 8 ? next : last;
            return next.fighting() || tick - since >= 32 ? next : last;
        }
    }

    private LairSoundscape() {}

    private static SoundEvent sound(String name) {
        ResourceLocation id = new ResourceLocation(NecroCraft.ID, "lair." + name);
        return new SoundEvent(id).setRegistryName(id);
    }

    static boolean inside(LairEntranceData data, Entity entity) {
        return data.entrance != null && data.layout.sections.stream()
                .anyMatch(section -> section.bounds(data).contains(entity.getPositionVector()));
    }

    static SoundEvent roomSound(int room) { return ROOM_SOUNDS[room]; }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(HOLLOW, MATRIARCH, DRUMS, PORTAL_PULSE, DRIP,
                MOSS, VENOM, NEST, GUARD, ARENA, ACID_BUBBLES, SILK_RUSTLE, GUARD_STEPS, ARENA_ECHO, QUEEN_ROAR,
                GATE_OPEN, GATE_CLOSE);
        for (SoundEvent[] room : ABYSS_SOUNDS) event.getRegistry().registerAll(room);
        for (SoundEvent[] room : CRIMSON_SOUNDS)
            for (SoundEvent track : room) if (track != null) event.getRegistry().register(track);
        for (SoundEvent[] room : GREEN_SOUNDS)
            for (int i = 0; i < room.length; i++) if (i != 1 || room[1] != room[0]) event.getRegistry().register(room[i]);
        event.getRegistry().registerAll(GREEN_FINALE);
    }

    @SubscribeEvent
    public static void update(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)
                || event.player.ticksExisted % 8 != 0) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        WorldServer world = player.getServerWorld();
        LairEntranceData data = LairEntranceData.get(world);
        Scene scene = sceneAt(world, data, player);
        if (scene.adaptive()) {
            scene = TRANSITIONS.computeIfAbsent(player, p -> new Transition()).filter(LAST_SCENE.get(player), scene, player.ticksExisted);
        } else TRANSITIONS.remove(player);
        if (LAST_SCENE.put(player, scene) != scene || (scene != Scene.OUTSIDE && player.ticksExisted % 80 == 0)) {
            BestiaryProgressNetwork.sendLairScene(player, scene);
        }
    }

    private static Scene sceneAt(WorldServer world, LairEntranceData data, EntityPlayerMP player) {
        if (player.isEntityAlive()) {
            for (QueenDungeons.Site site : QueenDungeons.sites(world)) {
                if (site.variant == QueenVariant.ABYSS && site.bounds.contains(player.getPositionVector()))
                    return site.abyssMusic(world, player);
                if (site.variant == QueenVariant.PLAGUE && site.bounds.contains(player.getPositionVector()))
                    return site.greenMusic(world, player);
            }
        }
        if (data.entrance == null || !player.isEntityAlive() || !inside(data, player)) return Scene.OUTSIDE;
        SpiderLairLayout layout = data.layout;
        if (layout.insideArena(data, player)) {
            Entity boss = data.queenDefeated || data.queen == null ? null : world.getEntityFromUuid(data.queen);
            if (boss instanceof EntitySpiderQueen && layout.insideArena(data, boss)) {
                EntitySpiderQueen queen = (EntitySpiderQueen) boss;
                if (queen.variant() == QueenVariant.CRIMSON && !queen.isSummonedQueen() && queen.fighting())
                    return Scene.CRIMSON_QUEEN_FIGHT;
            }
            return Scene.CRIMSON_QUEEN;
        }

        // All layouts have two or four rooms. Doors share a block with the
        // adjoining section, so compare to the saved gate plane, not an AABB edge.
        if (layout.rooms.length > 3 && !layout.rooms[3].bounds(data).contains(player.getPositionVector())
                && (layout.rooms[2].bounds(data).contains(player.getPositionVector())
                || layout.passages[2].bounds(data).contains(player.getPositionVector()))) {
            double depth = (player.posX - data.entrance.getX() - .5) * data.forward.getDirectionVec().getX()
                         + (player.posZ - data.entrance.getZ() - .5) * data.forward.getDirectionVec().getZ();
            Scene last = LAST_SCENE.get(player);
            double margin = last == Scene.CRIMSON_EXECUTIONER || last == Scene.CRIMSON_EXECUTIONER_FIGHT ? -.5 : .5;
            return depth <= layout.gates[2] + margin ? Scene.CRIMSON_COCOONS : Scene.CRIMSON_EXECUTIONER;
        }
        for (int i = 0; i < layout.rooms.length; i++) {
            if (layout.rooms[i].bounds(data).contains(player.getPositionVector())) {
                boolean battle = crimsonWave(world, data, i);
                if (i == 0) return battle ? Scene.CRIMSON_CEILING_FIGHT : Scene.CRIMSON_CEILING;
                if (i == 1) return battle ? Scene.CRIMSON_STITCH_FIGHT : Scene.CRIMSON_STITCH;
                return battle ? Scene.CRIMSON_EXECUTIONER_FIGHT : Scene.CRIMSON_EXECUTIONER;
            }
        }
        if (layout.passages[0].bounds(data).contains(player.getPositionVector())) return Scene.CRIMSON_CEILING;
        if (layout.rooms.length > 2 && layout.passages[1].bounds(data).contains(player.getPositionVector()))
            return Scene.CRIMSON_STITCH;
        net.minecraft.util.math.AxisAlignedBB hall = layout.passages[layout.passages.length - 1].bounds(data);
        if (!player.isCreative() && !player.isSpectator()) {
            for (net.minecraft.entity.EntityLiving enemy : world.getEntitiesWithinAABB(net.minecraft.entity.EntityLiving.class,
                    player.getEntityBoundingBox().grow(10, 5, 10))) {
                if (enemy.isEntityAlive() && enemy.getAttackTarget() == player && Servants.ownerOf(enemy) == null
                        && hall.contains(enemy.getPositionVector()) && !layout.insideArena(data, enemy)
                        && !layout.rooms[layout.rooms.length - 1].bounds(data).contains(enemy.getPositionVector())
                        && enemy.canEntityBeSeen(player)) return Scene.CRIMSON_APPROACH_FIGHT;
            }
        }
        return Scene.CRIMSON_APPROACH;
    }

    private static boolean crimsonWave(WorldServer world, LairEntranceData data, int room) {
        if ((data.wavesStarted & (1 << room)) == 0 || (room == 0 && data.ceilingWave == 4)
                || (room == 1 && data.stitchWave == 4)) return false;
        for (java.util.UUID id : data.occupants.get(room)) {
            Entity mob = world.getEntityFromUuid(id);
            if (mob == null || !mob.isEntityAlive() || Servants.ownerOf(mob) != null
                    || !data.layout.rooms[room].bounds(data).contains(mob.getPositionVector())) continue;
            if ((room == 0 && mob instanceof EntityCeilingSpider)
                    || (room == 1 && mob instanceof EntityCrimsonStitcher)
                    || (room == 3 && mob instanceof EntityCrimsonExecutioner)) return true;
        }
        return false;
    }
}
