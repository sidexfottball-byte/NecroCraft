package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class FakeCorpseSkill implements ZombieSkill {
    private static final String INVISIBILITY = "necrocraft.feign_previous_invisibility";
    private static final Map<EntityCreature, Feign> FEIGNING = new WeakHashMap<>();

    @Override
    public int slot() { return 2; }

    @Override
    public int cooldownSeconds() { return NecroCraftConfig.ZOMBIE_SKILLS.corpseCooldownSeconds; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityZombie zombie, EntityLivingBase target, int rank) {
        NecroCraftConfig.ZombieSkills config = NecroCraftConfig.ZOMBIE_SKILLS;
        if (!(target instanceof EntityLiving) || target.world != zombie.world || !ServantSkills.canControl((EntityLiving) target)
                || zombie.getDistanceSq(target) > (double) config.ownerCommandRange * config.ownerCommandRange) {
            ZombieSkills.status(owner, "need_target");
            return false;
        }
        long duration = ServantSkills.durationTicks(config.corpseRankOneSeconds, config.corpseRankSixSeconds, rank);
        EntityZombieEffect corpse = new EntityZombieEffect(zombie.world);
        corpse.place(EntityZombieEffect.CORPSE, zombie.posX, zombie.posY, zombie.posZ, zombie.rotationYaw, duration);
        if (!zombie.world.spawnEntity(corpse)) return false;

        FEIGNING.put(zombie, new Feign((EntityLiving) target, corpse, zombie.world.getTotalWorldTime() + duration));
        zombie.getEntityData().setBoolean(INVISIBILITY, zombie.isInvisible());
        zombie.setNoAI(true);
        zombie.setInvisible(true);
        zombie.setAttackTarget(null);
        zombie.getNavigator().clearPath();
        zombie.motionX = zombie.motionZ = 0;
        for (EntityLiving enemy : zombie.world.getEntitiesWithinAABB(EntityLiving.class,
                zombie.getEntityBoundingBox().grow(config.corpseForgetRadius), ServantSkills::canControl)) {
            if (enemy.getAttackTarget() == zombie) enemy.setAttackTarget(null);
            if (enemy.getRevengeTarget() == zombie) enemy.setRevengeTarget(null);
        }
        return true;
    }

    @SubscribeEvent
    public static void avoidCorpse(LivingSetAttackTargetEvent event) {
        if (!(event.getTarget() instanceof EntityZombie) || !isFeigning((EntityZombie) event.getTarget())
                || !(event.getEntityLiving() instanceof EntityLiving) || event.getEntityLiving().world.isRemote) return;
        EntityLiving enemy = (EntityLiving) event.getEntityLiving();
        if (!ServantSkills.canControl(enemy)) return;
        if (enemy.getAttackTarget() == event.getTarget()) enemy.setAttackTarget(null);
        if (enemy.getRevengeTarget() == event.getTarget()) enemy.setRevengeTarget(null);
    }

    boolean tick(EntityZombie zombie, EntityPlayerMP owner) {
        Feign feign = FEIGNING.get(zombie);
        if (feign == null) return false;
        if (owner != null && owner.isEntityAlive() && owner.world == zombie.world
                && zombie.world.getTotalWorldTime() < feign.until) {
            zombie.motionX = zombie.motionZ = 0;
            return true;
        }
        restoreOnJoin(zombie);
        EntityLiving enemy = feign.target;
        double range = NecroCraftConfig.ZOMBIE_SKILLS.ownerCommandRange;
        if (owner != null && owner.isEntityAlive() && owner.world == zombie.world && enemy.world == zombie.world
                && zombie.world.getEntityByID(enemy.getEntityId()) == enemy && ServantSkills.canControl(enemy)
                && zombie.getDistanceSq(enemy) <= range * range) {
            riseBehind(zombie, enemy);
            zombie.setAttackTarget(enemy);
        }
        return false;
    }

    private void riseBehind(EntityZombie zombie, EntityLiving enemy) {
        WorldServer world = (WorldServer) zombie.world;
        Vec3d look = enemy.getLookVec();
        Vec3d backward = new Vec3d(-look.x, 0, -look.z).normalize();
        if (backward.lengthSquared() < .01) return;
        Vec3d position = enemy.getPositionVector().add(backward.scale(NecroCraftConfig.ZOMBIE_SKILLS.corpseBehindDistance));
        for (int dy : new int[]{0, 1, -1}) {
            BlockPos landing = new BlockPos(position.x, Math.floor(position.y) + dy, position.z);
            if (world.isBlockLoaded(landing.up()) && ServantAi.safeGround(world, landing)
                    && Servants.hasRoom(zombie, world, zombie.getEntityBoundingBox()
                            .offset(position.x - zombie.posX, landing.getY() - zombie.posY, position.z - zombie.posZ))) {
                zombie.setPositionAndUpdate(position.x, landing.getY(), position.z);
                return;
            }
        }
    }

    static boolean isFeigning(EntityCreature zombie) { return FEIGNING.containsKey(zombie); }

    static void restoreOnJoin(EntityZombie zombie) {
        Feign feign = FEIGNING.remove(zombie);
        if (feign != null) feign.corpse.setDead();
        NBTTagCompound data = zombie.getEntityData();
        if (data.hasKey(INVISIBILITY)) {
            zombie.setNoAI(false);
            zombie.setInvisible(data.getBoolean(INVISIBILITY));
            data.removeTag(INVISIBILITY);
        }
    }

    static void clearSession() { FEIGNING.clear(); }

    private static final class Feign {
        final EntityLiving target;
        final EntityZombieEffect corpse;
        final long until;

        Feign(EntityLiving target, EntityZombieEffect corpse, long until) {
            this.target = target;
            this.corpse = corpse;
            this.until = until;
        }
    }
}
