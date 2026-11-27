package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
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
    private static final KeyBinding OPEN = new KeyBinding(
            "key.necrocraft.bestiary", Keyboard.KEY_B, "key.categories.necrocraft");
    private static final KeyBinding RECALL = new KeyBinding(
            "key.necrocraft.recall", Keyboard.KEY_R, "key.categories.necrocraft");
    private static final KeyBinding DECOY_EGG = new KeyBinding(
            "key.necrocraft.decoy_egg", Keyboard.KEY_G, "key.categories.necrocraft");
    private static final KeyBinding EAT_GOLDEN_EGG = new KeyBinding(
            "key.necrocraft.golden_egg", Keyboard.KEY_NONE, "key.categories.necrocraft");
    private static final KeyBinding ROPE_ARROW = new KeyBinding(
            "key.necrocraft.rope_arrow", Keyboard.KEY_H, "key.categories.necrocraft");
    private static final KeyBinding ZOMBIE_DOOR = new KeyBinding(
            "key.necrocraft.zombie_door", Keyboard.KEY_J, "key.categories.necrocraft");
    private static final KeyBinding ZOMBIE_CORPSE = new KeyBinding(
            "key.necrocraft.zombie_corpse", Keyboard.KEY_K, "key.categories.necrocraft");
    private static final KeyBinding ZOMBIE_CEMETERY = new KeyBinding(
            "key.necrocraft.zombie_cemetery", Keyboard.KEY_U, "key.categories.necrocraft");
    private static final KeyBinding[] SPIDER_COMMANDS = {
            new KeyBinding("key.necrocraft.spider_climb", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.spider_tripwire", Keyboard.KEY_V, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.spider_harpoon", Keyboard.KEY_N, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.spider_cocoon", Keyboard.KEY_M, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.spider_dome", Keyboard.KEY_P, "key.categories.necrocraft")
    };
    private static final KeyBinding[] PARROT_COMMANDS = {
            new KeyBinding("key.necrocraft.parrot_mimic", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.parrot_scout", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.parrot_thief", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.parrot_echo", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.parrot_repeat", Keyboard.KEY_NONE, "key.categories.necrocraft")
    };
    private static final KeyBinding[] CAVE_COMMANDS = {
            new KeyBinding("key.necrocraft.cave_fetch", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            null,
            new KeyBinding("key.necrocraft.cave_antidote", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.cave_paralysis", Keyboard.KEY_NONE, "key.categories.necrocraft"),
            null
    };
    private static final KeyBinding[] COW_COMMANDS = {
            new KeyBinding("key.necrocraft.cow_graze", Keyboard.KEY_Z, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.cow_bell", Keyboard.KEY_X, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.cow_milk", Keyboard.KEY_C, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.cow_wall", Keyboard.KEY_Y, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.cow_herd", Keyboard.KEY_I, "key.categories.necrocraft")
    };
    private static final KeyBinding SHEEP_COLOR = new KeyBinding(
            "key.necrocraft.sheep_color", Keyboard.KEY_O, "key.categories.necrocraft");
    private static final KeyBinding SHEEP_COCOON = new KeyBinding(
            "key.necrocraft.sheep_cocoon", Keyboard.KEY_COMMA, "key.categories.necrocraft");
    private static final KeyBinding SHEEP_CLOUD = new KeyBinding(
            "key.necrocraft.sheep_cloud", Keyboard.KEY_PERIOD, "key.categories.necrocraft");
    private static final KeyBinding PIG_TREASURE = new KeyBinding(
            "key.necrocraft.pig_treasure", Keyboard.KEY_LBRACKET, "key.categories.necrocraft");
    private static final KeyBinding PIG_MUD = new KeyBinding(
            "key.necrocraft.pig_mud", Keyboard.KEY_RBRACKET, "key.categories.necrocraft");
    private static final KeyBinding PIG_ROLL = new KeyBinding(
            "key.necrocraft.pig_roll", Keyboard.KEY_NONE, "key.categories.necrocraft");
    private static final KeyBinding PIG_BANK = new KeyBinding(
            "key.necrocraft.pig_bank", Keyboard.KEY_BACKSLASH, "key.categories.necrocraft");
    private static final KeyBinding[] MOOSHROOM_COMMANDS = {
            new KeyBinding("key.necrocraft.mooshroom_stew", Keyboard.KEY_NUMPAD1, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.mooshroom_trampoline", Keyboard.KEY_NUMPAD2, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.mooshroom_hallucination", Keyboard.KEY_NUMPAD3, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.mooshroom_network", Keyboard.KEY_NUMPAD4, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.mooshroom_ring", Keyboard.KEY_NUMPAD5, "key.categories.necrocraft")
    };
    private static final KeyBinding[] CREEPER_COMMANDS = {
            new KeyBinding("key.necrocraft.creeper_hiss", Keyboard.KEY_NUMPAD6, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.creeper_firework", Keyboard.KEY_NUMPAD7, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.creeper_jump", Keyboard.KEY_F6, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.creeper_mine", Keyboard.KEY_NUMPAD9, "key.categories.necrocraft"),
            new KeyBinding("key.necrocraft.creeper_implosion", Keyboard.KEY_NUMPAD0, "key.categories.necrocraft")
    };
    private static EntityPlayerSP syncedPlayer;
    private static int nextArmyRequest;
    private static int mana = -1;
    static final ManaGauge MANA_GAUGE = new ManaGauge();
    private static int maxMana = BestiaryProgress.maxManaAtLevel(1);
    private static final Set<ResourceLocation> PENDING_REVEALS = new HashSet<>();
    private static EntityPlayerSP glidingPlayer;
    private static World glideWorld;
    private static long glideUntil;
    private static double glideSpeed;

    private BestiaryClient() {}

    public static void registerEntityRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(EntityLairPortal.class, LairPortalRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntitySpiderQueen.class, SpiderQueenRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(QueenMarker.class, QueenMarkerRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.QueenAcidShot.class, QueenAcidRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.QueenWebShot.class,
                manager -> new RenderSnowball<>(manager, net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.WEB),
                        Minecraft.getMinecraft().getRenderItem()));
        ClientRegistry.bindTileEntitySpecialRenderer(SpiderGateTile.class, new SpiderGateRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.LairDecor.Remains.class, new SkeletonRemainsRenderer());
        RenderingRegistry.registerEntityRenderingHandler(EntityDecoyEgg.class,
                manager -> new RenderSnowball<>(manager, Items.EGG, Minecraft.getMinecraft().getRenderItem()));
        RenderingRegistry.registerEntityRenderingHandler(EntityZombieEffect.class, ZombieEffectRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityCowPhantom.class, CowPhantomRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityPigRollVisual.class, PigRollRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityMushroomCap.class, MushroomCapRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityCreeperMineVisual.class, CreeperMineRenderer::new);
    }

    public static void registerKey() {
        ClientRegistry.registerKeyBinding(OPEN);
        ClientRegistry.registerKeyBinding(RECALL);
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
        for (int i = 0; i < PARROT_COMMANDS.length; i++) {
            if (PARROT_COMMANDS[i].isPressed()) BestiaryProgressNetwork.requestParrotSkill(i);
        }
        if (RECALL.isPressed()) {
            if (client.player.isEntityAlive() && !client.player.isSpectator()) {
                Entity target = client.objectMouseOver == null ? null : client.objectMouseOver.entityHit;
                int request = ++nextArmyRequest;
                client.displayGuiScreen(new BestiaryScreen(request, target != null));
                if (target == null) BestiaryProgressNetwork.requestProgress();
                else BestiaryProgressNetwork.requestArmyMenu(request, target.getEntityId());
            }
            return;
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
        }
        if (syncedPlayer != player) {
            syncedPlayer = player;
            mana = -1;
            MANA_GAUGE.reset();
            if (player != null) {
                BestiaryProgressNetwork.requestProgress();
            }
        }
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

    public static void receiveProgress(INetHandler connection, Map<ResourceLocation, Integer> counts,
                                       int currentMana, int active, int playerExperience,
                                       Map<ResourceLocation, SoulProgress> souls, int queenTameChance, int[] upgrades,
                                       @Nullable ResourceLocation unlockedSoul) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.world == null || client.getConnection() != connection) {
                return;
            }
            mana = currentMana;
            maxMana = BestiaryProgress.maxManaAtLevel(SoulProgress.levelAt(playerExperience))
                    + PlayerUpgrade.RESERVE.manaBonus(upgrades[PlayerUpgrade.RESERVE.ordinal()]);
            MANA_GAUGE.update(mana, maxMana);
            if (client.currentScreen instanceof BestiaryScreen) {
                ((BestiaryScreen) client.currentScreen).setProgress(counts, currentMana, active, playerExperience, souls);
                ((BestiaryScreen) client.currentScreen).setQueenTameChance(queenTameChance);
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
            if (client.world != null && client.getConnection() == connection && client.currentScreen instanceof BestiaryScreen) {
                ((BestiaryScreen) client.currentScreen).resolveArmyMenu(request, type, servant);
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
        return OPEN.isActiveAndMatches(keyCode);
    }

    static boolean isArmyKey(int keyCode) { return RECALL.isActiveAndMatches(keyCode); }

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
