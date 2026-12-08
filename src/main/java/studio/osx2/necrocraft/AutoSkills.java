package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Servants use their skills on their own, at the moments that make sense for them, so no key is needed. Every rule names the
 * servant, the skill slot of the old key layout and the situation in which the skill is worth using. A servant first shows the
 * cast for a second (particles and a sound), then the skill goes off through the same entry the keys used, which checks the
 * unlocked rank, the cooldown and the nearest servant. {@link #force} uses every ready skill at once, for the boost key.
 */
public final class AutoSkills {
    static final boolean ENABLED = true;
    /** Ticks between the sign of a cast and the skill itself. */
    static final int TELL = 20;

    enum When {
        /** A hostile creature is near the player. */
        ENEMY,
        /** The player is below the given share of health. */
        HURT,
        /** The player suffers a harmful potion effect. */
        AILING,
        /** The player is hungry. */
        HUNGRY,
        /** Nothing threatens the player, now and then. */
        CALM
    }

    private static final class Rule {
        final ServantType type;
        final int slot;
        final When when;
        final float share;
        final int pause;
        /** Aimed or situational skills: used only by the boost key, at what the player is looking at. */
        final boolean manual;
        /** The skill goes where the player looks, so the servant turns the player towards the nearest enemy for the cast. */
        boolean aim, feet, item;

        Rule(ServantType type, int slot, When when, float share, int pause) {
            this(type, slot, when, share, pause, false);
        }

        Rule aimed() {
            aim = true;
            return this;
        }

        /** Aimed at a dropped item lying nearby instead of at an enemy. */
        Rule atItem() {
            item = true;
            return aimed();
        }

        /** Aimed at the ground under the enemy rather than at its body. */
        Rule atFeet() {
            feet = true;
            return aimed();
        }

        Rule(ServantType type, int slot, When when, float share, int pause, boolean manual) {
            this.type = type;
            this.slot = slot;
            this.when = when;
            this.share = share;
            this.pause = pause;
            this.manual = manual;
        }
    }

    private static final class Pending {
        final Rule rule;
        final long fireAt;

        Pending(Rule rule, long fireAt) {
            this.rule = rule;
            this.fireAt = fireAt;
        }
    }

    /** Pseudo slot of the skeleton's rope arrow, which has no slot of its own. */
    private static final int ROPE = 100;

    private static final Rule[] RULES = {
            new Rule(ServantType.THIEF, 0, When.CALM, 1F, 600000),
            new Rule(ServantType.THIEF, 1, When.CALM, 1F, 600000),
            new Rule(ServantType.THIEF, 2, When.CALM, 1F, 600000),
            new Rule(ServantType.CHICKEN, 1, When.ENEMY, 1F, 600),
            new Rule(ServantType.CHICKEN, 2, When.HURT, .35F, 1200),
            new Rule(ServantType.ZOMBIE, 2, When.ENEMY, 1F, 900),
            new Rule(ServantType.ZOMBIE, 4, When.HURT, .5F, 1800),
            new Rule(ServantType.SPIDER, 1, When.ENEMY, 1F, 900),
            new Rule(ServantType.SPIDER, 3, When.HURT, .5F, 1200),
            new Rule(ServantType.SPIDER, 4, When.HURT, .3F, 1800),
            new Rule(ServantType.CAVE_SPIDER, 2, When.AILING, 1F, 600),
            new Rule(ServantType.CAVE_SPIDER, 3, When.ENEMY, 1F, 900),
            new Rule(ServantType.COW, 0, When.HURT, .8F, 1200),
            new Rule(ServantType.COW, 2, When.AILING, 1F, 600),
            new Rule(ServantType.COW, 3, When.HURT, .5F, 1200),
            new Rule(ServantType.COW, 1, When.ENEMY, 1F, 1500).aimed(),
            new Rule(ServantType.COW, 4, When.ENEMY, 1F, 1800).aimed(),
            new Rule(ServantType.PIG, 2, When.ENEMY, 1F, 1500).aimed(),
            new Rule(ServantType.CREEPER, 1, When.ENEMY, 1F, 1500).aimed(),
            new Rule(ServantType.PARROT, 2, When.ENEMY, 1F, 1500).aimed(),
            new Rule(ServantType.SHEEP, 0, When.ENEMY, 1F, 2400),
            new Rule(ServantType.PIG, 4, When.HURT, .4F, 1800),
            new Rule(ServantType.MOOSHROOM, 1, When.ENEMY, 1F, 1500).atFeet(),
            new Rule(ServantType.MOOSHROOM, 3, When.ENEMY, 1F, 1500),
            new Rule(ServantType.MOOSHROOM, 4, When.HURT, .6F, 1500),
            new Rule(ServantType.ZOMBIE, 1, When.ENEMY, 1F, 900).aimed(),
            new Rule(ServantType.ZOMBIE, 3, When.ENEMY, 1F, 1500),
            new Rule(ServantType.SPIDER, 2, When.ENEMY, 1F, 900).aimed(),
            new Rule(ServantType.CREEPER, 2, When.ENEMY, 1F, 1800).aimed(),
            new Rule(ServantType.PARROT, 0, When.ENEMY, 1F, 1500).aimed(),
            new Rule(ServantType.PARROT, 4, When.ENEMY, 1F, 2400),
            new Rule(ServantType.CREEPER, 3, When.ENEMY, 1F, 2400),
            new Rule(ServantType.CAVE_SPIDER, 0, When.CALM, 1F, 900).atItem(),
            new Rule(ServantType.SHEEP, 1, When.HURT, .4F, 1200),
            new Rule(ServantType.SHEEP, 4, When.ENEMY, 1F, 1200),
            new Rule(ServantType.PIG, 0, When.CALM, 1F, 4800),
            new Rule(ServantType.PIG, 1, When.ENEMY, 1F, 900),
            new Rule(ServantType.MOOSHROOM, 0, When.HURT, .6F, 900),
            new Rule(ServantType.MOOSHROOM, 2, When.ENEMY, 1F, 1200),
            new Rule(ServantType.CREEPER, 0, When.ENEMY, 1F, 900),
            new Rule(ServantType.CREEPER, 4, When.HURT, .3F, 1800),
            new Rule(ServantType.PARROT, 3, When.ENEMY, 1F, 900),
            new Rule(ServantType.ZOMBIE, 0, When.CALM, 1F, 0, true),
            new Rule(ServantType.SPIDER, 0, When.CALM, 1F, 0, true),
            new Rule(ServantType.SKELETON, ROPE, When.CALM, 1F, 0, true)
    };

    /**
     * What a servant uses on its own, for the bestiary card: one entry per skill with the skill slot, the situation
     * ({@link When#ordinal()}) and the health share in percent.
     */
    public static List<int[]> describe(ServantType type) {
        List<int[]> lines = new ArrayList<>();
        for (Rule rule : RULES) {
            if (rule.type == type && !rule.manual && type != ServantType.THIEF) lines.add(new int[] {rule.slot, rule.when.ordinal(), Math.round(rule.share * 100)});
        }
        return lines;
    }

    /** Whether the servant has skills the boost key uses at the player's aim. */
    public static boolean hasAimed(ServantType type) {
        for (Rule rule : RULES) if (rule.type == type && rule.manual) return true;
        return false;
    }

    private static final Map<UUID, Map<Rule, Long>> NEXT = new HashMap<>();
    private static final Map<UUID, List<Pending>> PENDING = new HashMap<>();

    private AutoSkills() {}

    /** Called every five ticks for every player; picks the skills of the servants that fit the moment. */
    static void tick(EntityPlayerMP player, BestiaryProgress progress) {
        if (!ENABLED || progress == null || player.isSpectator()) return;
        long now = Servants.worldTime(player);
        UUID id = player.getUniqueID();
        List<Pending> pending = PENDING.get(id);
        if (pending != null) {
            for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                if (p.fireAt > now) continue;
                it.remove();
                if (present(player, p.rule.type)) fire(player, p.rule, true);
            }
            if (pending.isEmpty()) PENDING.remove(id);
        }
        boolean enemy = enemyNear(player);
        detonateMines(player);
        ThiefServantSkills.tick(player, now, enemy);
        Map<Rule, Long> next = NEXT.computeIfAbsent(id, key -> new HashMap<>());
        for (Rule rule : RULES) {
            if (rule.manual || rule.type == ServantType.THIEF || next.getOrDefault(rule, 0L) > now || !present(player, rule.type)) continue;
            if (rule.item && lootNear(player) == null) continue;
            // A second mine command would blow up the one that is already waiting.
            if (rule.type == ServantType.CREEPER && rule.slot == 3 && armedMine(player) != null) continue;
            if (progress.skillReadyAt(rule.type, rule.slot) > now || !fits(player, rule, enemy)) continue;
            next.put(rule, now + (long) rule.pause * NecroCraftConfig.AUTO_SKILLS.pausePercent / 100);
            EntityLiving servant = servant(player, rule.type);
            if (servant != null) tell(servant);
            PENDING.computeIfAbsent(id, key -> new ArrayList<>()).add(new Pending(rule, now + TELL));
        }
    }

    private static EntityLiving armedMine(EntityPlayerMP player) {
        for (EntityLiving servant : Servants.servantsOf(player)) {
            if (servant instanceof net.minecraft.entity.monster.EntityCreeper && servant.isEntityAlive() && CreeperMineSkill.armed((net.minecraft.entity.monster.EntityCreeper) servant)) return servant;
        }
        return null;
    }

    /** A creeper waiting as a bush goes off when an enemy comes within reach. */
    private static void detonateMines(EntityPlayerMP player) {
        EntityLiving mine = armedMine(player);
        if (mine == null) return;
        for (EntityLivingBase target : player.world.getEntitiesWithinAABB(EntityLivingBase.class, mine.getEntityBoundingBox().grow(3.5, 2, 3.5))) {
            if (hostile(target)) {
                CreeperSkills.command(player, 3, false);
                return;
            }
        }
    }

    /** Boost key: every ready skill of the servants goes off now, whatever the situation. Returns how many were started. */
    static int force(EntityPlayerMP player, BestiaryProgress progress) {
        if (progress == null) return 0;
        long now = Servants.worldTime(player);
        int started = 0;
        for (Rule rule : RULES) {
            if (!present(player, rule.type) || rule.slot < ROPE && progress.skillReadyAt(rule.type, rule.slot) > now) continue;
            EntityLiving servant = servant(player, rule.type);
            if (servant != null) tell(servant);
            fire(player, rule, false);
            // Count only skills that really went off: a locked skill sets no cooldown. Rope arrow and chicken eggs have no slot cooldown.
            if (rule.slot >= ROPE || rule.type == ServantType.CHICKEN || progress.skillReadyAt(rule.type, rule.slot) > now) started++;
        }
        return started;
    }

    private static final Map<UUID, Pending> ARMED = new HashMap<>();
    /** How long a skill picked by hand waits for the aim, in ticks. */
    private static final int ARM_TIME = 240;

    /**
     * The Use button in a servant's skill tree. Skills that need no aim go off at once (towards the nearest enemy when they
     * are aimed); skills that depend on what you look at wait for the boost key.
     */
    static void use(EntityPlayerMP player, ServantType type, int slot) {
        if (type == null || !player.isEntityAlive() || player.isSpectator()) return;
        Rule chosen = null;
        for (Rule rule : RULES) if (rule.type == type && (rule.slot == slot || type == ServantType.SKELETON && slot == 0 && rule.slot == ROPE)) chosen = rule;
        if (chosen == null) {
            player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.auto.use_passive"), true);
            return;
        }
        if (!present(player, type)) {
            player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.auto.use_absent"), true);
            return;
        }
        long now = Servants.worldTime(player);
        if (chosen.manual) {
            ARMED.put(player.getUniqueID(), new Pending(chosen, now + ARM_TIME));
            player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.auto.use_aim"), true);
            return;
        }
        EntityLiving servant = servant(player, type);
        if (servant != null) tell(servant);
        fire(player, chosen, false);
    }

    private static final Map<UUID, Long> BOOSTED = new HashMap<>();
    /** Ticks before the boost key can be used again. */
    static final int BOOST_PAUSE = 200;

    /** The boost key: every ready skill of the servants goes off now, with a shared pause. */
    static void boost(EntityPlayerMP player) {
        if (!player.isEntityAlive() || player.isSpectator()) return;
        if (ShadowExtraction.attempt(player)) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        long now = Servants.worldTime(player);
        Pending armed = ARMED.remove(player.getUniqueID());
        if (armed != null && armed.fireAt >= now) {
            // A skill chosen in the tree: only that one, at the current aim.
            EntityLiving servant = servant(player, armed.rule.type);
            if (servant != null) tell(servant);
            fire(player, armed.rule, false);
            return;
        }
        long wait = BOOSTED.getOrDefault(player.getUniqueID(), 0L) + BOOST_PAUSE - now;
        if (wait > 0) {
            player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.auto.boost_wait", (wait + 19) / 20), true);
            return;
        }
        int started = force(player, progress);
        if (started == 0) {
            player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.auto.boost_none"), true);
            return;
        }
        BOOSTED.put(player.getUniqueID(), now);
        player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.auto.boost", started), true);
    }

    /** The mode key: all servants together go follow, guard, stay, and follow again. */
    static void cycleMode(EntityPlayerMP player) {
        if (!player.isEntityAlive() || player.isSpectator()) return;
        List<EntityLiving> servants = new ArrayList<>();
        for (EntityLiving servant : Servants.servantsOf(player)) if (servant.isEntityAlive()) servants.add(servant);
        if (servants.isEmpty()) return;
        int current = PetOrders.order(servants.get(0));
        int next = current == PetOrders.FOLLOW ? PetOrders.GUARD : current == PetOrders.GUARD ? PetOrders.STAY : PetOrders.FOLLOW;
        for (EntityLiving servant : servants) {
            PetOrders.setOrder(servant, next == PetOrders.GUARD && !PetOrders.canGuard(servant) ? PetOrders.STAY : next);
        }
        String key = next == PetOrders.GUARD ? "guard" : next == PetOrders.STAY ? "stay" : "follow";
        player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.auto.mode." + key), true);
    }

    static void forget(UUID owner) {
        BOOSTED.remove(owner);
        ARMED.remove(owner);
        NEXT.remove(owner);
        PENDING.remove(owner);
    }

    static void clear() {
        BOOSTED.clear();
        ARMED.clear();
        NEXT.clear();
        PENDING.clear();
    }

    private static boolean fits(EntityPlayerMP player, Rule rule, boolean enemy) {
        switch (rule.when) {
            case ENEMY: return enemy;
            case HURT: return player.getHealth() <= player.getMaxHealth() * rule.share;
            case AILING:
                for (PotionEffect effect : player.getActivePotionEffects()) if (effect.getPotion().isBadEffect()) return true;
                return false;
            case HUNGRY: return player.getFoodStats().getFoodLevel() < 12;
            default: return !enemy && player.getHealth() >= player.getMaxHealth() * .6F;
        }
    }

    private static boolean enemyNear(EntityPlayerMP player) {
        for (EntityLivingBase target : player.world.getEntitiesWithinAABB(EntityLivingBase.class, player.getEntityBoundingBox().grow(10, 4, 10))) {
            if (hostile(target)) return true;
        }
        return false;
    }

    private static EntityLiving servant(EntityPlayerMP player, ServantType type) {
        for (EntityLiving servant : Servants.servantsOf(player)) {
            if (servant.isEntityAlive() && ServantType.of(servant) == type) return servant;
        }
        return null;
    }

    private static boolean present(EntityPlayerMP player, ServantType type) {
        return servant(player, type) != null;
    }

    private static void tell(EntityLiving servant) {
        if (!(servant.world instanceof WorldServer)) return;
        ((WorldServer) servant.world).spawnParticle(EnumParticleTypes.SPELL_WITCH, servant.posX, servant.posY + servant.height + .3, servant.posZ,
                14, .3, .25, .3, .05);
        servant.world.playSound(null, servant.posX, servant.posY, servant.posZ, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
                SoundCategory.NEUTRAL, .45F, 1.5F);
    }

    /** A living hostile creature that belongs to nobody: never a servant, a tamed animal or anything with an owner. */
    static boolean hostile(EntityLivingBase target) {
        return target instanceof IMob && target.isEntityAlive() && Servants.ownerOf(target) == null
                && !(target instanceof net.minecraft.entity.IEntityOwnable && ((net.minecraft.entity.IEntityOwnable) target).getOwnerId() != null);
    }

    /** A dropped item that has lain around for a while within the cave spider's reach: not one the player has just thrown. */
    private static EntityItem lootNear(EntityPlayerMP player) {
        EntityItem best = null;
        for (EntityItem item : player.world.getEntitiesWithinAABB(EntityItem.class, player.getEntityBoundingBox().grow(18, 6, 18))) {
            if (!item.isEntityAlive() || item.getAge() < 100 || item.getDistanceSq(player) < 9) continue;
            if (best == null || item.getDistanceSq(player) < best.getDistanceSq(player)) best = item;
        }
        return best;
    }

    private static EntityLivingBase enemyTarget(EntityPlayerMP player) {
        EntityLivingBase best = null;
        for (EntityLivingBase target : player.world.getEntitiesWithinAABB(EntityLivingBase.class, player.getEntityBoundingBox().grow(16, 5, 16))) {
            if (!hostile(target) || !player.canEntityBeSeen(target)) continue;
            if (best == null || target.getDistanceSq(player) < best.getDistanceSq(player)) best = target;
        }
        return best;
    }

    private static void fire(EntityPlayerMP player, Rule rule, boolean auto) {
        float yaw = player.rotationYaw, pitch = player.rotationPitch, head = player.rotationYawHead;
        try {
            if (rule.aim) {
                Entity target = rule.item ? lootNear(player) : enemyTarget(player);
                if (target == null && auto) return;
                if (target != null) {
                    Vec3d to = new Vec3d(target.posX, rule.feet ? target.posY : target.posY + target.height * .5, target.posZ).subtract(player.getPositionEyes(1));
                    player.rotationYaw = player.rotationYawHead = (float) (MathHelper.atan2(to.z, to.x) * 180 / Math.PI) - 90F;
                    player.rotationPitch = (float) -(MathHelper.atan2(to.y, MathHelper.sqrt(to.x * to.x + to.z * to.z)) * 180 / Math.PI);
                }
            }
            cast(player, rule);
        } finally {
            player.rotationYaw = yaw;
            player.rotationPitch = pitch;
            player.rotationYawHead = head;
        }
    }

    private static void cast(EntityPlayerMP player, Rule rule) {
        switch (rule.type) {
            case CHICKEN:
                if (rule.slot == 1) ServantSkills.activateDecoyEgg(player);
                else ServantSkills.eatGoldenEgg(player);
                break;
            case SKELETON: SkeletonArrowSkills.activateRope(player); break;
            case ZOMBIE: ZombieSkills.command(player, rule.slot); break;
            case SPIDER: SpiderSkills.command(player, rule.slot); break;
            case CAVE_SPIDER: CaveSpiderSkills.command(player, rule.slot); break;
            case COW: CowSkills.command(player, rule.slot); break;
            case SHEEP: SheepSkills.command(player, rule.slot); break;
            case PIG: PigSkills.command(player, rule.slot); break;
            case MOOSHROOM: MooshroomSkills.command(player, rule.slot); break;
            case CREEPER: CreeperSkills.command(player, rule.slot, false); break;
            case PARROT: ParrotSkills.command(player, rule.slot); break;
            case THIEF: ThiefServantSkills.command(player, rule.slot); break;
            default: break;
        }
    }
}
