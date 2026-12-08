package studio.osx2.necrocraft;

import net.minecraftforge.common.config.Config;

@Config(modid = NecroCraft.ID, category = "")
public final class NecroCraftConfig {
    @Config.Name("production")
    public static final Production PRODUCTION = new Production();

    @Config.Name("mobs")
    public static final Mobs MOBS = new Mobs();

    @Config.Name("autoSkills")
    public static final AutoSkillsSettings AUTO_SKILLS = new AutoSkillsSettings();

    public static final class AutoSkillsSettings {
        @Config.Comment("How often servants use skills on their own, in percent of the default pauses. 100 is default, 200 is twice as rare, 50 twice as often.")
        @Config.RangeInt(min = 10, max = 1000) public int pausePercent = 100;
    }

    @Config.Name("qa")
    public static final Qa QA = new Qa();

    public static final class Qa {
        @Config.Comment("Register /necro_qa for operators. Use a separate test world.")
        @Config.RequiresMcRestart
        public boolean enableCommands = false;
    }

    public static final class Mobs {
        @Config.Comment("Allow unlocking and summoning Illusioners. Does not add natural spawning.")
        @Config.RequiresMcRestart
        public boolean enableIllusioner = false;
    }

    @Config.Name("eggLayer")
    public static final EggLayer EGG_LAYER = new EggLayer();

    @Config.Name("decoyEgg")
    public static final DecoyEgg DECOY_EGG = new DecoyEgg();

    @Config.Name("henPanic")
    public static final HenPanic HEN_PANIC = new HenPanic();

    @Config.Name("parachute")
    public static final Parachute PARACHUTE = new Parachute();

    @Config.Name("goldenEgg")
    public static final GoldenEgg GOLDEN_EGG = new GoldenEgg();

    @Config.Name("skeletonSkills")
    public static final SkeletonSkills SKELETON_SKILLS = new SkeletonSkills();

    @Config.Name("zombieSkills")
    public static final ZombieSkills ZOMBIE_SKILLS = new ZombieSkills();

    @Config.Name("spiderSkills")
    public static final SpiderSkills SPIDER_SKILLS = new SpiderSkills();

    @Config.Name("cowSkills")
    public static final CowSkills COW_SKILLS = new CowSkills();

    @Config.Name("sheepSkills")
    public static final SheepSkills SHEEP_SKILLS = new SheepSkills();

    @Config.Name("pigSkills")
    public static final PigSkills PIG_SKILLS = new PigSkills();

    @Config.Name("mooshroomSkills")
    public static final MooshroomSkills MOOSHROOM_SKILLS = new MooshroomSkills();

    @Config.Name("creeperSkills")
    public static final CreeperSkills CREEPER_SKILLS = new CreeperSkills();

    @Config.Name("lairPortals")
    public static final LairPortals LAIR_PORTALS = new LairPortals();

    @Config.Name("necromancerTower")
    public static final Towers TOWERS = new Towers();

    public static final class Towers {
        @Config.Comment("One Necromancer tower per this many newly generated Overworld chunks on average. Zero disables towers.")
        @Config.RangeInt(min = 0, max = 100000) public int chunkChance = 160;
    }

    @Config.Name("undeadRaids")
    public static final Raids RAIDS = new Raids();

    public static final class Raids {
        @Config.Comment("Percent chance per night that an Undead Raid starts on a player under the open sky. Zero disables raids.")
        @Config.RangeInt(min = 0, max = 100) public int nightChance = 20;
    }

    @Config.Name("gates")
    public static final Gates GATES = new Gates();

    public static final class Gates {
        @Config.Comment("Gates of ranks E to S open by themselves near players.")
        public boolean naturalSpawn = true;
        @Config.Comment("Minutes between two gates opening near the same player.")
        @Config.RangeInt(min = 5, max = 600) public int intervalMinutes = 20;
        @Config.Comment("The portals of the Queens' lairs are gates of rank S: the same player level is needed to step in.")
        public boolean lairsNeedRank = true;
    }

    @Config.Name("soulStars")
    public static final Meteors METEORS = new Meteors();

    public static final class Meteors {
        @Config.Comment("Percent chance per night that a star of souls falls near a player. Zero disables the event.")
        @Config.RangeInt(min = 0, max = 100) public int nightChance = 20;
    }

    @Config.Name("spiderNests")
    public static final Nests NESTS = new Nests();

    public static final class Nests {
        @Config.Comment("One spider nest per this many newly generated Overworld chunks on average. Zero disables nests.")
        @Config.RangeInt(min = 0, max = 100000) public int chunkChance = 60;
        @Config.Comment("Health multiplier of the grey spider guarding each nest.")
        @Config.RangeDouble(min = 1, max = 10) public double guardianHealth = 1.6;
    }

    private NecroCraftConfig() {}

    @Config.Name("parrotSkills")
    public static final ParrotSkills PARROT_SKILLS = new ParrotSkills();

    public static final class ParrotSkills {
        @Config.RangeInt(min = 1, max = 64) public int commandRange = 24;
        @Config.RangeInt(min = 1, max = 64) public int mimicRange = 16;
        @Config.RangeInt(min = 1, max = 16) public int mimicFirstCount = 1;
        @Config.RangeInt(min = 1, max = 16) public int mimicLastCount = 4;
        @Config.RangeInt(min = 1, max = 30) public int mimicLureSeconds = 6;
        @Config.RangeInt(min = 1, max = 300) public int mimicCooldown = 30;
        @Config.RangeInt(min = 1, max = 32) public int scoutRange = 32;
        @Config.RangeInt(min = 1, max = 30) public int scoutFirstSeconds = 3;
        @Config.RangeInt(min = 1, max = 30) public int scoutLastSeconds = 10;
        @Config.RangeInt(min = 1, max = 300) public int scoutCooldown = 45;
        @Config.RangeInt(min = 1, max = 64) public int thiefRange = 16;
        @Config.RangeInt(min = 1, max = 30) public int thiefFirstSeconds = 2;
        @Config.RangeInt(min = 1, max = 30) public int thiefLastSeconds = 5;
        @Config.RangeInt(min = 1, max = 300) public int thiefCooldown = 40;
        @Config.RangeInt(min = 1, max = 64) public int echoFirstRange = 24;
        @Config.RangeInt(min = 1, max = 64) public int echoLastRange = 64;
        @Config.RangeInt(min = 1, max = 100) public int repeatFirstPercent = 30;
        @Config.RangeInt(min = 1, max = 100) public int repeatLastPercent = 60;
        @Config.RangeInt(min = 1, max = 300) public int repeatCooldown = 90;
    }

    @Config.Name("caveSpiderSkills")
    public static final CaveSpiderSkills CAVE_SPIDER_SKILLS = new CaveSpiderSkills();

    public static final class CaveSpiderSkills {
        @Config.RangeInt(min = 1, max = 64) public int fetchMinRange = 6;
        @Config.RangeInt(min = 1, max = 64) public int fetchMaxRange = 20;
        @Config.RangeInt(min = 1, max = 60) public int fetchTimeoutSeconds = 12;
        @Config.RangeInt(min = 1, max = 60) public int venomDelaySeconds = 3;
        @Config.RangeInt(min = 1, max = 16) public int venomMinRadius = 1;
        @Config.RangeInt(min = 1, max = 16) public int venomMaxRadius = 4;
        @Config.RangeInt(min = 1, max = 120) public int venomCooldownSeconds = 20;
        @Config.RangeInt(min = 1, max = 60) public int venomPoisonSeconds = 5;
        @Config.RangeDouble(min = 0.0, max = 20.0) public double venomDamage = 2.0;
        @Config.RangeInt(min = 1, max = 30) public int antidoteMinSeconds = 2;
        @Config.RangeInt(min = 1, max = 30) public int antidoteMaxSeconds = 8;
        @Config.RangeInt(min = 1, max = 120) public int antidoteCooldownSeconds = 60;
        @Config.RangeInt(min = 1, max = 64) public int antidoteRange = 16;
        @Config.RangeInt(min = 1, max = 30) public int paralysisMinSeconds = 2;
        @Config.RangeInt(min = 1, max = 30) public int paralysisMaxSeconds = 6;
        @Config.RangeInt(min = 1, max = 120) public int paralysisCooldownSeconds = 25;
        @Config.RangeInt(min = 1, max = 64) public int paralysisRange = 16;
        @Config.RangeInt(min = 1, max = 8) public int nestMinSpiders = 1;
        @Config.RangeInt(min = 1, max = 8) public int nestMaxSpiders = 3;
        @Config.RangeInt(min = 1, max = 120) public int nestLifetimeSeconds = 20;
        @Config.RangeInt(min = 1, max = 120) public int nestCooldownSeconds = 60;
    }

    @Config.Name("spiderQueen")
    public static final SpiderQueen SPIDER_QUEEN = new SpiderQueen();

    public static final class SpiderQueen {
        @Config.RangeInt(min = 1, max = 1024) public int health = 350;
        @Config.RangeInt(min = 0, max = 1023) public int lairHealthBonus = 50;
        @Config.RangeInt(min = 0, max = 100) public int victoryLevels = 10;
        @Config.RangeInt(min = 3, max = 12) public int grabRange = 7;
        @Config.Comment("Time from the start of the grip to the crush windup, in ticks.")
        @Config.RangeInt(min = 40, max = 200) public int grabQteTicks = 80;
        @Config.Comment("Escape points per fast click; isolated presses give one quarter of this.")
        @Config.RangeDouble(min = 1, max = 100) public double grabClickGain = 8;
        @Config.Comment("Base escape points lost per second while held; pauses also cause additional drain.")
        @Config.RangeDouble(min = 0, max = 100) public double grabDecayPerSecond = 10;
        @Config.RangeInt(min = 5, max = 90) public int grabCooldownSeconds = 13;
        @Config.RangeInt(min = 8, max = 30) public int grabFlightTicks = 22;
        @Config.Comment("Horizontal throw impulse. The original default of 1.65 uses the new default of 2.35.")
        @Config.RangeDouble(min = .4, max = 2.5) public double grabThrowSpeed = 2.35;
        @Config.RangeDouble(min = 0, max = 10) public double grabWallDamage = 1;
        @Config.RangeDouble(min = 1, max = 64) public double grabCrushDamage = 18;
        @Config.RangeInt(min = 5, max = 90) public int blinkCooldownSeconds = 12;
        @Config.RangeDouble(min = 4, max = 18) public double blinkDistance = 9;

        public int bossHealth() {
            return Math.min(1024, health + lairHealthBonus);
        }
        @Config.RangeInt(min = 0, max = 1024) public int extraHealthPerPlayer = 210;
        @Config.RangeInt(min = 0, max = 30) public int armor = 8;
        @Config.RangeDouble(min = .1, max = 64) public double biteDamage = 10;
        @Config.RangeDouble(min = .1, max = 64) public double sweepDamage = 13;
        @Config.RangeDouble(min = .1, max = 64) public double leapDamage = 16;
        @Config.RangeInt(min = 1, max = 64) public int encounterRange = 32;
        @Config.RangeInt(min = 1, max = 64) public int fullArrowRange = 12;
        @Config.RangeInt(min = 1, max = 24) public int grappleRange = 16;
        @Config.RangeInt(min = 1, max = 20) public int poolSeconds = 8;
        @Config.RangeDouble(min = .5, max = 8) public double poolRadius = 2.5;
        @Config.RangeInt(min = 1, max = 60) public int poisonSeconds = 5;
        @Config.RangeInt(min = 1, max = 10) public int cocoonSeconds = 6;
        @Config.RangeInt(min = 1, max = 6) public int broodLimit = 6;
        @Config.RangeInt(min = 1, max = 90) public int broodSeconds = 30;
        @Config.RangeDouble(min = 1, max = 64) public double bladeAttackDamage = 6.7;
        @Config.RangeDouble(min = .1, max = 10) public double bladeAttackSpeed = 1.8;
        @Config.RangeDouble(min = 0, max = 30) public double chestplateArmor = 5.5;
        @Config.RangeInt(min = 1, max = 60) public int bladeVenomSeconds = 4;
        @Config.RangeInt(min = 1, max = 120) public int bladeVenomCooldownSeconds = 8;
        @Config.RangeInt(min = 0, max = 100) public int bladeDropChance = 15;
        @Config.RangeInt(min = 0, max = 100) public int chestplateDropChance = 15;
        @Config.RangeInt(min = 1, max = 64) public int tameEssences = 4;
        @Config.RangeInt(min = 1, max = 100) public int tameBaseChance = 25;
        @Config.RangeInt(min = 0, max = 100) public int tameFailureBonus = 5;
        @Config.RangeInt(min = 1, max = 100) public int tameChanceCap = 70;
        @Config.RangeInt(min = 0, max = 100) public int tameVictoryBonus = 10;
        @Config.RangeInt(min = 1, max = 100) public int tameVictoryCap = 80;
        @Config.RangeInt(min = 1, max = 1024) public int servantHealth = 140;
        @Config.RangeDouble(min = .1, max = 1) public double servantDamageRatio = .75;
        @Config.RangeInt(min = 0, max = 30) public int servantArmor = 6;
        @Config.RangeInt(min = 1, max = 250) public int servantMana = 200;
        @Config.RangeInt(min = 1, max = 4) public int servantSlots = 3;
        @Config.RangeInt(min = 1, max = 30) public int servantLevel = 20;
        public int[] servantCooldownSeconds = {45, 20, 25, 30, 120};
        @Config.RangeInt(min = 1, max = 120) public int servantNestSeconds = 8;
        @Config.RangeDouble(min = 1, max = 3) public double attackTempo = 1.5;
        @Config.RangeDouble(min = .1, max = 4) public double cocoonHealPercentPerSecond = .35;
        @Config.RangeInt(min = 1, max = 30) public int webShotSeconds = 5;
        @Config.RangeInt(min = 10, max = 200) public int acidCooldownTicks = 32;
        @Config.RangeInt(min = 1, max = 30) public int cocoonVeilSeconds = 15;
    }

    public static final class LairPortals {
        @Config.Comment("Percent chance per check for one natural Overworld portal. Zero disables natural portals.")
        @Config.RangeInt(min = 0, max = 100) public int spawnChancePercent = 100;
        @Config.RangeInt(min = 1, max = 1440) public int checkIntervalMinutes = 2;
        @Config.RangeInt(min = 1, max = 1440) public int entranceLifetimeMinutes = 20;
    }

    public static final class CreeperSkills {
        @Config.RangeInt(min = 1, max = 64) public int commandRange = 16;
        @Config.RangeInt(min = 1, max = 32) public int hissFirstRadius = 3;
        @Config.RangeInt(min = 1, max = 32) public int hissLastRadius = 8;
        @Config.RangeInt(min = 1) public int fearSeconds = 4;
        @Config.RangeDouble(min = .25, max = 2) public double fearRunSpeed = 1.25;
        @Config.RangeInt(min = 1) public int hissCooldown = 20;
        @Config.RangeInt(min = 1, max = 32) public int fireworkRadius = 8;
        @Config.RangeInt(min = 1) public int blindFirstSeconds = 2;
        @Config.RangeInt(min = 1) public int blindLastSeconds = 6;
        @Config.RangeInt(min = 1) public int fireworkCooldown = 35;
        @Config.RangeInt(min = 1, max = 32) public int jumpFirstRange = 5;
        @Config.RangeInt(min = 1, max = 32) public int jumpLastRange = 15;
        @Config.RangeDouble(min = .3, max = 1.6) public double jumpLift = .7;
        @Config.RangeInt(min = 1) public int jumpCooldown = 30;
        @Config.RangeInt(min = 1, max = 32) public int mineFirstRadius = 2;
        @Config.RangeInt(min = 1, max = 32) public int mineLastRadius = 5;
        @Config.RangeDouble(min = .1, max = 100) public double mineDamage = 8;
        @Config.RangeInt(min = 1) public int mineCooldown = 60;
        @Config.RangeInt(min = 1, max = 32) public int implosionFirstRadius = 4;
        @Config.RangeInt(min = 1, max = 32) public int implosionLastRadius = 9;
        @Config.RangeInt(min = 1, max = 200) public int implosionPullTicks = 14;
        @Config.RangeDouble(min = .05, max = 2) public double implosionPullSpeed = .9;
        @Config.RangeDouble(min = .5, max = 16) public double implosionBlastRadius = 3;
        @Config.RangeDouble(min = .1, max = 100) public double implosionDamage = 10;
        @Config.RangeInt(min = 1) public int implosionCooldown = 90;
    }

    public static final class MooshroomSkills {
        @Config.RangeInt(min = 1, max = 64) public int commandRange = 16;
        @Config.RangeInt(min = 1) public int stewFirstSeconds = 5;
        @Config.RangeInt(min = 1) public int stewLastSeconds = 20;
        @Config.RangeInt(min = 1) public int stewCooldown = 300;
        @Config.RangeInt(min = 1, max = 32) public int trampolineAimRange = 8;
        @Config.RangeDouble(min = .3, max = 2) public double trampolineRadius = .75;
        @Config.RangeInt(min = 1, max = 32) public int trampolineFirstHeight = 3;
        @Config.RangeInt(min = 1, max = 32) public int trampolineLastHeight = 8;
        @Config.RangeInt(min = 1) public int trampolineLifetime = 8;
        @Config.RangeInt(min = 1) public int trampolineCooldown = 30;
        @Config.RangeInt(min = 1, max = 32) public int hallucinationRadius = 8;
        @Config.RangeInt(min = 1, max = 32) public int hallucinationFirstTargets = 1;
        @Config.RangeInt(min = 1, max = 32) public int hallucinationLastTargets = 3;
        @Config.RangeInt(min = 1) public int hallucinationDuration = 4;
        @Config.RangeInt(min = 1) public int hallucinationCooldown = 45;
        @Config.RangeInt(min = 1, max = 64) public int networkFirstRadius = 10;
        @Config.RangeInt(min = 1, max = 64) public int networkLastRadius = 24;
        @Config.RangeInt(min = 1) public int networkDuration = 8;
        @Config.RangeInt(min = 1) public int networkCooldown = 40;
        @Config.RangeInt(min = 1, max = 16) public int ringFirstRadius = 2;
        @Config.RangeInt(min = 1, max = 16) public int ringLastRadius = 5;
        @Config.RangeDouble(min = .25, max = 8) public double ringVerticalReach = 1.5;
        @Config.RangeInt(min = 1) public int ringDuration = 6;
        @Config.RangeDouble(min = .1, max = 100) public double ringHealing = 1;
        @Config.RangeInt(min = 1) public int ringCooldown = 90;
    }

    public static final class PigSkills {
        @Config.RangeInt(min = 1, max = 64) public int commandRange = 16;
        @Config.RangeInt(min = 1, max = 64) public int treasureFirstRange = 12;
        @Config.RangeInt(min = 1, max = 64) public int treasureLastRange = 32;
        @Config.RangeInt(min = 1) public int treasureCooldown = 180;
        @Config.RangeInt(min = 1) public int treasureGuideSeconds = 45;
        @Config.RangeInt(min = 1) public int treasureWaitDistance = 8;
        @Config.RangeDouble(min = .1, max = 2) public double treasureSpeed = 1.05;
        @Config.RangeInt(min = 1, max = 16) public int mudRadius = 4;
        @Config.RangeDouble(min = .05, max = .95) public double mudSlowness = .5;
        @Config.RangeInt(min = 1) public int mudFirstSeconds = 3;
        @Config.RangeInt(min = 1) public int mudLastSeconds = 8;
        @Config.RangeInt(min = 1) public int mudCooldown = 30;
        @Config.RangeInt(min = 1, max = 64) public int rollFirstRange = 6;
        @Config.RangeInt(min = 1, max = 64) public int rollLastRange = 14;
        @Config.RangeDouble(min = .1, max = 1) public double rollSpeed = .7;
        @Config.RangeDouble(min = .1, max = 3) public double rollKnockback = 1.05;
        @Config.RangeInt(min = 1) public int rollCooldown = 20;
        @Config.RangeInt(min = 1, max = 24) public int potionFirstRange = 3;
        @Config.RangeInt(min = 1, max = 24) public int potionLastRange = 8;
        @Config.RangeInt(min = 1) public int potionCooldown = 30;
        @Config.RangeInt(min = 1, max = 100) public int bankFirstPercent = 10;
        @Config.RangeInt(min = 1, max = 100) public int bankLastPercent = 35;
        @Config.RangeInt(min = 1) public int bankSeconds = 6;
        @Config.RangeInt(min = 1, max = 16) public int bankRadius = 5;
        @Config.RangeDouble(min = .1, max = 3) public double bankKnockback = 1.2;
        @Config.RangeInt(min = 1) public int bankCooldown = 60;
    }

    public static final class SheepSkills {
        @Config.RangeInt(min = 1, max = 64) public int commandRange = 16;
        @Config.RangeInt(min = 1) public int coloredFirstSeconds = 5;
        @Config.RangeInt(min = 1) public int coloredLastSeconds = 15;
        @Config.RangeInt(min = 1) public int coloredCooldown = 60;
        @Config.RangeInt(min = 1) public int cocoonFirstAbsorption = 3;
        @Config.RangeInt(min = 1) public int cocoonLastAbsorption = 10;
        @Config.RangeInt(min = 1) public int cocoonCooldown = 45;
        @Config.RangeDouble(min = .1) public double staticRunDistance = 12;
        @Config.RangeDouble(min = .01, max = 2) public double staticMinRunSpeed = .1;
        @Config.RangeDouble(min = .1) public double staticDamage = 2;
        @Config.RangeInt(min = 1, max = 32) public int staticRadius = 6;
        @Config.RangeInt(min = 1) public int staticFirstTargets = 1;
        @Config.RangeInt(min = 1) public int staticLastTargets = 4;
        @Config.RangeInt(min = 1) public int staticCooldown = 15;
        @Config.RangeInt(min = 1, max = 32) public int sleepRadius = 8;
        @Config.RangeInt(min = 1) public int sleepGazeSeconds = 2;
        @Config.RangeDouble(min = .1, max = .99) public double sleepLookDot = .96;
        @Config.RangeInt(min = 1) public int sleepFirstSeconds = 2;
        @Config.RangeInt(min = 1) public int sleepLastSeconds = 5;
        @Config.RangeInt(min = 1) public int sleepCooldown = 45;
        @Config.RangeInt(min = 1) public int cloudFirstSeconds = 3;
        @Config.RangeInt(min = 1) public int cloudLastSeconds = 10;
        @Config.RangeInt(min = 1) public int cloudCooldown = 60;
    }

    public static final class CowSkills {
        @Config.RangeInt(min = 1, max = 64) public int commandRange = 16;
        @Config.RangeInt(min = 1, max = 64) public int grazeHealRange = 8;
        @Config.RangeInt(min = 1) public int grazeRankOneHealing = 2;
        @Config.RangeInt(min = 1) public int grazeRankSixHealing = 6;
        @Config.RangeInt(min = 1, max = 100) public int grazeAnimationTicks = 24;
        @Config.RangeInt(min = 1) public int grazeCooldown = 45;
        @Config.RangeInt(min = 1, max = 32) public int bellRankOneRadius = 6;
        @Config.RangeInt(min = 1, max = 32) public int bellRankSixRadius = 12;
        @Config.RangeInt(min = 1) public int bellDuration = 6;
        @Config.RangeInt(min = 1) public int bellCooldown = 30;
        @Config.RangeInt(min = 1, max = 32) public int milkRankOneRadius = 3;
        @Config.RangeInt(min = 1, max = 32) public int milkRankSixRadius = 7;
        @Config.RangeInt(min = 1) public int milkCooldown = 120;
        @Config.RangeInt(min = 1) public int wallRankOneSeconds = 2;
        @Config.RangeInt(min = 1) public int wallRankSixSeconds = 5;
        @Config.RangeDouble(min = 1, max = 4) public double wallDistance = 1.5;
        @Config.RangeInt(min = 1) public int wallCooldown = 40;
        @Config.RangeInt(min = 1, max = 64) public int herdRankOneRange = 8;
        @Config.RangeInt(min = 1, max = 64) public int herdRankSixRange = 16;
        @Config.RangeDouble(min = .1, max = 2) public double herdSpeed = .65;
        @Config.RangeDouble(min = .05, max = 3) public double herdKnockback = 1.1;
        @Config.RangeInt(min = 1) public int herdCooldown = 60;
    }

    public static final class SpiderSkills {
        @Config.RangeInt(min = 1, max = 64) public int commandRange = 16;
        @Config.RangeInt(min = 1) public int climbFirstHeight = 4;
        @Config.RangeInt(min = 1) public int climbLastHeight = 24;
        @Config.RangeDouble(min = .01, max = 1) public double rideSpeed = .25;
        @Config.RangeDouble(min = .01, max = 1) public double climbSpeed = .2;
        @Config.RangeInt(min = 1, max = 32) public int tripwireReach = 8;
        @Config.RangeInt(min = 1) public int tripwireFirstSeconds = 1;
        @Config.RangeInt(min = 1) public int tripwireLastSeconds = 4;
        @Config.RangeInt(min = 1, max = 64) public int harpoonFirstReach = 5;
        @Config.RangeInt(min = 1, max = 64) public int harpoonLastReach = 14;
        @Config.RangeDouble(min = .1, max = 2) public double harpoonPullSpeed = .85;
        @Config.RangeInt(min = 1) public int harpoonCooldown = 20;
        @Config.RangeInt(min = 1, max = 64) public int cocoonReach = 8;
        @Config.RangeInt(min = 1) public int cocoonFirstHealing = 2;
        @Config.RangeInt(min = 1) public int cocoonLastHealing = 10;
        @Config.RangeInt(min = 1) public int cocoonCooldown = 60;
        @Config.RangeInt(min = 1, max = 16) public int domeFirstRadius = 3;
        @Config.RangeInt(min = 1, max = 16) public int domeLastRadius = 6;
        @Config.RangeInt(min = 1) public int domeDuration = 5;
        @Config.RangeInt(min = 1) public int domeCooldown = 90;
    }

    public static final class ZombieSkills {
        @Config.RangeInt(min = 1) public int ownerCommandRange = 16;
        @Config.RangeInt(min = 1) public int doorAimRange = 8;
        @Config.RangeInt(min = 1) public int doorApproachSeconds = 12;
        @Config.RangeInt(min = 1) public int doorRankOneSeconds = 6;
        @Config.RangeInt(min = 1) public int doorRankSixSeconds = 2;
        @Config.RangeInt(min = 1) public int doorAbsentSeconds = 5;
        @Config.RangeDouble(min = 1) public double doorWorkRange = 2.5;
        @Config.RangeInt(min = 1) public int handRange = 16;
        @Config.RangeDouble(min = 0.1) public double handSpeed = 1.2;
        @Config.RangeInt(min = 1) public int handLifetimeTicks = 30;
        @Config.RangeInt(min = 1) public int handRankOneSeconds = 1;
        @Config.RangeInt(min = 1) public int handRankSixSeconds = 4;
        @Config.RangeInt(min = 1) public int handCooldownSeconds = 25;
        @Config.RangeInt(min = 1) public int corpseRankOneSeconds = 2;
        @Config.RangeInt(min = 1) public int corpseRankSixSeconds = 5;
        @Config.RangeInt(min = 1) public int corpseForgetRadius = 12;
        @Config.RangeDouble(min = 0.1) public double corpseBehindDistance = 1.8;
        @Config.RangeInt(min = 1) public int corpseCooldownSeconds = 40;
        @Config.RangeInt(min = 1) public int marauderRankOneSeconds = 5;
        @Config.RangeInt(min = 1) public int marauderRankSixSeconds = 20;
        @Config.RangeDouble(min = 1) public double marauderReach = 4;
        @Config.RangeInt(min = 1) public int marauderCooldownSeconds = 60;
        @Config.RangeInt(min = 1) public int graveRankOneRadius = 3;
        @Config.RangeInt(min = 1) public int graveRankSixRadius = 8;
        @Config.RangeInt(min = 1) public int graveHoldSeconds = 3;
        @Config.RangeInt(min = 1) public int graveCooldownSeconds = 90;
    }

    public static final class Production {
        @Config.Comment("Maximum distance in blocks from the servant to its owner while producing items.")
        @Config.RangeInt(min = 1)
        public int ownerDistance = 64;

        @Config.Comment("Radius in blocks around the servant in which loose items count toward the limit.")
        @Config.RangeInt(min = 1)
        public int itemRadius = 16;

        @Config.Comment("Production pauses when at least this many items of the same kind are on the ground nearby.")
        @Config.RangeInt(min = 1)
        public int itemLimit = 16;
    }

    public static final class EggLayer {
        @Config.Comment("Seconds between eggs at rank 1.")
        @Config.RangeInt(min = 1)
        public int rankOneIntervalSeconds = 300;

        @Config.Comment("Seconds between eggs at rank 6. Intermediate ranks are evenly spaced.")
        @Config.RangeInt(min = 1)
        public int rankSixIntervalSeconds = 150;
    }

    public static final class DecoyEgg {
        @Config.Comment("Maximum distance in blocks to place the decoy egg at the block under the crosshair.")
        @Config.RangeInt(min = 1)
        public int castDistance = 8;

        @Config.Comment("Maximum distance in blocks from a hostile mob to the decoy egg.")
        @Config.RangeInt(min = 1)
        public int lureRadius = 8;

        @Config.Comment("Duration in seconds at rank 1.")
        @Config.RangeInt(min = 1)
        public int rankOneDurationSeconds = 2;

        @Config.Comment("Duration in seconds at rank 6. Intermediate ranks are evenly spaced.")
        @Config.RangeInt(min = 1)
        public int rankSixDurationSeconds = 5;

        @Config.Comment("Seconds between successful uses of this skill.")
        @Config.RangeInt(min = 1)
        public int cooldownSeconds = 30;
    }

    public static final class HenPanic {
        @Config.Comment("Blocks around the chicken affected by the panic. The owner must also be within this range.")
        @Config.RangeInt(min = 1)
        public int radius = 12;

        @Config.RangeInt(min = 1)
        public int rankOneDurationSeconds = 1;

        @Config.RangeInt(min = 1)
        public int rankSixDurationSeconds = 3;

        @Config.RangeInt(min = 1)
        public int cooldownSeconds = 40;
    }

    public static final class Parachute {
        @Config.Comment("Maximum distance in blocks from the falling owner to a summoned chicken.")
        @Config.RangeInt(min = 1)
        public int supportRadius = 8;

        @Config.Comment("How far the owner must fall before a chicken catches them.")
        @Config.RangeDouble(min = 1.0)
        public double triggerFallBlocks = 3.0D;

        @Config.Comment("Target maximum downwards motion in blocks per tick during the effect.")
        @Config.RangeDouble(min = 0.01, max = 1.0)
        public double descentSpeed = 0.15D;

        @Config.RangeInt(min = 1, max = Integer.MAX_VALUE / 20)
        public int rankOneDurationSeconds = 2;

        @Config.RangeInt(min = 1, max = Integer.MAX_VALUE / 20)
        public int rankSixDurationSeconds = 6;

        @Config.RangeInt(min = 1)
        public int cooldownSeconds = 60;
    }

    public static final class GoldenEgg {
        @Config.Comment("Seconds near a summoned chicken to fill the one Golden Egg charge.")
        @Config.RangeInt(min = 1)
        public int productionSeconds = 900;

        @Config.RangeInt(min = 1, max = Integer.MAX_VALUE / 20)
        public int rankOneAbsorptionSeconds = 10;

        @Config.RangeInt(min = 1, max = Integer.MAX_VALUE / 20)
        public int rankSixAbsorptionSeconds = 40;

        @Config.Comment("Absorption potion effect level granted when the owner eats the egg.")
        @Config.RangeInt(min = 1, max = 128)
        public int absorptionLevel = 1;
    }

    public static final class SkeletonSkills {
        @Config.RangeInt(min = 1)
        public int ropeRankOneRange = 6;
        @Config.RangeInt(min = 1)
        public int ropeRankSixRange = 20;
        @Config.RangeInt(min = 1)
        public int ropeSkeletonRange = 16;
        @Config.RangeDouble(min = 0.1, max = 2.0)
        public double ropeBlocksPerTick = 1.15;
        @Config.RangeInt(min = 1)
        public int ropeCooldownSeconds = 20;

        @Config.RangeInt(min = 1)
        public int interceptRange = 8;
        @Config.RangeInt(min = 0, max = 100)
        public int interceptRankOneChance = 10;
        @Config.RangeInt(min = 0, max = 100)
        public int interceptRankSixChance = 50;

        @Config.RangeDouble(min = 0.1)
        public double pinWallDistance = 1.5;
        @Config.RangeInt(min = 1)
        public int pinRankOneDurationSeconds = 1;
        @Config.RangeInt(min = 1)
        public int pinRankSixDurationSeconds = 4;
        @Config.RangeInt(min = 1)
        public int pinCooldownSeconds = 25;

        @Config.RangeInt(min = 1)
        public int whistleRankOneRadius = 4;
        @Config.RangeInt(min = 1)
        public int whistleRankSixRadius = 10;
        @Config.RangeInt(min = 1)
        public int whistleDurationSeconds = 3;
        @Config.RangeInt(min = 1)
        public int whistleCooldownSeconds = 30;

        @Config.RangeInt(min = 2)
        public int ricochetRankOneTargets = 2;
        @Config.RangeInt(min = 2)
        public int ricochetRankSixTargets = 6;
        @Config.RangeInt(min = 1)
        public int ricochetJumpRange = 6;
        @Config.RangeDouble(min = 0.01, max = 1.0)
        public double ricochetDamageFraction = 0.5;
        @Config.RangeInt(min = 1)
        public int ricochetCooldownSeconds = 30;
    }
}
