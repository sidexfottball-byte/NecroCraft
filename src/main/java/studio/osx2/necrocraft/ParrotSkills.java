package studio.osx2.necrocraft;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ParrotSkills {
    private static final NecroCraftConfig.ParrotSkills CONFIG = NecroCraftConfig.PARROT_SKILLS;
    private static final String STOLEN = "necrocraft.parrot_borrowed";
    private static final Map<UUID, ScoutView> VIEWS = new HashMap<>();
    private static final Map<UUID, Integer> ORDERS = new HashMap<>();
    private static final Map<EntityLiving, Integer> ORDER_RANGES = new WeakHashMap<>();
    private static final Map<UUID, RecordedSkill> LAST_SKILLS = new HashMap<>();
    private static final Map<EntityLiving, Lure> LURES = new WeakHashMap<>();
    private static final ThreadLocal<Double> COPY_STRENGTH = new ThreadLocal<>();
    private static final Skill[] SKILLS = {new Mimic(), new Scout(), new Thief(), new Echo(), new Repeat()};

    private ParrotSkills() {}

    /** Whether there is a skill the parrot could repeat. */
    static boolean hasLast(EntityPlayerMP owner) {
        return LAST_SKILLS.containsKey(owner.getUniqueID());
    }

    static void command(EntityPlayerMP owner, int slot) {
        command(owner,slot,null,false);
    }

    static void command(EntityPlayerMP owner,int slot,EntityParrot chosen,boolean aerial) {
        if (slot < 0 || slot >= SKILLS.length || !owner.isEntityAlive() || owner.isSpectator()) return;
        if (slot == 1 && VIEWS.containsKey(owner.getUniqueID())) {
            endScout(owner);
            return;
        }
        Skill skill = SKILLS[slot];
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = progress == null ? 0 : skill.unlockedRank(progress);
        if (rank == 0) {
            status(owner, "locked");
            return;
        }
        long now = Servants.worldTime(owner);
        long remaining = progress.skillReadyAt(ServantType.PARROT, slot) - now;
        if (remaining > 0) {
            status(owner, "cooldown", (remaining + 19) / 20);
            return;
        }
        int range = slot == 1 ? CONFIG.scoutRange : CONFIG.commandRange;
        EntityParrot parrot = chosen==null?(EntityParrot) ServantSkills.nearest(owner, ServantType.PARROT, range)
                : active(owner,chosen,range)?chosen:null;
        if (parrot == null) {
            status(owner, "no_parrot");
            return;
        }
        if (slot==1 && aerial ? Scout.start(owner,parrot,rank,true) : skill.cast(owner, parrot, rank)) {
            progress.setSkillReadyAt(ServantType.PARROT, slot, now + 20L * skill.cooldown());
        }
    }

    static int consumeOrder(EntityPlayerMP owner) {
        Integer range = ORDERS.remove(owner.getUniqueID());
        if (range == null) return 0;
        if (ServantSkills.nearest(owner, ServantType.PARROT, CONFIG.commandRange) == null) return 0;
        status(owner, "echo_used", range);
        return range;
    }

    static int orderRange(EntityLiving servant, int defaultRange) {
        return Math.max(defaultRange, ORDER_RANGES.getOrDefault(servant, 0));
    }

    static void setOrderRange(EntityLiving servant, int range) {
        if (range > 0) ORDER_RANGES.put(servant, range);
        else ORDER_RANGES.remove(servant);
    }

    static void record(EntityPlayerMP owner, EntityCreature caster, BooleanSupplier cast) {
        if (!isCopy()) LAST_SKILLS.put(owner.getUniqueID(), new RecordedSkill(caster, parrot -> cast.getAsBoolean()));
    }

    static void recordMine(EntityPlayerMP owner, Predicate<EntityParrot> cast) {
        if (!isCopy()) LAST_SKILLS.put(owner.getUniqueID(), new RecordedSkill(null, cast));
    }

    static boolean isCopy() {
        return COPY_STRENGTH.get() != null;
    }

    static double scale(double value) {
        Double strength = COPY_STRENGTH.get();
        return strength == null ? value : value * strength;
    }

    static float scale(float value) { return (float) scale((double) value); }

    static long scale(long value) { return value == 0 ? 0 : Math.max(1, Math.round(scale((double) value))); }

    static int scale(int value) { return (int) scale((long) value); }

    private static double atRank(double first, double last, int rank) {
        return first + (last - first) * (rank - 1) / (SoulProgress.MAX_RANK - 1);
    }

    @SubscribeEvent
    public static void tickPlayer(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP owner = (EntityPlayerMP) event.player;
        ScoutView view = VIEWS.get(owner.getUniqueID());
        if(view==null) return;
        if(!active(owner,view.parrot,view.aerial?AERIAL_RANGE:CONFIG.scoutRange) || Servants.worldTime(owner)>=view.until) endScout(owner);
        else {
            if(view.aerial) fly(owner,view.parrot);
            if(owner.ticksExisted%10==0) Challenges.scout(owner,view.parrot);
        }
    }

    /** How far the owner may send the parrot while flying it. */
    private static final int AERIAL_RANGE = 96;
    /** The parrot cannot be flown farther than this: past the client's tracking range the view would snap back. */
    private static final int LEASH = 64;
    private static final Map<UUID, float[]> FLY = new HashMap<>();
    private static final Map<UUID, Long> FLY_AT = new HashMap<>();

    /** The flight input of the owner: forward, strafe, vertical, yaw, pitch. */
    static void steer(EntityPlayerMP owner, float forward, float strafe, float vertical, float yaw, float pitch) {
        if (!VIEWS.containsKey(owner.getUniqueID())) return;
        FLY.put(owner.getUniqueID(), new float[]{MathHelper.clamp(forward, -1, 1), MathHelper.clamp(strafe, -1, 1), MathHelper.clamp(vertical, -1, 1), yaw, MathHelper.clamp(pitch, -90, 90)});
        FLY_AT.put(owner.getUniqueID(), owner.world.getTotalWorldTime());
    }

    /** The owner has the parrot's body: it goes where the owner steers, through the air, blocked by walls. */
    private static void fly(EntityPlayerMP owner, EntityParrot parrot) {
        float[] in = FLY.get(owner.getUniqueID());
        Long at = FLY_AT.get(owner.getUniqueID());
        parrot.getNavigator().clearPath();
        parrot.setNoGravity(true);
        parrot.motionX = parrot.motionY = parrot.motionZ = 0;
        parrot.fallDistance = 0;
        if (in == null || at == null || owner.world.getTotalWorldTime() - at > 6) return;
        double yaw = Math.toRadians(in[3]);
        Vec3d look = Vec3d.fromPitchYaw(in[4], in[3]);
        Vec3d left = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d move = look.scale(in[0]).add(left.scale(in[1])).addVector(0, in[2], 0);
        if (move.lengthVector() > 1) move = move.normalize();
        move = move.scale(.42);
        double ahead = owner.getDistanceSq(parrot.posX + move.x, parrot.posY + move.y, parrot.posZ + move.z);
        if (ahead > (double) LEASH * LEASH && ahead > owner.getDistanceSq(parrot)) move = Vec3d.ZERO;
        parrot.move(net.minecraft.entity.MoverType.SELF, move.x, move.y, move.z);
        parrot.motionX = parrot.motionY = parrot.motionZ = 0;
        parrot.rotationYaw = parrot.rotationYawHead = parrot.renderYawOffset = in[3];
        parrot.rotationPitch = in[4];
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.player.getUniqueID();
        VIEWS.remove(id);
        ORDERS.remove(id);
        LAST_SKILLS.remove(id);
    }

    static void clearSession() {
        VIEWS.clear();
        ORDERS.clear();
        ORDER_RANGES.clear();
        LAST_SKILLS.clear();
        LURES.clear();
    }

    private static void endScout(EntityPlayerMP player) {
        ScoutView view=VIEWS.remove(player.getUniqueID());
        if(view!=null && view.aerial) {
            view.parrot.getNavigator().clearPath();
            view.parrot.setNoGravity(false);
        }
        FLY.remove(player.getUniqueID());
        FLY_AT.remove(player.getUniqueID());
        BestiaryProgressNetwork.sendParrotScout(player, -1, 0);
    }

    static boolean scouting(EntityLiving pet) {
        if(!(pet instanceof EntityParrot)) return false;
        ScoutView view=VIEWS.get(Servants.ownerOf(pet));
        return view!=null && view.parrot==pet && view.aerial;
    }

    @SubscribeEvent
    public static void tickMob(LivingUpdateEvent event) {
        if (event.getEntityLiving().world.isRemote || !(event.getEntityLiving() instanceof EntityLiving)) return;
        EntityLiving mob = (EntityLiving) event.getEntityLiving();
        NBTTagCompound data = mob.getEntityData();
        if (data.hasKey(STOLEN) && mob.world.getTotalWorldTime() >= data.getCompoundTag(STOLEN).getLong("Until")) {
            Thief.restore(mob, false);
        }
        Lure lure = LURES.get(mob);
        if (lure != null && (mob.ticksExisted % 5 == 0 || mob.world.getTotalWorldTime() >= lure.until)) {
            if (!lure.tick(mob)) LURES.remove(mob);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!event.getEntityLiving().world.isRemote && event.getEntityLiving() instanceof EntityLiving) {
            Thief.restore((EntityLiving) event.getEntityLiving(), true);
        }
    }

    private static boolean active(EntityPlayerMP owner, EntityCreature servant, int range) {
        return owner.isEntityAlive() && !owner.isSpectator() && servant.isEntityAlive() && servant.world == owner.world
                && servant.world.getEntityByID(servant.getEntityId()) == servant && servant.getDistanceSq(owner) <= (double) range * range
                && owner.getUniqueID().equals(Servants.ownerOf(servant)) && Servants.servantsOf(owner).contains(servant);
    }

    private static void status(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.parrot_skill." + key, args), true);
    }

    private abstract static class Skill implements ServantSkill {
        private final int slot;
        Skill(int slot) { this.slot = slot; }
        @Override public final ServantType servantType() { return ServantType.PARROT; }
        @Override public final int slot() { return slot; }
        abstract int cooldown();
        abstract boolean cast(EntityPlayerMP owner, EntityParrot parrot, int rank);
    }

    private static final class Mimic extends Skill {
        Mimic() { super(0); }
        @Override int cooldown() { return CONFIG.mimicCooldown; }

        @Override boolean cast(EntityPlayerMP owner, EntityParrot parrot, int rank) {
            int range = CONFIG.mimicRange;
            Entity target = ServantSkills.aim(owner, range, entity -> entity instanceof EntityLiving
                    && ServantSkills.canControl((EntityLiving) entity));
            ResourceLocation type = target == null ? null : EntityList.getKey(target);
            if (type == null) {
                status(owner, "aim_enemy");
                return false;
            }
            List<EntityLiving> candidates = new ArrayList<>(owner.world.getEntitiesWithinAABB(EntityLiving.class,
                    parrot.getEntityBoundingBox().grow(range), mob -> mob.getDistanceSq(parrot) <= (double) range * range
                            && type.equals(EntityList.getKey(mob)) && ServantSkills.canControl(mob) && !mob.isAIDisabled()));
            if (candidates.isEmpty()) {
                status(owner, "aim_enemy");
                return false;
            }
            candidates.sort(Comparator.comparingDouble(parrot::getDistanceSq));
            int count = Math.min(candidates.size(), (int) Math.round(atRank(CONFIG.mimicFirstCount, CONFIG.mimicLastCount, rank)));
            long until = owner.world.getTotalWorldTime() + 20L * CONFIG.mimicLureSeconds;
            for (int i = 0; i < count; i++) {
                EntityLiving mob = candidates.get(i);
                mob.setAttackTarget(null);
                mob.getNavigator().clearPath();
                LURES.put(mob, new Lure(parrot, until));
            }
            ResourceLocation soundKey = new ResourceLocation("minecraft", "entity.parrot.imitate." + type.getResourcePath());
            SoundEvent sound = SoundEvent.REGISTRY.getObject(soundKey);
            if (sound == null) sound = SoundEvent.REGISTRY.getObject(
                    new ResourceLocation(type.getResourceDomain(), "entity." + type.getResourcePath() + ".ambient"));
            parrot.playSound(sound == null ? SoundEvents.ENTITY_PARROT_AMBIENT : sound, 1F, 1F);
            status(owner, "lured", count);
            return true;
        }
    }

    private static final class Lure {
        private final EntityParrot parrot;
        private final long until;
        Lure(EntityParrot parrot, long until) { this.parrot = parrot; this.until = until; }

        boolean tick(EntityLiving mob) {
            if (mob.world.getTotalWorldTime() >= until || !parrot.isEntityAlive() || parrot.world != mob.world
                    || mob.world.getEntityByID(parrot.getEntityId()) != parrot || !ServantSkills.canControl(mob)) return false;
            mob.setAttackTarget(null);
            if (mob.getDistanceSq(parrot) > 3.24) mob.getNavigator().tryMoveToEntityLiving(parrot, 1.1);
            else mob.getNavigator().clearPath();
            return true;
        }
    }

    private static final class Scout extends Skill {
        Scout() { super(1); }
        @Override int cooldown() { return CONFIG.scoutCooldown; }

        @Override boolean cast(EntityPlayerMP owner, EntityParrot parrot, int rank) {
            return start(owner,parrot,rank,false);
        }
        static boolean start(EntityPlayerMP owner,EntityParrot parrot,int rank,boolean aerial) {
            double altitude=parrot.posY;
            if(aerial && (parrot.getLeashed() || parrot.isRiding() || parrot.isBeingRidden())) return false;
            int duration = (int)Math.min(Short.MAX_VALUE,ServantSkills.durationTicks(CONFIG.scoutFirstSeconds, CONFIG.scoutLastSeconds, rank));
            // Flying the parrot yourself lasts a minute and a half, longer than a plain look through its eyes.
            if(aerial) duration=Math.max(duration,20*90);
            VIEWS.put(owner.getUniqueID(), new ScoutView(parrot, Servants.worldTime(owner) + duration,aerial,altitude));
            BestiaryProgressNetwork.sendParrotScout(owner, parrot.getEntityId(), aerial?-duration:duration);
            status(owner, "scout");
            return true;
        }
    }

    private static final class ScoutView {
        final EntityParrot parrot;
        final long until;
        final boolean aerial;
        final double x,z,altitude;
        int leg;
        ScoutView(EntityParrot parrot,long until,boolean aerial,double altitude) {
            this.parrot=parrot; this.until=until; this.aerial=aerial; this.altitude=altitude;x=parrot.posX;z=parrot.posZ;
        }
        void survey(WorldServer world) {
            if(parrot.posY<altitude-1 || !parrot.getNavigator().noPath()) return;
            double a=(leg++%6)*Math.PI/3;
            double tx=x+3*Math.cos(a), tz=z+3*Math.sin(a);
            net.minecraft.util.math.AxisAlignedBB box=parrot.getEntityBoundingBox();
            for(int i=1;i<=6;i++) {
                double p=i/6D;
                if(!Servants.hasRoom(parrot,world,box.offset((tx-parrot.posX)*p,(altitude-parrot.posY)*p,(tz-parrot.posZ)*p))) return;
            }
            parrot.getNavigator().tryMoveToXYZ(tx,altitude,tz,1.05);
        }
    }

    private static final class Thief extends Skill {
        Thief() { super(2); }
        @Override int cooldown() { return CONFIG.thiefCooldown; }

        @Override boolean cast(EntityPlayerMP owner, EntityParrot parrot, int rank) {
            int range = CONFIG.thiefRange;
            Entity target = ServantSkills.aim(owner, range, entity -> entity instanceof EntityLiving
                    && ServantSkills.canControl((EntityLiving) entity) && entity.getDistanceSq(parrot) <= (double) range * range
                    && !entity.getEntityData().hasKey(STOLEN)
                    && (!((EntityLiving) entity).getHeldItemMainhand().isEmpty() || !((EntityLiving) entity).getHeldItemOffhand().isEmpty()));
            if (!(target instanceof EntityLiving)) {
                status(owner, "aim_equipped");
                return false;
            }
            EntityLiving mob = (EntityLiving) target;
            EntityEquipmentSlot slot = mob.getHeldItemMainhand().isEmpty() ? EntityEquipmentSlot.OFFHAND : EntityEquipmentSlot.MAINHAND;
            ItemStack stack = mob.getItemStackFromSlot(slot);
            NBTTagCompound borrowed = new NBTTagCompound();
            borrowed.setTag("Stack", stack.writeToNBT(new NBTTagCompound()));
            borrowed.setBoolean("Offhand", slot == EntityEquipmentSlot.OFFHAND);
            borrowed.setLong("Until", owner.world.getTotalWorldTime()
                    + ServantSkills.durationTicks(CONFIG.thiefFirstSeconds, CONFIG.thiefLastSeconds, rank));
            borrowed.setBoolean("Pickup", mob.canPickUpLoot());
            mob.getEntityData().setTag(STOLEN, borrowed);
            mob.setCanPickUpLoot(false);
            mob.setItemStackToSlot(slot, ItemStack.EMPTY);
            ((WorldServer) mob.world).spawnParticle(EnumParticleTypes.CRIT, mob.posX, mob.posY + mob.height * .7,
                    mob.posZ, 12, .2, .15, .2, .035);
            return true;
        }

        static void restore(EntityLiving mob, boolean dying) {
            NBTTagCompound data = mob.getEntityData();
            if (!data.hasKey(STOLEN)) return;
            NBTTagCompound borrowed = data.getCompoundTag(STOLEN);
            data.removeTag(STOLEN);
            mob.setCanPickUpLoot(borrowed.getBoolean("Pickup"));
            ItemStack stack = new ItemStack(borrowed.getCompoundTag("Stack"));
            if (stack.isEmpty()) return;
            EntityEquipmentSlot slot = borrowed.getBoolean("Offhand") ? EntityEquipmentSlot.OFFHAND : EntityEquipmentSlot.MAINHAND;
            if (mob.getItemStackFromSlot(slot).isEmpty()) {
                mob.setItemStackToSlot(slot, stack);
            } else if (!dying || mob.world.getGameRules().getBoolean("doMobLoot")) {
                mob.entityDropItem(stack, 0);
            }
        }
    }

    private static final class Echo extends Skill {
        Echo() { super(3); }
        @Override int cooldown() { return 0; }

        @Override boolean cast(EntityPlayerMP owner, EntityParrot parrot, int rank) {
            int range = (int) Math.round(atRank(CONFIG.echoFirstRange, CONFIG.echoLastRange, rank));
            if (ORDERS.putIfAbsent(owner.getUniqueID(), range) != null) return false;
            parrot.playSound(SoundEvents.ENTITY_PARROT_AMBIENT, .9F, .8F);
            status(owner, "echo", range);
            return true;
        }
    }

    private static final class Repeat extends Skill {
        Repeat() { super(4); }
        @Override int cooldown() { return CONFIG.repeatCooldown; }

        @Override boolean cast(EntityPlayerMP owner, EntityParrot parrot, int rank) {
            RecordedSkill last = LAST_SKILLS.get(owner.getUniqueID());
            if (last == null || last.caster != null && !active(owner, last.caster, CONFIG.commandRange)) {
                status(owner, "no_skill");
                return false;
            }
            double strength = atRank(CONFIG.repeatFirstPercent, CONFIG.repeatLastPercent, rank) / 100;
            boolean applied;
            COPY_STRENGTH.set(strength);
            try {
                applied = last.cast.test(parrot);
            } finally {
                COPY_STRENGTH.remove();
            }
            if (applied) {
                parrot.playSound(SoundEvents.ENTITY_PARROT_AMBIENT, .7F, 1.2F);
                status(owner, "repeated", Math.round(strength * 100));
            }
            return applied;
        }
    }

    private static final class RecordedSkill {
        @Nullable final EntityCreature caster;
        final Predicate<EntityParrot> cast;
        RecordedSkill(@Nullable EntityCreature caster, Predicate<EntityParrot> cast) { this.caster = caster; this.cast = cast; }
    }
}
