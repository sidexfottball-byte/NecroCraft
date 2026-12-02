package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.client.settings.KeyBinding;

import net.minecraft.init.SoundEvents;
import net.minecraft.init.Items;
import net.minecraft.network.INetHandler;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import studio.osx2.necrocraft.SpiderGateTile;
import studio.osx2.necrocraft.EntityLairPortal;
import studio.osx2.necrocraft.EntitySpiderQueen;
import studio.osx2.necrocraft.PlayerUpgrade;
import studio.osx2.necrocraft.QueenMarker;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.BestiaryProgress;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.EntityDecoyEgg;
import studio.osx2.necrocraft.EntityCowPhantom;
import studio.osx2.necrocraft.EntityZombieEffect;
import studio.osx2.necrocraft.EntityPigRollVisual;
import studio.osx2.necrocraft.EntityMushroomCap;
import studio.osx2.necrocraft.EntityCreeperMineVisual;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.ParachuteSkill;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SoulProgress;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class BestiaryClient {
    @SubscribeEvent
    public static void prewarmSpiderModels(net.minecraftforge.client.event.TextureStitchEvent.Pre event) {
        ScorpionSpiderRenderer.warmMesh();
        ShieldbearerSpiderRenderer.warmMesh();
        BoulderSpiderRenderer.warmMesh();
        HookSpiderRenderer.warmMesh();
        HammerSpiderRenderer.warmMesh();
        DrillSpiderRenderer.warmMesh();
        HookSpiderShotRenderer.warmMesh();
        AcidSpiderRenderer.warmMesh();
        ParasiteSpiderRenderer.warmMesh();
        CrystalSpiderRenderer.warmMesh();
        IncubatorRenderers.warmMesh();
    }
    private static final KeyBinding OPEN = generalKey("bestiary", Keyboard.KEY_B);

    private static final KeyBinding DECOY_EGG = mobKey(ServantType.CHICKEN, "decoy_egg", Keyboard.KEY_G);
    private static final KeyBinding EAT_GOLDEN_EGG = mobKey(ServantType.CHICKEN, "golden_egg", Keyboard.KEY_NONE);
    private static final KeyBinding ROPE_ARROW = mobKey(ServantType.SKELETON, "rope_arrow", Keyboard.KEY_H);
    private static final KeyBinding ZOMBIE_DOOR = mobKey(ServantType.ZOMBIE, "zombie_door", Keyboard.KEY_J);
    private static final KeyBinding ZOMBIE_CORPSE = mobKey(ServantType.ZOMBIE, "zombie_corpse", Keyboard.KEY_K);
    private static final KeyBinding ZOMBIE_CEMETERY = mobKey(ServantType.ZOMBIE, "zombie_cemetery", Keyboard.KEY_U);
    private static final KeyBinding[] SPIDER_COMMANDS = {
            mobKey(ServantType.SPIDER, "spider_climb", Keyboard.KEY_NONE),
            mobKey(ServantType.SPIDER, "spider_tripwire", Keyboard.KEY_V),
            mobKey(ServantType.SPIDER, "spider_harpoon", Keyboard.KEY_N),
            mobKey(ServantType.SPIDER, "spider_cocoon", Keyboard.KEY_M),
            mobKey(ServantType.SPIDER, "spider_dome", Keyboard.KEY_P)
    };
    private static final KeyBinding[] PARROT_COMMANDS = {
            mobKey(ServantType.PARROT, "parrot_mimic", Keyboard.KEY_NONE),
            mobKey(ServantType.PARROT, "parrot_scout", Keyboard.KEY_NONE),
            mobKey(ServantType.PARROT, "parrot_thief", Keyboard.KEY_NONE),
            mobKey(ServantType.PARROT, "parrot_echo", Keyboard.KEY_NONE),
            mobKey(ServantType.PARROT, "parrot_repeat", Keyboard.KEY_NONE)
    };
    private static final KeyBinding[] CAVE_COMMANDS = {
            mobKey(ServantType.CAVE_SPIDER, "cave_fetch", Keyboard.KEY_NONE),
            null,
            mobKey(ServantType.CAVE_SPIDER, "cave_antidote", Keyboard.KEY_NONE),
            mobKey(ServantType.CAVE_SPIDER, "cave_paralysis", Keyboard.KEY_NONE),
            null
    };
    private static final KeyBinding[] COW_COMMANDS = {
            mobKey(ServantType.COW, "cow_graze", Keyboard.KEY_Z),
            mobKey(ServantType.COW, "cow_bell", Keyboard.KEY_SEMICOLON),
            mobKey(ServantType.COW, "cow_milk", Keyboard.KEY_APOSTROPHE),
            mobKey(ServantType.COW, "cow_wall", Keyboard.KEY_Y),
            mobKey(ServantType.COW, "cow_herd", Keyboard.KEY_I)
    };
    private static final KeyBinding SHEEP_COLOR = mobKey(ServantType.SHEEP, "sheep_color", Keyboard.KEY_O);
    private static final KeyBinding SHEEP_COCOON = mobKey(ServantType.SHEEP, "sheep_cocoon", Keyboard.KEY_COMMA);
    private static final KeyBinding SHEEP_CLOUD = mobKey(ServantType.SHEEP, "sheep_cloud", Keyboard.KEY_PERIOD);
    private static final KeyBinding PIG_TREASURE = mobKey(ServantType.PIG, "pig_treasure", Keyboard.KEY_LBRACKET);
    private static final KeyBinding PIG_MUD = mobKey(ServantType.PIG, "pig_mud", Keyboard.KEY_RBRACKET);
    private static final KeyBinding PIG_ROLL = mobKey(ServantType.PIG, "pig_roll", Keyboard.KEY_NONE);
    private static final KeyBinding PIG_BANK = mobKey(ServantType.PIG, "pig_bank", Keyboard.KEY_BACKSLASH);
    private static final KeyBinding[] MOOSHROOM_COMMANDS = {
            mobKey(ServantType.MOOSHROOM, "mooshroom_stew", Keyboard.KEY_NUMPAD1),
            mobKey(ServantType.MOOSHROOM, "mooshroom_trampoline", Keyboard.KEY_NUMPAD2),
            mobKey(ServantType.MOOSHROOM, "mooshroom_hallucination", Keyboard.KEY_NUMPAD3),
            mobKey(ServantType.MOOSHROOM, "mooshroom_network", Keyboard.KEY_NUMPAD4),
            mobKey(ServantType.MOOSHROOM, "mooshroom_ring", Keyboard.KEY_NUMPAD5)
    };
    private static final KeyBinding[] CREEPER_COMMANDS = {
            mobKey(ServantType.CREEPER, "creeper_hiss", Keyboard.KEY_NUMPAD6),
            mobKey(ServantType.CREEPER, "creeper_firework", Keyboard.KEY_NUMPAD7),
            mobKey(ServantType.CREEPER, "creeper_jump", Keyboard.KEY_F6),
            mobKey(ServantType.CREEPER, "creeper_mine", Keyboard.KEY_NUMPAD9),
            mobKey(ServantType.CREEPER, "creeper_implosion", Keyboard.KEY_NUMPAD0)
    };
    private static EntityPlayerSP syncedPlayer;
    private static INetHandler ritualUnlockConnection;
    private static final RitualUnlocks RITUAL_UNLOCKS = new RitualUnlocks();

    private static int mana = -1;
    static final ManaGauge MANA_GAUGE = new ManaGauge();
    private static int maxMana = BestiaryProgress.maxManaAtLevel(1);
    private static final Set<ResourceLocation> PENDING_REVEALS = new HashSet<>();
    private static EntityPlayerSP glidingPlayer;
    private static World glideWorld;
    private static long glideUntil;
    private static double glideSpeed;

    private BestiaryClient() {}

    private static KeyBinding generalKey(String action, int keyCode) {
        return new KeyBinding("key.necrocraft." + action, keyCode, "key.categories.necrocraft");
    }

    private static KeyBinding mobKey(ServantType type, String action, int keyCode) {
        return new KeyBinding("key.necrocraft." + action, keyCode, "key.categories.necrocraft." + type.id.getResourcePath());
    }

    public static void registerEntityRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(net.minecraft.entity.monster.EntitySpider.class, FluidSpiderRenderers.Normal::new);
        RenderingRegistry.registerEntityRenderingHandler(net.minecraft.entity.monster.EntityCaveSpider.class, FluidSpiderRenderers.Cave::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityLairPortal.class, LairPortalRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityNecromancer.class, NecromancerRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntitySpiderQueen.class, SpiderQueenRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityIncubator.class,IncubatorRenderers.Adult::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityIncubatorCocoon.class,IncubatorRenderers.Cocoon::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityIncubatorSpider.class,IncubatorRenderers.Brood::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityCrystalSpider.class,CrystalSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityAcidSpider.class,AcidSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityParasiteSpider.class,ParasiteSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityScorpionSpider.class,ScorpionSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityBoulderSpider.class, BoulderSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityHammerSpider.class, HammerSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityShieldbearerSpider.class,ShieldbearerSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityHookSpider.class,HookSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.HookSpiderShot.class,HookSpiderShotRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityDrillSpider.class,DrillSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.StoneQueenObject.class, StoneQueenObjectRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.OverflowPendulum.class,OverflowPendulumRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(QueenMarker.class, QueenMarkerRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.QueenAcidShot.class, QueenAcidRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.SpiderAttackVisual.class, SpiderAttackRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.QueenWebShot.class,
                manager -> new RenderSnowball<>(manager, net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.WEB),
                        Minecraft.getMinecraft().getRenderItem()));
        ClientRegistry.bindTileEntitySpecialRenderer(SpiderGateTile.class, new SpiderGateRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.PumpValveTile.class, new PumpValveRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.LairDecor.Remains.class, new SkeletonRemainsRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.AbyssBoulderRoom.Eyes.class, new BoulderSpiderRenderer.RockEyes());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.AbyssPuzzleFixtures.Beam.class,new AbyssBeamRenderer());
        RenderingRegistry.registerEntityRenderingHandler(EntityDecoyEgg.class,
                manager -> new RenderSnowball<>(manager, Items.EGG, Minecraft.getMinecraft().getRenderItem()));
        RenderingRegistry.registerEntityRenderingHandler(EntityZombieEffect.class, ZombieEffectRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityCowPhantom.class, CowPhantomRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityShadowDouble.class, ShadowDoubleRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityMirrorTrial.class, MirrorTrialRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityEchoVault.class, EchoVaultRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityPigRollVisual.class, PigRollRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityMushroomCap.class, MushroomCapRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityCreeperMineVisual.class, CreeperMineRenderer::new);
    }

    public static void registerKey() {
        ClientRegistry.registerKeyBinding(SquadClient.KEY);
        ClientRegistry.registerKeyBinding(RitualWheel.KEY);
        ClientRegistry.registerKeyBinding(OPEN);
        ClientRegistry.registerKeyBinding(SummonWheel.KEY);
        ClientRegistry.registerKeyBinding(DECOY_EGG);
        ClientRegistry.registerKeyBinding(EAT_GOLDEN_EGG);
        ClientRegistry.registerKeyBinding(ROPE_ARROW);
        ClientRegistry.registerKeyBinding(ZOMBIE_DOOR);
        ClientRegistry.registerKeyBinding(ZOMBIE_CORPSE);
        ClientRegistry.registerKeyBinding(ZOMBIE_CEMETERY);
        for (KeyBinding command : SPIDER_COMMANDS) ClientRegistry.registerKeyBinding(command);
        for (KeyBinding command : PARROT_COMMANDS) ClientRegistry.registerKeyBinding(command);
        for (KeyBinding command : CAVE_COMMANDS) if (command != null) ClientRegistry.registerKeyBinding(command);
        for (KeyBinding command : COW_COMMANDS) ClientRegistry.registerKeyBinding(command);
        ClientRegistry.registerKeyBinding(SHEEP_COLOR);
        ClientRegistry.registerKeyBinding(SHEEP_COCOON);
        ClientRegistry.registerKeyBinding(SHEEP_CLOUD);
        ClientRegistry.registerKeyBinding(PIG_TREASURE);
        ClientRegistry.registerKeyBinding(PIG_MUD);
        ClientRegistry.registerKeyBinding(PIG_ROLL);
        ClientRegistry.registerKeyBinding(PIG_BANK);
        for (KeyBinding command : MOOSHROOM_COMMANDS) ClientRegistry.registerKeyBinding(command);
        for (KeyBinding command : CREEPER_COMMANDS) ClientRegistry.registerKeyBinding(command);
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.KeyInputEvent event) {
        if (Keyboard.getEventKeyState() && BestiaryKeyConflicts.isNarratorChord(Keyboard.getEventKey())) {
            for (KeyBinding binding : Minecraft.getMinecraft().gameSettings.keyBindings) {
                if (binding.getKeyCode() == Keyboard.KEY_B && BestiaryKeyConflicts.isNecroCraft(binding)) {
                    while (binding.isPressed()) { /* Drain the narrator's key press. */ }
                }
            }
            return;
        }
        handleBindings();
    }

    @SubscribeEvent
    public static void onMouseInput(InputEvent.MouseInputEvent event) {
        handleBindings();
    }

    private static void handleBindings() {
        Minecraft client = Minecraft.getMinecraft();
        if (client.currentScreen != null || client.world == null || client.player == null) {
            return;
        }
        if (ParrotScoutCamera.isViewing()) {
            if (PARROT_COMMANDS[1].isPressed()) BestiaryProgressNetwork.requestParrotSkill(1);
            return;
        }
        if (SquadClient.open()) return;
        RitualWheel.input();
        SummonWheel.input();
        for (int i = 0; i < PARROT_COMMANDS.length; i++) {
            if (PARROT_COMMANDS[i].isPressed()) BestiaryProgressNetwork.requestParrotSkill(i);
        }

        if (DECOY_EGG.isPressed()) {
            BestiaryProgressNetwork.requestDecoyEgg();
        }
        if (EAT_GOLDEN_EGG.isPressed()) {
            BestiaryProgressNetwork.requestEatGoldenEgg();
        }
        if (ROPE_ARROW.isPressed()) {
            BestiaryProgressNetwork.requestRopeArrow();
        }
        if (ZOMBIE_DOOR.isPressed()) {
            BestiaryProgressNetwork.requestZombieSkill(0);
        }
        if (ZOMBIE_CORPSE.isPressed()) {
            BestiaryProgressNetwork.requestZombieSkill(2);
        }
        if (ZOMBIE_CEMETERY.isPressed()) {
            BestiaryProgressNetwork.requestZombieSkill(4);
        }
        for (int i = 0; i < CAVE_COMMANDS.length; i++) {
            if (CAVE_COMMANDS[i] != null && CAVE_COMMANDS[i].isPressed()) BestiaryProgressNetwork.requestCaveSkill(i);
        }
        for (int i = 0; i < SPIDER_COMMANDS.length; i++) {
            if (SPIDER_COMMANDS[i].isPressed()) BestiaryProgressNetwork.requestSpiderSkill(i);
        }
        for (int i = 0; i < COW_COMMANDS.length; i++) {
            if (COW_COMMANDS[i].isPressed()) BestiaryProgressNetwork.requestCowSkill(i);
        }
        if (SHEEP_COLOR.isPressed()) BestiaryProgressNetwork.requestSheepSkill(0);
        if (SHEEP_COCOON.isPressed()) BestiaryProgressNetwork.requestSheepSkill(1);
        if (SHEEP_CLOUD.isPressed()) BestiaryProgressNetwork.requestSheepSkill(4);
        if (PIG_TREASURE.isPressed()) BestiaryProgressNetwork.requestPigSkill(0);
        if (PIG_MUD.isPressed()) BestiaryProgressNetwork.requestPigSkill(1);
        if (PIG_ROLL.isPressed()) BestiaryProgressNetwork.requestPigSkill(2);
        if (PIG_BANK.isPressed()) BestiaryProgressNetwork.requestPigSkill(4);
        for (int i = 0; i < MOOSHROOM_COMMANDS.length; i++) {
            if (MOOSHROOM_COMMANDS[i].isPressed()) BestiaryProgressNetwork.requestMooshroomSkill(i);
        }
        for (int i = 0; i < CREEPER_COMMANDS.length; i++) {
            if (CREEPER_COMMANDS[i].isPressed()) {
                BestiaryProgressNetwork.requestCreeperSkill(i, i == 2 && client.gameSettings.keyBindSneak.isKeyDown());
            }
        }
        if (OPEN.isPressed()) {
            client.displayGuiScreen(new BestiaryScreen());
            BestiaryProgressNetwork.requestProgress();
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (event.phase == TickEvent.Phase.START) {
            applyParachute(client);
            return;
        }
        EntityPlayerSP player = client.world != null && client.getConnection() != null ? client.player : null;
        if (player == null) {
            PENDING_REVEALS.clear();
            if (client.getConnection() == null) ritualUnlockConnection = null;
        }
        if (syncedPlayer != player) {
            syncedPlayer = player;
            RitualWheel.reset();
            SummonWheel.reset();
            mana = -1;
            MANA_GAUGE.reset();
            if (player != null) {
                BestiaryProgressNetwork.requestProgress();
            }
        }
        RitualWheel.tick(client);
        SummonWheel.tick(client);
    }

    public static void receiveGoldenEggState(INetHandler connection, boolean ready) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() == connection && client.currentScreen instanceof BestiaryScreen) {
                ((BestiaryScreen) client.currentScreen).setGoldenEggReady(ready);
            }
        });
    }

    public static void receiveParachute(INetHandler connection, int duration, double speed) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() != connection || client.world == null || client.player == null) {
                return;
            }
            if (duration <= 0) {
                glidingPlayer = null;
                glideWorld = null;
                return;
            }
            glidingPlayer = client.player;
            glideWorld = client.world;
            glideUntil = glideWorld.getTotalWorldTime() + duration;
            glideSpeed = speed;
            applyParachute(client);
        });
    }

    private static void applyParachute(Minecraft client) {
        if (glidingPlayer == null) {
            return;
        }
        if (client.player != glidingPlayer || client.world != glideWorld || glideWorld.getTotalWorldTime() >= glideUntil
                || !ParachuteSkill.canGlide(glidingPlayer)) {
            glidingPlayer = null;
            glideWorld = null;
            return;
        }
        ParachuteSkill.slowFall(glidingPlayer, glideSpeed);
    }

    private static Map<ResourceLocation,SoulProgress> petSouls=java.util.Collections.emptyMap();
    private static INetHandler petConnection;
    static SoulProgress petSoul(ResourceLocation id) {
        return petConnection==Minecraft.getMinecraft().getConnection()?petSouls.getOrDefault(id,SoulProgress.EMPTY):SoulProgress.EMPTY;
    }

    public static void receiveProgress(INetHandler connection, Map<ResourceLocation, Integer> counts,
                                       int currentMana, int active, int playerExperience,
                                       Map<ResourceLocation, SoulProgress> souls, int[] queenTameChances, int[] upgrades,
                                       int ritualMask, int ritualLayout, int trialFlags, int[] ritualCooldowns,
                                       int[] summonSlots,long availableSouls,@Nullable ResourceLocation unlockedSoul) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.world == null || client.getConnection() != connection) {
                return;
            }
            petSouls=souls;
            petConnection=connection;
            mana = currentMana;
            RitualWheel.kills = counts.getOrDefault(studio.osx2.necrocraft.RestorationCircle.CHALLENGE_MOB, 0);
            if (ritualUnlockConnection != connection) {
                ritualUnlockConnection = connection;
                RITUAL_UNLOCKS.reset();
            }
            int newRituals = RITUAL_UNLOCKS.update(ritualMask);
            if (newRituals != 0) {
                for (studio.osx2.necrocraft.PersonalSkill skill : studio.osx2.necrocraft.PersonalSkill.values()) {
                    if ((newRituals & skill.bit()) != 0) client.getToastGui().add(new RitualUnlockToast(skill,connection));
                }
            }
            RitualWheel.mask = ritualMask;
            RitualWheel.layout = ritualLayout;
            RitualWheel.trialFlags = trialFlags;
            RitualWheel.COOLDOWNS.sync(ritualCooldowns);
            SummonWheel.sync(summonSlots,availableSouls);
            maxMana = BestiaryProgress.maxManaAtLevel(SoulProgress.levelAt(playerExperience))
                    + PlayerUpgrade.RESERVE.manaBonus(upgrades[PlayerUpgrade.RESERVE.ordinal()]);
            MANA_GAUGE.update(mana, maxMana);
            if (client.currentScreen instanceof BestiaryScreen) {
                ((BestiaryScreen) client.currentScreen).setProgress(counts, currentMana, active, playerExperience, souls);
                ((BestiaryScreen) client.currentScreen).setQueenTameChances(queenTameChances);
                ((BestiaryScreen) client.currentScreen).setPlayerUpgrades(upgrades);
            }
            if (unlockedSoul != null && PENDING_REVEALS.add(unlockedSoul)) {
                client.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(
                        SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, 1.15F));
            }
        });
    }

    public static void receiveArmyMenu(INetHandler connection, int request, @Nullable ServantType type, @Nullable UUID servant) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() == connection && client.currentScreen instanceof SummonWheel) {
                ((SummonWheel)client.currentScreen).resolve(request,type,servant);
            }
        });
    }

    static boolean hasPendingReveal(ResourceLocation mob) {
        return PENDING_REVEALS.contains(mob);
    }

    static void completeReveal(ResourceLocation mob) {
        PENDING_REVEALS.remove(mob);
    }

    static int hudMana(EntityPlayerSP player) {
        return player == syncedPlayer ? mana : -1;
    }

    static int hudMaxMana() {
        return maxMana;
    }

    static boolean isBestiaryKey(int keyCode) {
        return !BestiaryKeyConflicts.isNarratorChord(keyCode) && OPEN.isActiveAndMatches(keyCode);
    }

    @Nullable
    static KeyBinding skillBinding(@Nullable ServantType type, int slot) {
        if (type == null || slot < 0 || slot >= SoulProgress.SKILL_COUNT) return null;
        switch (type) {
            case CHICKEN: return slot == 1 ? DECOY_EGG : slot == 4 ? EAT_GOLDEN_EGG : null;
            case SKELETON: return slot == 0 ? ROPE_ARROW : null;
            case ZOMBIE:
                switch (slot) {
                    case 0: return ZOMBIE_DOOR;
                    case 2: return ZOMBIE_CORPSE;
                    case 4: return ZOMBIE_CEMETERY;
                    default: return null;
                }
            case SPIDER: return SPIDER_COMMANDS[slot];
            case CAVE_SPIDER: return CAVE_COMMANDS[slot];
            case PARROT: return PARROT_COMMANDS[slot];
            case COW: return COW_COMMANDS[slot];
            case SHEEP:
                switch (slot) {
                    case 0: return SHEEP_COLOR;
                    case 1: return SHEEP_COCOON;
                    case 4: return SHEEP_CLOUD;
                    default: return null;
                }
            case PIG:
                switch (slot) {
                    case 0: return PIG_TREASURE;
                    case 1: return PIG_MUD;
                    case 2: return PIG_ROLL;
                    case 4: return PIG_BANK;
                    default: return null;
                }
            case MOOSHROOM: return MOOSHROOM_COMMANDS[slot];
            case CREEPER: return CREEPER_COMMANDS[slot];
            default: return null;
        }
    }
}
