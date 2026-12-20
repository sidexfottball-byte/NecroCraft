package studio.osx2.necrocraft;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.client.BestiaryClient;

@Mod(modid = NecroCraft.ID, name = NecroCraft.NAME, version = NecroCraft.VERSION,
        acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "[" + NecroCraft.VERSION + "]",
        dependencies = "required-after:forge@[14.23.5.2859,)")
public final class NecroCraft {
    public static final String ID = "necrocraft";
    public static final String NAME = "2OSXStudio's NecroCraft";
    // Every build gets its own number. The server and the clients have to carry exactly the same one: a friend with an older
    // jar is stopped at the join screen with a clear message instead of being thrown out of the game by a packet it cannot read.
    public static final String VERSION = "0.3.53-N63";

    @Mod.Instance(ID)
    public static NecroCraft instance;

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        HeldTorchLight.clearBeforeSave();
        AutomaticLairPortals.cancelBuild();
        net.minecraft.server.MinecraftServer server=net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        if(server!=null) { RailAspGrip.clearServer(server); Servants.returnIssuedEquipment(server); }
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        BestiaryProgress.register();
        studio.osx2.necrocraft.terrain.RealisticOverworld.install();
        studio.osx2.necrocraft.nature.NatureDecor.register();
        PenaltyZone.register();
        GateSystem.register();
        LairWorld.register();
        SpiderGate.registerTile();
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(TavernFurniture.Suspension.class,
                new net.minecraft.util.ResourceLocation(ID, "tavern_suspension"));
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(TavernHearthTile.class,new net.minecraft.util.ResourceLocation(ID,"tavern_safe_hearth"));
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(TavernMotion.class,new net.minecraft.util.ResourceLocation(ID,"tavern_motion"));
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(TavernFootprint.AnchorLink.class,new net.minecraft.util.ResourceLocation(ID,"tavern_furniture_link"));
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(TavernStorage.class,new net.minecraft.util.ResourceLocation(ID,"tavern_storage"));
        LairDecor.registerTile();
        SwampCocoons.registerTile();
        AbyssBoulderRoom.registerTile();
        AbyssPuzzleFixtures.registerTile();
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "zombie_effect"), EntityZombieEffect.class,
                "zombie_effect", 1, this, 48, 1, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "creeper_mine"), EntityCreeperMineVisual.class,
                "creeper_mine", 5, this, 48, 20, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "lair_portal"), EntityLairPortal.class,
                "lair_portal", 6, this, 64, 20, false);
        EntityRegistry.registerModEntity(EntitySpiderQueen.ID, EntitySpiderQueen.class,
                "spider_queen", 7, this, 80, 1, true);
        EntityRegistry.registerModEntity(QueenMarker.ID, QueenMarker.class,
                "queen_marker", 8, this, 64, 1, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "queen_web_shot"), QueenWebShot.class,
                "queen_web_shot", 9, this, 64, 1, true);
        EntityRegistry.registerModEntity(QueenAcidShot.ID, QueenAcidShot.class,
                "queen_acid_shot", 10, this, 64, 2, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "shadow_double"), EntityShadowDouble.class,
                "shadow_double", 11, this, 64, 2, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "mirror_trial"), EntityMirrorTrial.class,
                "mirror_trial", 12, this, 64, 2, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "echo_vault"), EntityEchoVault.class,
                "echo_vault", 13, this, 48, 2, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"incubator"),EntityIncubator.class,"incubator",14,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"incubator_cocoon"),EntityIncubatorCocoon.class,"incubator_cocoon",15,this,48,3,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"incubator_spider"),EntityIncubatorSpider.class,"incubator_spider",16,this,48,2,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"crystal_spider"),EntityCrystalSpider.class,"crystal_spider",17,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"acid_spider"),EntityAcidSpider.class,"acid_spider",18,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"parasite_spider"),EntityParasiteSpider.class,"parasite_spider",19,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"scorpion_spider"),EntityScorpionSpider.class,"scorpion_spider",20,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"spider_attack_visual"),SpiderAttackVisual.class,
                "spider_attack_visual",21,this,64,Integer.MAX_VALUE,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "boulder_spider"), EntityBoulderSpider.class,
                "boulder_spider", 22, this, 64, 2, true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "hammer_spider"), EntityHammerSpider.class,
                "hammer_spider", 23, this, 64, 2, true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID, "stone_queen_object"), StoneQueenObject.class,
                "stone_queen_object", 24, this, 64, 1, false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"overflow_pendulum"),OverflowPendulum.class,
                "overflow_pendulum",25,this,64,Integer.MAX_VALUE,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"shieldbearer_spider"),EntityShieldbearerSpider.class,
                "shieldbearer_spider",26,this,64,2,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"hook_spider"),EntityHookSpider.class,
                "hook_spider",27,this,64,2,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"hook_spider_shot"),HookSpiderShot.class,
                "hook_spider_shot",28,this,64,1,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"drill_spider"),EntityDrillSpider.class,
                "drill_spider",29,this,64,2,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"necromancer"),EntityNecromancer.class,"necromancer",30,this,64,2,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"pebble"),EntityPebble.class,"pebble",32,this,64,10,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"gate"),EntityGate.class,"gate",33,this,96,20,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"sand_worm"),EntitySandWorm.class,"sand_worm",34,this,160,1,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"worm_growth"),EntityWormGrowth.class,"worm_growth",35,this,128,3,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"weapon_skill"),EntityWeaponSkill.class,"weapon_skill",36,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"igris"),EntityIgris.class,"igris",37,this,80,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_gatherer"),EntityGoblinGatherer.class,"goblin_gatherer",38,this,64,2,true,0x6f9c3f,0x8f2f33);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_trapper"),EntityGoblinTrapper.class,"goblin_trapper",39,this,64,2,true,0x6f9c3f,0xe0aa3c);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_warrior"),EntityGoblinWarrior.class,"goblin_warrior",40,this,64,2,true,0x6f9c3f,0xddd3b0);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_trap"),EntityGoblinTrap.class,"goblin_trap",41,this,48,10,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_spear"),EntityGoblinSpear.class,"goblin_spear",42,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_prop"),EntityGoblinProp.class,"goblin_prop",43,this,80,100,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_king"),EntityGoblinKing.class,"goblin_king",46,this,64,2,true,0x6f9c3f,0xe0aa3c);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_defender"),EntityGoblinDefender.class,"goblin_defender",47,this,64,2,true,0x6f9c3f,0xb7bdc6);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_shaman"),EntityGoblinShaman.class,"goblin_shaman",48,this,64,2,true,0x6f9c3f,0x7fd8e0);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_trader"),EntityGoblinTrader.class,"goblin_trader",49,this,64,2,true,0x6f9c3f,0x85562f);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"bellion"),EntityBellion.class,"bellion",44,this,80,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"bellion_spike"),EntityBellionSpike.class,"bellion_spike",45,this,64,10,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_hoist_car"),EntityGoblinHoist.class,"goblin_hoist_car",50,this,80,1,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"goblin_rail_cart"),EntityGoblinRailCart.class,"goblin_rail_cart",51,this,80,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"crimson_stitcher"),EntityCrimsonStitcher.class,
                "crimson_stitcher",52,this,64,2,true,0x36212a,0xe34954);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"ceiling_spider"),EntityCeilingSpider.class,
                "ceiling_spider",53,this,64,1,true,0x38212b,0xe2b874);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"crimson_executioner"),EntityCrimsonExecutioner.class,
                "crimson_executioner",54,this,80,1,true,0x42121c,0xddc6a4);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"king_fork"),EntityKingFork.class,"king_fork",55,this,80,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"king_cage"),EntityKingCage.class,"king_cage",56,this,80,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_guard"),EntityMercenary.Guard.class,"merc_guard",57,this,64,2,true,0x31507a,0xc9a24a);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_mage"),EntityMercenary.Mage.class,"merc_mage",58,this,64,2,true,0x4a2b73,0xc7a0ff);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_healer"),EntityMercenary.Healer.class,"merc_healer",59,this,64,2,true,0xe3dfd0,0x5fbf7a);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_assassin"),EntityMercenary.Assassin.class,"merc_assassin",60,this,64,2,true,0x26262e,0xa8313c);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_fx"),EntityMercFx.class,"merc_fx",61,this,64,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_archer"),EntityMercenary.Archer.class,"merc_archer",62,this,64,2,true,0x2f5233,0xb98a4a);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_berserk"),EntityMercenary.Berserk.class,"merc_berserk",63,this,64,2,true,0x6e2a22,0xd0c7b8);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"merc_alchemist"),EntityMercenary.Alchemist.class,"merc_alchemist",64,this,64,2,true,0x6b5a2a,0x7fe05a);
        EntityRoyalVanguard.register(this);
        EntityRoyalHalberd.register(this);
        EntityRoyalHerald.register(this);
        EntityMoonWolf.register(this);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"stone_idol"),EntityStoneIdol.class,"stone_idol",127,this,96,1,true);
        EntityThreshold.register(this);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"spire_projection"), SpireProjection.class,"spire_projection",183,this,48,1,false);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"seal_lamp"),EntitySealLamp.class,"seal_lamp",184,this,96,1,true,0x362a23,0xffc470);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"seal_press"),EntitySealPress.class,"seal_press",185,this,96,1,true,0x352c2a,0xe29b50);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"seal_triptych"),EntitySealTriptych.class,"seal_triptych",186,this,96,1,true,0x25282d,0x76ce92);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"stone_watcher"),EntityStoneWatcher.class,"stone_watcher",187,this,112,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"frost_elf"),EntityFrostElf.class,"frost_elf",188,this,112,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"elf_archer"),EntityElf.Archer.class,"elf_archer",192,this,96,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"dark_elf"),EntityElf.Dark.class,"dark_elf",193,this,96,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"elf_king"),EntityElf.King.class,"elf_king",194,this,112,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"rail_asp"),EntityRailAsp.class,"rail_asp",189,this,112,1,true,0x263e56,0xabcfa4);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"metro_clicker"),EntityMetroClicker.class,"metro_clicker",190,this,80,1,true);
        EntityRegistry.registerModEntity(new ResourceLocation(ID,"metro_coupler"),EntityMetroCoupler.class,"metro_coupler",191,this,96,1,true);
        EntityTavernSeat.register(this);
        EntityCryptLanternkeeper.register(this);
        EntityGraveDigger.register(this);
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(new SpiderNests.Generator(), 20);
        // The Necromancer's tower no longer rises in the ordinary world: it stands in the world of the lairs.
        // (NecromancerTower.Generator is kept for old worlds' sake but not registered.)
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(new RuneAmethyst.Generator(), 23);
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(new RuneShrineGenerator(), 80);
        if (event.getSide() == Side.CLIENT) {
            BestiaryClient.registerEntityRenderers();
            studio.osx2.necrocraft.client.VanguardRender.register();
            studio.osx2.necrocraft.client.HalberdRender.register();
            studio.osx2.necrocraft.client.HeraldRender.register();
            studio.osx2.necrocraft.client.MoonRender.register();
            studio.osx2.necrocraft.client.StoneIdolRender.register();
            studio.osx2.necrocraft.client.ThresholdRender.register();
            studio.osx2.necrocraft.client.TavernSeatRender.register();
            net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                    EntitySealLamp.class,studio.osx2.necrocraft.client.SealLampRender::new);
            studio.osx2.necrocraft.client.SealPressRender.register();
            studio.osx2.necrocraft.client.SealTriptychRender.register();
            studio.osx2.necrocraft.client.MetroMobRender.register();
            studio.osx2.necrocraft.client.CryptLanternkeeperRender.register();
            studio.osx2.necrocraft.client.GraveDiggerRender.register();
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        net.minecraftforge.fml.common.network.NetworkRegistry.INSTANCE.registerGuiHandler(this, new GoblinCartographyMenu.Handler());
        InfectedSwamp.enableGeneration();
        GoblinWilds.enableGeneration();
        // the crypt mobs live in the B gates and come out only when a gate breaks: no natural spawns in the Overworld
        if (EntityCryptLanternkeeper.WILD_SPAWN) EntityCryptLanternkeeper.addNaturalSpawns();
        if (EntityGraveDigger.WILD_SPAWN) EntityGraveDigger.addNaturalSpawns();
        GoblinVeins.smelting();
        studio.osx2.necrocraft.nature.NatureBlocks.smelting();
        GoblinSlate.recipes();
        BestiaryProgressNetwork.register();
        SystemShop.register();
        RunePortals.register();
        RuneItem.register();
        ServantTags.register();
        TavernTalk.register();
        SquadCombat.register();
        NecroSounds.network();
        studio.osx2.necrocraft.weather.WeatherNet.register();
        NecromancerFx.network();
        WatcherInput.network();
        RailAspInput.register();
        CocoonVisibility.network();
        ItemVenomDagger.register();
        TavernDrinkShop.register();
        TavernBoardNet.register();
        if (event.getSide() == Side.CLIENT) {
            BestiaryClient.registerKey();
            studio.osx2.necrocraft.client.RailAspQteClient.register();
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new TavernCommand());
        event.registerServerCommand(new TavernJobs.JobCommand());
        event.registerServerCommand(new TavernArena.ArenaCommand());
        event.registerServerCommand(new TavernLife.TalkCommand());
        event.registerServerCommand(new RuneTempleLocator.Command());
        event.registerServerCommand(new SpiderLairCommand());
        event.registerServerCommand(new LairPortalCommand());
        event.registerServerCommand(new QueenDungeonCommand());
        event.registerServerCommand(new NestCommand());
        event.registerServerCommand(new TowerCommand());
        event.registerServerCommand(new NecromancerPreviewCommand());
        event.registerServerCommand(new SwampCommand());
        event.registerServerCommand(new SystemCommand());
        event.registerServerCommand(new PenaltyCommand());
        GateSystem.clearSession();
        event.registerServerCommand(new GateCommand());
        event.registerServerCommand(new RaidCommand());
        if (NecroCraftConfig.QA.enableCommands) event.registerServerCommand(new NecroQaCommand());
        event.registerServerCommand(new NecroSkillsCommand());
        event.registerServerCommand(new IgrisCommand());
        event.registerServerCommand(new BellionCommand());
        event.registerServerCommand(new GoblinCommand());
        event.registerServerCommand(new MercenaryCompany.Command());
        event.registerServerCommand(new HunterTeam());
        event.registerServerCommand(new studio.osx2.necrocraft.weather.WeatherCommand());
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        BestiaryKills.clearSession();
        Servants.clearSession();
        RopeArrowSkill.clearSession();
        ProjectileInterceptSkill.clearSession();
        PinArrowSkill.clearSession();
        WhistleArrowSkill.clearSession();
        ZombieSkills.clearSession();
        CreeperSkills.clearSession();
        ParrotSkills.clearSession();
        Challenges.clearSession();
    }
}
