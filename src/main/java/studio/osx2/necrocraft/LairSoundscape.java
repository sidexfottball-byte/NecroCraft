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
        OUTSIDE, HOLLOW, MATRIARCH, PERCUSSION, VEIL, MOSS, VENOM, NEST, GUARD, ARENA;

        public boolean fighting() { return this == MATRIARCH || this == PERCUSSION || this == VEIL; }

        public SoundEvent music() {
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

    private static final Scene[] ROOM_SCENES = {Scene.MOSS, Scene.VENOM, Scene.NEST, Scene.GUARD};
    private static final SoundEvent[] ROOM_SOUNDS = {DRIP, ACID_BUBBLES, SILK_RUSTLE, GUARD_STEPS, ARENA_ECHO};
    private static final Map<EntityPlayerMP, Scene> LAST_SCENE = new WeakHashMap<>();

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
    }

    @SubscribeEvent
    public static void update(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)
                || event.player.ticksExisted % 8 != 0) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        WorldServer world = player.getServerWorld();
        LairEntranceData data = LairEntranceData.get(world);
        Scene scene = sceneAt(world, data, player);
        if (LAST_SCENE.put(player, scene) != scene || (scene != Scene.OUTSIDE && player.ticksExisted % 80 == 0)) {
            BestiaryProgressNetwork.sendLairScene(player, scene);
        }
    }

    private static Scene sceneAt(WorldServer world, LairEntranceData data, EntityPlayerMP player) {
        if (data.entrance == null) return Scene.OUTSIDE;
        if (data.layout.insideArena(data, player)) {
            Entity boss = data.queen == null ? null : world.getEntityFromUuid(data.queen);
            return boss instanceof EntitySpiderQueen && player.isEntityAlive()
                    ? ((EntitySpiderQueen) boss).soundScene(player) : Scene.ARENA;
        }
        for (int i = 0; i < data.layout.rooms.length; i++) {
            if (data.layout.rooms[i].bounds(data).contains(player.getPositionVector())) return ROOM_SCENES[i];
        }
        return inside(data, player) ? Scene.HOLLOW : Scene.OUTSIDE;
    }
}
