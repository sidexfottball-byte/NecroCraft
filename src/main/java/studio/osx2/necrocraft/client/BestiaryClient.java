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
import studio.osx2.necrocraft.EntityZombieEffect;
import studio.osx2.necrocraft.EntityCreeperMineVisual;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SoulProgress;
import studio.osx2.necrocraft.PlayerExperience;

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
    static final KeyBinding BOOST =generalKey("boost", Keyboard.KEY_G);
    private static final KeyBinding MODE = generalKey("mode", Keyboard.KEY_V);

    private static EntityPlayerSP syncedPlayer;
    private static INetHandler ritualUnlockConnection;
    private static final RitualUnlocks RITUAL_UNLOCKS = new RitualUnlocks();
    /** Unlock cards held back while a window is open, so that they never cover it. */
    private static final java.util.List<RitualUnlockToast> WAITING_TOASTS = new java.util.ArrayList<>();

    private static int mana = -1;
    static final ManaGauge MANA_GAUGE = new ManaGauge();
    private static int maxMana = BestiaryProgress.maxManaAtLevel(1);
    private static final Set<ResourceLocation> PENDING_REVEALS = new HashSet<>();

    private BestiaryClient() {}

    private static KeyBinding generalKey(String action, int keyCode) {
        return new KeyBinding("key.necrocraft." + action, keyCode, "key.categories.necrocraft");
    }

    public static void registerEntityRenderers() {
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.SpireProjection.class, SpireProjectionRender::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityWeaponSkill.class, WeaponSkillRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(net.minecraft.entity.monster.EntitySpider.class, FluidSpiderRenderers.Normal::new);
        RenderingRegistry.registerEntityRenderingHandler(net.minecraft.entity.monster.EntityCaveSpider.class, FluidSpiderRenderers.Cave::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityLairPortal.class, LairPortalRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGate.class, GateRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntitySandWorm.class, SandWormRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityWormGrowth.class, WormGrowthRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityNecromancer.class, NecromancerRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityStoneWatcher.class, StoneWatcherRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityFrostElf.class, FrostElfRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityElf.Archer.class, ElfRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityElf.Dark.class, ElfRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityElf.King.class, ElfRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityRailAsp.class, RailAspRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityMercenary.class, MercenaryRenderers.Hunter::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityMercFx.class, MercenaryRenderers.Effect::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinGatherer.class, manager -> new GoblinRenderer<>(manager, "goblin_gatherer"));
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinTrapper.class, manager -> new GoblinRenderer<>(manager, "goblin_trapper"));
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinWarrior.class, manager -> new GoblinRenderer<>(manager, "goblin_warrior"));
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinKing.class, manager -> new GoblinRenderer<>(manager, "goblin_king"));
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinDefender.class, manager -> new GoblinRenderer<>(manager, "goblin_defender"));
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinShaman.class, manager -> new GoblinRenderer<>(manager, "goblin_shaman"));
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinTrader.class, manager -> new GoblinRenderer<>(manager, "goblin_trader"));
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinTrap.class, GoblinTrapRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinSpear.class, GoblinSpearRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityBellionSpike.class, BellionSpikeRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinProp.class, GoblinPropRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinRailCart.class, GoblinRailCartRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityGoblinHoist.class, GoblinHoistRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityPebble.class,
                manager -> new net.minecraft.client.renderer.entity.RenderSnowball<studio.osx2.necrocraft.EntityPebble>(
                        manager, net.minecraft.init.Items.FLINT, Minecraft.getMinecraft().getRenderItem()));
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
        RenderingRegistry.registerEntityRenderingHandler(net.minecraft.entity.monster.EntityWitherSkeleton.class, NamedWitherRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityCrimsonStitcher.class, CrimsonStitcherRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityCeilingSpider.class, CeilingSpiderRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityCrimsonExecutioner.class, CrimsonExecutionerRenderer::new);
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
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.TavernFurniture.Suspension.class, new TavernChandelier());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.TavernHearthTile.class, new TavernHearthRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.TavernMotion.class,new TavernMotionRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.TavernStorage.class,new TavernStockRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(SpiderGateTile.class, new SpiderGateRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.PumpValveTile.class, new PumpValveRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.LairDecor.Remains.class, new SkeletonRemainsRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.SwampCocoons.Visual.class, new SwampCocoonRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.AbyssBoulderRoom.Eyes.class, new BoulderSpiderRenderer.RockEyes());
        ClientRegistry.bindTileEntitySpecialRenderer(studio.osx2.necrocraft.AbyssPuzzleFixtures.Beam.class,new AbyssBeamRenderer());
        RenderingRegistry.registerEntityRenderingHandler(EntityZombieEffect.class, ZombieEffectRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityShadowDouble.class, ShadowDoubleRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityMirrorTrial.class, MirrorTrialRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityEchoVault.class, EchoVaultRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(EntityCreeperMineVisual.class, CreeperMineRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityKingFork.class, KingForkRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(studio.osx2.necrocraft.EntityKingCage.class, KingCageRenderer::new);
    }

    public static void registerKey() {
        MercenaryOfferClient.registerKey();
        ClientRegistry.registerKeyBinding(SquadClient.KEY);
        ClientRegistry.registerKeyBinding(MiniMap.KEY);
        ClientRegistry.registerKeyBinding(OPEN);
        ClientRegistry.registerKeyBinding(BOOST);
        ClientRegistry.registerKeyBinding(MODE);
        ClientRegistry.registerKeyBinding(SummonWheel.KEY);
        ClientRegistry.registerKeyBinding(TargetMark.KEY);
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
            if (BOOST.isPressed()) BestiaryProgressNetwork.requestParrotSkill(1);
            return;
        }
        if (SquadClient.open()) return;
        SummonWheel.input();
        // While a shadow waits, the key must be held (see ShadowGhosts.tick) instead of tapped.
        if (BOOST.isPressed() && !ShadowGhosts.waiting()) BestiaryProgressNetwork.requestBoost();
        if (MODE.isPressed()) BestiaryProgressNetwork.requestMode();
        if (OPEN.isPressed()) {
            client.displayGuiScreen(new SystemScreen());
        }
    }

    private static boolean hoistRiding;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (event.phase == TickEvent.Phase.START) return;
        EntityPlayerSP player = client.world != null && client.getConnection() != null ? client.player : null;
        boolean onHoist = player != null && player.getRidingEntity() instanceof studio.osx2.necrocraft.EntityGoblinHoist;
        if (hoistRiding != onHoist) {
            hoistRiding = onHoist;
            client.ingameGUI.setOverlayMessage(onHoist
                    ? new net.minecraft.util.text.TextComponentTranslation("necrocraft.goblin_hoist.riding").getFormattedText()
                    : "", false);
        }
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
        if (player == null) WAITING_TOASTS.clear();
        else if (client.currentScreen == null && !WAITING_TOASTS.isEmpty()) {
            for (RitualUnlockToast toast : WAITING_TOASTS) client.getToastGui().add(toast);
            WAITING_TOASTS.clear();
        }
        SummonWheel.tick(client);
    }

    private static Map<ResourceLocation,SoulProgress> petSouls=java.util.Collections.emptyMap();
    private static INetHandler petConnection;
    /** What the server last said, for the System window. */
    static Map<ResourceLocation, Integer> counts = java.util.Collections.emptyMap();
    static int[] queenChances;
    static int[] upgrades = new int[PlayerUpgrade.values().length];
    static int active;
    static SoulProgress petSoul(ResourceLocation id) {
        return petConnection==Minecraft.getMinecraft().getConnection()?petSouls.getOrDefault(id,SoulProgress.EMPTY):SoulProgress.EMPTY;
    }

    public static void receiveProgress(INetHandler connection, Map<ResourceLocation, Integer> counts,
                                       int currentMana, int active, int playerExperience,
                                       Map<ResourceLocation, SoulProgress> souls, int[] queenTameChances, int[] upgrades,
                                       int ritualMask, int ritualLayout, int trialFlags, int[] ritualCooldowns,
                                       int[] summonSlots,long[] availableSouls,@Nullable ResourceLocation unlockedSoul) {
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
            RitualWheel.mask = ritualMask;
            RitualWheel.layout = ritualLayout;
            RitualWheel.trialFlags = trialFlags;
            RitualWheel.COOLDOWNS.sync(ritualCooldowns);
            SummonWheel.sync(summonSlots,availableSouls);
            maxMana = BestiaryProgress.maxManaAtLevel(PlayerExperience.levelAt(playerExperience))
                    + PlayerUpgrade.RESERVE.manaBonus(upgrades[PlayerUpgrade.RESERVE.ordinal()]);
            MANA_GAUGE.update(mana, SystemClient.mana(maxMana));
            BestiaryClient.counts = counts;
            BestiaryClient.active = active;
            BestiaryClient.queenChances = queenTameChances;
            BestiaryClient.upgrades = upgrades;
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
        return SystemClient.mana(maxMana);
    }

    static boolean isBestiaryKey(int keyCode) {
        return !BestiaryKeyConflicts.isNarratorChord(keyCode) && OPEN.isActiveAndMatches(keyCode);
    }

    @Nullable
    static KeyBinding skillBinding(@Nullable ServantType type, int slot) {
        return null;
    }
}
